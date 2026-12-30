# JPro Playwright

Utilities and conventions for writing [Playwright](https://playwright.dev/java/) end-to-end tests against JPro/JavaFX applications running in a real browser.

A JPro app renders JavaFX into the browser and relays events back to the JVM over a WebSocket. Because of that round-trip — and because JavaFX controls are not native DOM elements — a few things (especially keyboard input) need a specific recipe. This module packages the recipes that work and documents the rules.

> **Status: experimental.** The helper API may change between releases. The conventions documented here are the durable part — they hold whether you use these helpers or drive Playwright directly.

## Dependency

A test-only library (it brings Playwright and JUnit 5 transitively).

Gradle:

```groovy
dependencies {
    testImplementation("one.jpro.platform:jpro-playwright:0.10.0")
}
```

Maven:

```xml
<dependency>
    <groupId>one.jpro.platform</groupId>
    <artifactId>jpro-playwright</artifactId>
    <version>0.10.0</version>
    <scope>test</scope>
</dependency>
```

## Quick start

Extend `JProPlaywrightTest`, start the app's JPro server, and drive it with Playwright.

```java
public class MyAppTest extends JProPlaywrightTest {

    static final File LOGS = new File(projectRoot(), "my-app/logs");

    @BeforeAll
    static void start() throws Exception {
        startServer(LOGS, gradleCommand(":my-app:jproStart"));
    }

    @AfterAll
    static void stop() throws Exception {
        stopAndAssertNoServerErrors(LOGS, gradleCommand(":my-app:jproStop"));
    }

    Page page;

    @BeforeEach
    void open() {
        page = newPage();
        page.navigate(BASE_URL + "/textinput");
        waitForRunning(page);            // wait until jpro-app data-status="running"
    }

    @AfterEach
    void close() {
        page.context().close();          // close the context, not just the page
    }

    @Test
    void typing() {
        JProInput.typeInto(page, ".jpro-id-textfield", "hello");
        JProInput.awaitText(page, ".jpro-id-echo", "hello");
    }
}
```

This module's own tests in `jpro-playwright/src/test` run against the `jpro-playwright:example` app and are the canonical worked examples.

## Selecting nodes: the `jpro-` prefix and mirrorCSSToDOM

A JavaFX `id`/`styleClass` is selectable only with DOM mirroring on, and always carries a `jpro-` prefix.

1. **Enable mirroring.** Add `jpro.mirrorCSSToDOM = true` to the app's `jpro.conf` (on the classpath). It is **off by default** — without it, `id`/`styleClass` are never sent to the browser and selectors match nothing.
2. **Use the `jpro-` prefix.** `setId("textfield")` → `".jpro-id-textfield"`; style class `foo` → `".jpro-foo"`. Since JPro 2026.4.0 the id is a CSS class, not a DOM id, because JavaFX ids need not be unique.

If a selector matches nothing, check these two first.

## Keyboard input

Use `JProInput` — it applies the sequence that works against a JPro control.

```java
JProInput.typeInto(page, ".jpro-id-field", "hello");   // click, wait until its input has the focus, then type
JProInput.awaitText(page, ".jpro-id-echo", "hello");   // poll for the round-trip result
```

The rules behind it, all observed against the example app:

- **Type with the real keyboard, after focusing.** `typeInto` clicks the field, waits until the `<input>` JPro renders inside it has the focus, then types via `page.keyboard()`.
- **`fill()` works on that `<input>`, not on the field.** `page.locator(".jpro-id-field input").fill("hello")` sets the whole value in one step; `fill()` on `.jpro-id-field` itself fails with *"Element is not an `<input>`, …"*.
- **Don't assert immediately; poll.** Each keystroke round-trips to the JVM and back, so use `awaitText` (or Playwright's auto-retrying `assertThat(locator).hasText(...)`).

**Commit (Enter):** JavaFX `onAction` handlers and `TextFormatter` converters fire on Enter, not per keystroke:

```java
JProInput.typeInto(page, ".jpro-id-field", "world");
JProInput.commit(page);                              // Enter
JProInput.awaitText(page, ".jpro-id-result", "WORLD");
```

