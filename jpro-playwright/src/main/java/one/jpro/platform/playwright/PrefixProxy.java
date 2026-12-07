package one.jpro.platform.playwright;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Minimal reverse proxy that serves a backend under a path prefix, the way
 * {@code location /myapp/ { proxy_pass http://backend/; }} does in nginx: it redirects
 * {@code /myapp} to {@code /myapp/}, strips the prefix from the request path, sets
 * {@code X-Forwarded-Host}/{@code X-Forwarded-For}, and tunnels WebSocket upgrades
 * transparently (raw byte splice after the 101).
 *
 * <p>Copied from jpro's {@code test-playwright} ({@code one.jpro.test.playwright.PrefixProxy}).
 *
 * <p>Deliberately carries no prefix information to the backend — the point of the tests
 * using it is that JPro works behind a path prefix with zero configuration.
 */
public final class PrefixProxy implements AutoCloseable {

    private final String prefix; // e.g. "/myapp", no trailing slash
    private final int backendPort;
    private final ServerSocket serverSocket;
    private final ExecutorService pool = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "prefix-proxy");
        t.setDaemon(true);
        return t;
    });
    private volatile boolean closed;

    public PrefixProxy(String prefix, int backendPort) throws IOException {
        if (!prefix.startsWith("/") || prefix.endsWith("/")) {
            throw new IllegalArgumentException("prefix must look like /myapp: " + prefix);
        }
        this.prefix = prefix;
        this.backendPort = backendPort;
        this.serverSocket = new ServerSocket();
        this.serverSocket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        pool.submit(this::acceptLoop);
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    @Override
    public void close() {
        closed = true;
        try {
            serverSocket.close();
        } catch (IOException ignored) {
        }
        pool.shutdownNow();
    }

    private void acceptLoop() {
        while (!closed) {
            try {
                Socket client = serverSocket.accept();
                pool.submit(() -> handle(client));
            } catch (IOException e) {
                if (!closed) e.printStackTrace();
                return;
            }
        }
    }

    /** One request per connection: every non-upgrade response is forced to {@code Connection: close}. */
    private void handle(Socket client) {
        try (client) {
            client.setTcpNoDelay(true);
            InputStream cin = client.getInputStream();
            OutputStream cout = client.getOutputStream();

            List<String> head = readHead(cin);
            if (head == null || head.isEmpty()) return;

            String[] requestLine = head.get(0).split(" ", 3);
            if (requestLine.length != 3) return;
            String method = requestLine[0];
            String path = requestLine[1];
            String version = requestLine[2];

            String pathOnly = path.contains("?") ? path.substring(0, path.indexOf('?')) : path;
            if (pathOnly.equals(prefix)) {
                cout.write(("HTTP/1.1 301 Moved Permanently\r\nLocation: " + prefix + "/" + path.substring(prefix.length())
                        + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                cout.flush();
                return;
            }
            if (!path.startsWith(prefix + "/")) {
                byte[] body = "not behind prefix".getBytes(StandardCharsets.ISO_8859_1);
                cout.write(("HTTP/1.1 404 Not Found\r\nContent-Length: " + body.length
                        + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                cout.write(body);
                cout.flush();
                return;
            }
            String strippedPath = path.substring(prefix.length());
            if (strippedPath.isEmpty()) strippedPath = "/";

            String originalHost = headerValue(head, "host");
            boolean upgrade = "websocket".equalsIgnoreCase(headerValue(head, "upgrade"));
            long contentLength = parseLong(headerValue(head, "content-length"));

            List<String> upstreamHead = new ArrayList<>();
            upstreamHead.add(method + " " + strippedPath + " " + version);
            for (int i = 1; i < head.size(); i++) {
                String name = headerName(head.get(i));
                switch (name) {
                    case "host" -> upstreamHead.add("Host: localhost:" + backendPort);
                    case "connection" -> {
                        if (upgrade) upstreamHead.add(head.get(i));
                    }
                    default -> upstreamHead.add(head.get(i));
                }
            }
            if (!upgrade) upstreamHead.add("Connection: close");
            if (originalHost != null) upstreamHead.add("X-Forwarded-Host: " + originalHost);
            upstreamHead.add("X-Forwarded-For: 127.0.0.1");

            try (Socket upstream = new Socket(InetAddress.getLoopbackAddress(), backendPort)) {
                upstream.setTcpNoDelay(true);
                OutputStream uout = upstream.getOutputStream();
                InputStream uin = upstream.getInputStream();

                uout.write((String.join("\r\n", upstreamHead) + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                if (contentLength > 0) copyExactly(cin, uout, contentLength);
                uout.flush();

                List<String> responseHead = readHead(uin);
                if (responseHead == null || responseHead.isEmpty()) return;
                boolean switching = responseHead.get(0).contains("101");

                List<String> clientHead = new ArrayList<>();
                for (String line : responseHead) {
                    if (!switching && headerName(line).equals("connection")) continue;
                    clientHead.add(line);
                }
                if (!switching) clientHead.add("Connection: close");
                cout.write((String.join("\r\n", clientHead) + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                cout.flush();

                if (switching) {
                    // WebSocket tunnel: raw bidirectional splice until either side closes.
                    var down = pool.submit(() -> {
                        try {
                            uin.transferTo(cout);
                        } catch (IOException ignored) {
                        }
                        try {
                            client.shutdownOutput(); // pass the backend's close on, like nginx
                        } catch (IOException ignored) {
                        }
                    });
                    try {
                        cin.transferTo(uout);
                    } catch (IOException ignored) {
                    }
                    try {
                        upstream.shutdownOutput();
                    } catch (IOException ignored) {
                    }
                    try {
                        down.get();
                    } catch (Exception ignored) {
                    }
                } else {
                    // Upstream was asked to close after the response, so EOF frames it.
                    try {
                        uin.transferTo(cout);
                    } catch (IOException ignored) {
                    }
                    cout.flush();
                }
            }
        } catch (IOException ignored) {
            // client or upstream went away — normal during page navigation/teardown
        }
    }

    /** Reads an HTTP head (request or response) up to the blank line; null on EOF before any data. */
    private static List<String> readHead(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != -1) {
            sb.append((char) b);
            int len = sb.length();
            if (len >= 4 && sb.charAt(len - 4) == '\r' && sb.charAt(len - 3) == '\n'
                    && sb.charAt(len - 2) == '\r' && sb.charAt(len - 1) == '\n') {
                List<String> lines = new ArrayList<>();
                for (String line : sb.substring(0, len - 4).split("\r\n")) lines.add(line);
                return lines;
            }
            if (len > 64 * 1024) throw new IOException("HTTP head too large");
        }
        return null;
    }

    private static String headerName(String line) {
        int idx = line.indexOf(':');
        return idx < 0 ? "" : line.substring(0, idx).trim().toLowerCase(Locale.ROOT);
    }

    private static String headerValue(List<String> head, String name) {
        for (int i = 1; i < head.size(); i++) {
            if (headerName(head.get(i)).equals(name)) {
                return head.get(i).substring(head.get(i).indexOf(':') + 1).trim();
            }
        }
        return null;
    }

    private static long parseLong(String s) {
        try {
            return s == null ? 0 : Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void copyExactly(InputStream in, OutputStream out, long count) throws IOException {
        byte[] buf = new byte[8192];
        long remaining = count;
        while (remaining > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, remaining));
            if (n == -1) throw new IOException("Unexpected EOF in request body");
            out.write(buf, 0, n);
            remaining -= n;
        }
    }
}
