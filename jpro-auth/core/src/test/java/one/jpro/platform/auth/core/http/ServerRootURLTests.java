package one.jpro.platform.auth.core.http;

import com.jpro.webapi.WebAPI;
import one.jpro.platform.auth.core.http.impl.JProServerImpl;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/**
 * Tests for {@link HttpServer#getServerRootURL()}, which relative OAuth2 redirect URIs are resolved against.
 */
public class ServerRootURLTests {

    @Test
    public void inTheBrowserTheRootIncludesTheReverseProxyPrefix() {
        WebAPI webAPI = mock(WebAPI.class);
        when(webAPI.getServerRootURL()).thenReturn("https://example.com/myapp");
        assertEquals("https://example.com/myapp", new JProServerImpl(webAPI).getServerRootURL());
    }

    @Test
    public void onTheDesktopTheRootIsBuiltFromHostAndPort() {
        HttpServer local = mock(HttpServer.class, CALLS_REAL_METHODS);
        doReturn("localhost").when(local).getServerHost();
        doReturn(8080).when(local).getServerPort();
        assertEquals("http://localhost:8080", local.getServerRootURL());

        HttpServer remote = mock(HttpServer.class, CALLS_REAL_METHODS);
        doReturn("example.com").when(remote).getServerHost();
        doReturn(-1).when(remote).getServerPort();
        assertEquals("https://example.com", remote.getServerRootURL());
    }
}