**Special keys:** `JProInput.focus(page, selector)` then `JProInput.press(page, "Backspace" | "ArrowLeft" | "Control+A" | ...)`.

## Waiting for round-trips

Every interaction is asynchronous, so wait rather than read once.

- `waitForRunning(page)` — block until `jpro-app` reports `data-status="running"`; call after every `navigate`.
- `JProInput.awaitText(page, selector, expected)` — poll until the text matches (≈ Playwright's `assertThat(locator).hasText(expected)`).
- `PlaywrightTimeouts.withTimeout(budget, unit, label, op)` — wrap a Playwright wait in a 4-tier diagnostic budget (silent <50%, warn >50%, "too slow" >100%, "never completed" >200%). The op is called once per tier with that tier's timeout (50%, 50%, 100% of the budget), so it must be safe to repeat; a timed-out web-first `assertThat` counts as a timeout too.
- `JProWait.waitUntil(condition, state)` / `JProWait.waitForValue(expected, actual)` — poll a Java-side condition with the same tiers (default budget `JProWait.SETTLE_BUDGET_MS`); the failure message describes the state it last saw.
- `JProWait.waitForFunction(page, budgetMs, label, js, arg)` — `page.waitForFunction` with the tiered budget.
- `JProWait.ensureStaysValue(durationMs, expected, actual)` / `ensureStaysTrue(...)` — assert a value does *not* change for a while, failing at the first flicker. Use this instead of `page.waitForTimeout(...)` followed by a single read.

To assert something *didn't* happen (a label stayed empty), don't read once — that races the round-trip. Establish happens-before first: trigger an ordered probe (e.g. a click whose counter you `awaitText`); since the WebSocket is ordered, once the probe lands the earlier action was processed too.

## Server lifecycle

`startServer`/`stopServer` run an arbitrary command, so they're build-tool agnostic; the run fails on any server-side error.

- `startServer(logsDir, command...)` runs `command` from the project root, clears `logsDir`, and blocks until `/jpro/status/alive` returns 200. `PORT` comes from `-Djpro.test.port` or a free port in 9100–9200; `BASE_URL` derives from it.
- `stopAndAssertNoServerErrors(logsDir, command...)` stops it, dumps the logs (visible on CI even on failure), then fails if any log line looks like an exception (`ServerLogAssertions`).

`gradleCommand(":my-app:jproStart")` builds `./gradlew :my-app:jproStart -Pjpro.test.port=<PORT>`. The app's Gradle module wires the port to the JPro plugin:

```groovy
jpro {
    port = project.hasProperty('jpro.test.port') ? project.property('jpro.test.port') as int : 8080
    openURLOnStartup = false
}
```

For Maven or anything else, pass your own command (include `-Djpro.test.port`):

```java
startServer(LOGS, "mvn", "-pl", "my-app", "jpro:run", "-Djpro.test.port=" + PORT);
```

## Testing behind a reverse proxy

`PrefixProxy` serves the JPro server under a path prefix, the way `location /myapp/ { proxy_pass http://backend/; }` does in nginx, including the WebSocket. Use it to check that an app works when it is not mounted at the domain root.

```java
try (PrefixProxy proxy = new PrefixProxy("/myapp", PORT)) {
    page.navigate("http://localhost:" + proxy.port() + "/myapp/");
    waitForRunning(page);
}
```

## Catching browser-side errors

`BrowserErrorCollector` turns silent JS failures into test failures. Construct it right after the page; it records `console.error`, uncaught exceptions, and network failures.

```java
BrowserErrorCollector errors = new BrowserErrorCollector(page);
// ... drive the test ...
errors.assertNoErrors();   // in teardown
```

Note: JPro also forwards browser `console.error` into the server log, so `stopAndAssertNoServerErrors` catches those too — a test that intentionally provokes a browser error should not also assert a clean server log.

## Taking screenshots

Tests run headless, so a screenshot is often the only way to see the app. `JProPlaywrightTest` writes a PNG and logs its absolute path:

```java
screenshot(page, "after-typing");                       // full app
screenshot(page.locator(".jpro-id-textfield"), "field");   // one element, by id
```

Files go to `build/playwright-screenshots/` (override with `-Djpro.test.screenshotDir=...`); both return the path. Most useful in a `catch`/teardown to snapshot a failure.

## Installing the browser

Playwright drives a real browser (Chromium by default) that must be installed once per project. Add an install task and make `test` depend on it, so CI provisions the browser with no separate step:

```groovy
tasks.register('installPlaywright', JavaExec) {
    classpath = sourceSets.test.runtimeClasspath
    mainClass = 'com.microsoft.playwright.CLI'
    // --with-deps installs Linux system libs (CI)
    args = ['install', '--with-deps', System.getProperty('jpro.test.browser') ?: 'chromium']
}

test {
    dependsOn 'installPlaywright'
    environment 'PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD', '1'   // already provisioned; don't re-download
    ['jpro.test.port', 'jpro.test.browser', 'jpro.test.headless'].each { key ->
        if (System.getProperty(key) != null) systemProperty key, System.getProperty(key)
    }
    outputs.upToDateWhen { false }   // the app is started by a nested build Gradle can't track
}
```

Every `JProPlaywrightTest` subclass carries the JUnit tag `playwright` (`JProPlaywrightTest.TAG`). To keep `test` quick, run them in a task of their own:

```groovy
test {
    useJUnitPlatform { excludeTags 'playwright' }
}

tasks.register('playwrightTest', Test) {
    testClassesDirs = sourceSets.test.output.classesDirs
    classpath = sourceSets.test.runtimeClasspath
    useJUnitPlatform { includeTags 'playwright' }
    // plus the dependsOn, environment, systemProperty and upToDateWhen lines from the test block above
}
check.dependsOn 'playwrightTest'
```

Pass `-Djpro.test.headless=false` to watch the browser, and `-Djpro.test.browser=firefox|webkit` to run on another engine (both read by `JProPlaywrightTest`). A browser that fails to launch throws an `IllegalStateException` that names it as an environment fault, not a test failure.

## Gotchas

Mistakes that compile fine and then fail without pointing at the cause — scan here first.

- **`fill()` on `.jpro-id-field`** → Playwright throws "Element is not an `<input>`/…". Target the input inside it: `.jpro-id-field input`, or use `JProInput.typeInto(...)`.
- **Typing right after clicking** → dropped/missing characters. `typeInto` waits until the field's input has the focus first.
- **Asserting right after acting** → reads the stale value. Poll with `awaitText(...)`.
- **No `jpro.mirrorCSSToDOM = true`** → every selector matches nothing (it's off by default). Add it to `jpro.conf`.
- **Selecting by `#textfield` or `#jpro-textfield`** → matches nothing. Use `.jpro-id-textfield`.
- **No `jpro/html/defaultpage`** → routes return a static-file 404 ("Couldn't get resource for: 'jpro/html/…'") and the app never boots. Add `src/main/resources/jpro/html/defaultpage` with a `<jpro-app href="jpro/app/default" .../>` (see the `example` module).
- **Expecting `onAction`/`TextFormatter` per keystroke** → they fire on Enter (JavaFX commit). Call `JProInput.commit(page)` first.
- **Interacting before `waitForRunning(page)`** → events land on a half-loaded app and are lost.
- **Wrong `logsDir`** → "No 'Server started' marker found" on a clean run. Point it at the served module's `logs/`.
- **Browser not installed** → launch fails at startup with an `IllegalStateException`. Run the `installPlaywright` task once (with the same `-Djpro.test.browser`).
- **Test task reported UP-TO-DATE** → the tests silently don't run. Add `outputs.upToDateWhen { false }` (see above).
- **Polling `page.url()`** → never sees a URL the app sets through the history API, because the value is cached until another browser call. Poll `page.evaluate("location.href")`.
- **`page.waitForTimeout(...)` then a single read** → flaky on slow machines, slow on fast ones. Use `JProWait`.
