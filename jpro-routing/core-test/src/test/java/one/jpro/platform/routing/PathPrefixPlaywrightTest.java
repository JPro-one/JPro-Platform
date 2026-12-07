package one.jpro.platform.routing;

import com.microsoft.playwright.Page;
import one.jpro.platform.playwright.BrowserErrorCollector;
import one.jpro.platform.playwright.JProInput;
import one.jpro.platform.playwright.JProPlaywrightTest;
import one.jpro.platform.playwright.JProWait;
import one.jpro.platform.playwright.PrefixProxy;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies in a real browser that routing works behind a reverse proxy that serves the app under a
 * path prefix: routes see prefix-free paths, while the address bar and link hrefs keep the prefix.
 */
public class PathPrefixPlaywrightTest extends JProPlaywrightTest {

    private static final File LOGS_DIR = new File(projectRoot(), "jpro-routing/example/logs");
    private static final String PREFIX = "/myapp";

    private static PrefixProxy proxy;
    private static String base;

    @BeforeAll
    static void startJProServer() throws Exception {
        startServer(LOGS_DIR, gradleCommand(":jpro-routing:example:jproStart", "-Psample=query-playwright"));
        proxy = new PrefixProxy(PREFIX, PORT);
        base = "http://localhost:" + proxy.port() + PREFIX;
    }

    @AfterAll
    static void stopJProServer() throws Exception {
        if (proxy != null) proxy.close();
        stopAndAssertNoServerErrors(LOGS_DIR, gradleCommand(":jpro-routing:example:jproStop"));
    }

    private Page page;
    private BrowserErrorCollector browserErrors;

    @BeforeEach
    void openPage() {
        page = newPage();
        browserErrors = new BrowserErrorCollector(page);
    }

    @AfterEach
    void closePage() {
        if (page != null) page.context().close();
        if (browserErrors != null) browserErrors.assertNoErrors();
    }

    private void awaitText(String id, String expected) {
        JProWait.waitForValue(expected, () -> JProInput.getText(page, ".jpro-id-" + id));
    }

    private void awaitURL(String expected) {
        // page.url() is cached and only refreshed by other browser calls
        JProWait.waitForValue(expected, () -> page.evaluate("location.href"));
    }

    private String href(String id) {
        return (String) page.locator(".jpro-id-" + id)
                .evaluate("e => (e.closest('a') || e.querySelector('a')).getAttribute('href')");
    }

    @Test
    void absoluteLinkToTheSameOriginStaysOutsideThePrefix() {
        page.navigate(base + "/query");
        waitForRunning(page);
        awaitText("keys", "");
        assertEquals("http://localhost:" + proxy.port() + "/outside", href("absolute-link"));
    }

    @Test
    void redirectFromTheRootKeepsThePrefix() {
        page.navigate(base + "/");
        waitForRunning(page);
        awaitText("path", "/query");
        awaitURL(base + "/query");
    }

    @Test
    void redirectOnTheFirstLoadAddsNoHistoryEntry() {
        page.navigate(base + "/query");
        waitForRunning(page);
        awaitText("path", "/query");
        Object withoutRedirect = page.evaluate("history.length");

        Page redirected = newPage();
        try {
            redirected.navigate(base + "/");
            waitForRunning(redirected);
            JProWait.waitForValue(base + "/query", () -> redirected.evaluate("location.href"));
            assertEquals(withoutRedirect, redirected.evaluate("history.length"));
        } finally {
            redirected.context().close();
        }
    }

    @Test
    void goingBackOntoARedirectKeepsTheForwardHistory() {
        page.navigate(base + "/query");
        waitForRunning(page);
        awaitText("keys", "");
        page.evaluate("p => { history.pushState(null, null, p + '/'); history.pushState(null, null, p + '/query?next=z'); }", PREFIX);

        page.goBack();
        awaitURL(base + "/query");

        page.goForward();
        awaitURL(base + "/query?next=z");
        awaitText("keys", "next");
    }

    @Test
    void deepLinkIsRoutedWithoutThePrefix() {
        page.navigate(base + "/query?next=a%26b");
        waitForRunning(page);
        awaitText("path", "/query");
        awaitText("param-next", "[a&b]");
    }

    @Test
    void linksKeepThePrefixWhenClickedGoneBackAndReloaded() {
        page.navigate(base + "/query");
        waitForRunning(page);
        awaitText("keys", "");

        assertEquals(PREFIX + "/query?next=a%26b&space=x+y", href("encoded-link"));

        page.locator(".jpro-id-encoded-link").click();
        awaitText("keys", "next,space");
        awaitURL(base + "/query?next=a%26b&space=x+y");

        page.goBack();
        awaitText("keys", "");
        awaitURL(base + "/query");

        page.goForward();
        awaitText("keys", "next,space");
        awaitURL(base + "/query?next=a%26b&space=x+y");

        page.reload();
        waitForRunning(page);
        awaitText("path", "/query");
        awaitText("param-next", "[a&b]");
    }
}
