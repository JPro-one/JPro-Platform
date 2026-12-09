# Changelog

## 0.9.x

### 0.9.0 (unreleased)

Requires JPro 2026.5.0 or newer.

#### Breaking changes
* **JPro 2026.5.0:** the Platform uses the new `/jpro/` endpoints. Update your own HTML templates as described in
  the JPro 2026.5.0 changelog: `<jpro-app href="jpro/app/default">` and `${JPRO_ROOT}`-based URLs.

#### Features
* **jpro-routing:** apps work behind a reverse proxy that serves them under a path prefix, such as
  `https://example.com/myapp/`. Routes and `Request`s keep prefix-free paths (`/green`), while the address bar and
  link hrefs keep the prefix (`/myapp/green`). Absolute URLs such as `https://example.com/green` are used as
  written and leave the app. See "Running behind a reverse proxy with a path prefix" in the jpro-routing README.
* **jpro-auth:** relative OAuth2 redirect URIs such as `/auth/callback` include the path prefix of a reverse proxy
  and use the scheme the browser uses. Before, `https` was assumed for every host except `localhost`.
* **jpro-playwright:** `PrefixProxy` serves the JPro server under a path prefix, to test an app behind a reverse
  proxy.

#### Changes
* **JavaScript API:** all modules run JavaScript through `WebAPI.js()` instead of the deprecated `executeScript`
  methods, which JPro 2026.5.0 replaced.
* **jpro-webrtc:** when the JavaScript fails, the futures of `createOfferAndSetLocal`, `createAnswerAndSetLocal` and
  `addStream` now complete exceptionally. Before, they never completed.

#### Bugfixes
* **jpro-routing:** the browser's forward button works after going back. Before, going back dropped the forward
  history.
* **jpro-routing:** a redirect on the first load, after going back or forward, or after `gotoURL(url, false)`
  replaces the current history entry. Before, it added one, so the back button returned to the redirecting URL and was redirected again. On
  the desktop, `goBack()` onto a redirecting page keeps the forward history.
* **jpro-routing:** when a navigation finishes after a newer one was already shown, its result is ignored. Before, a
  slow page could replace the page the user navigated to in the meantime.
* **jpro-routing:** image URLs from `AppCrawler` point to `/jpro/app/default/resourcesencoded/`, so they load
  on JPro 2026.5.0.
* **jpro-html-scrollpane:** the embedded app uses the `jpro/app/` href, so the browser no longer logs a warning
  about the old `/app/` path.
* **jpro-playwright:** `startServer` waits for `/jpro/status/alive`.

## 0.8.x

### 0.8.2 (November 27, 2026)

#### Features
* **jpro-file:** `FileDropper.setAcceptDirectories(true)` delivers dropped directories on the desktop, and pickers
  have an `onShowing` handler, e.g. to update the initial directory.

#### Bugfixes
* **jpro-file:** a missing initial directory no longer stops a desktop picker from opening; it opens in the nearest
  existing parent.
* **jpro-auth-core:** `authenticate(...)` no longer throws a `NullPointerException` when the callback page has no
  login cookie (since 0.8.1).
* **jpro-scenegraph:** anonymous subclasses are shown by their named superclass, and the text of `Labeled` nodes
  is included.

### 0.8.1 (October 19, 2026)

#### Features
* **jpro-auth:** CI now tests the full login against a real Keycloak in Docker: the JPro example app, the browser
  redirect, the code exchange and the signed-in user (`./gradlew :jpro-auth:example:keycloakTest`).
* **jpro-auth-core:** authorization code logins are protected by `state`, PKCE and `nonce`, generated per login by
  `authorizeUrl(...)`; other callbacks are rejected. New: `authenticate(credentials, callbackParams)` and
  `configureHttpClient(...)`.
* **jpro-playwright:** `JProWait`, `CdpFileDrop`, known-issue patterns in `ServerLogAssertions`,
  `-Djpro.test.browser=firefox|webkit`, and environment variables for `startServer(...)`.

#### Bugfixes
* **jpro-auth-core:** tokens are checked for issuer, audience and signature for Google, Microsoft and Keycloak, with
  or without discovery. Introspection works, invalid ID tokens fail the login, and signing keys are cached.
* **jpro-auth-core:** providers no longer modify the given credentials. Fixes for Google `tokeninfo`,
  `TokenCredentials(user)` with opaque tokens, and providers sharing `JWTOptions`.
* **jpro-routing:** query parameters without a value or with `=` in the value parse.
* **jpro-sticky:** a sticky node in a long-lived `ScrollPane` no longer keeps the old page in memory after navigation.
* **jpro-flexbox:** a wrapping `FlexBox` reports enough height for children with wrapped text.

#### Removed
* **jpro-auth-core:** `JWTAuthenticationProvider`; use `TokenCredentials` with an OAuth2 provider.

#### Migration
* **jpro-auth-core:** if the token issuer differs from the configured site (e.g. Keycloak behind a proxy or in
  Docker), logins fail until you set it with `getOptions().getJWTOptions().setIssuer(...)`.
* **jpro-routing:** `Request` query parameters are now URL-decoded; remove your own decoding.

### 0.8.0 (September 30, 2026)

Requires JPro 2026.4.0 or newer.

#### New modules
* **jpro-sticky:** sticky and fixed positioning for JavaFX nodes, like CSS `position: sticky` and
  `position: fixed`. The same code works on the web and on the desktop. On the web the browser
  pins the node natively, so scrolling costs no JavaFX layout. A pinned node gets the `:stuck`
  pseudo-class.
* **jpro-css-grid:** `CssGrid` brings CSS Grid layout to JavaFX: `fr`, `minmax()` and `repeat()`
  tracks, named areas, line and span placement, dense auto-placement and alignment. All of it can
  be set in CSS, and `GridItem` places each child.

#### Features
* **jpro-file:** `cancelUpload()` stops an upload, `uploadStatusProperty()` reports its state, and
  failed or cancelled uploads can be restarted.
* **jpro-file:** the new FileUploadProgress tracks the combined progress of several uploads.
* **jpro-file:** the new DirectoryOpenPicker chooses a directory on the desktop. (#59)
* **jpro-file:** `FileDropper.setExtensionFilter(...)` now also applies on the web.
* **jpro-playwright:** `BrowserErrorCollector.ignoreMatching(...)` skips expected browser errors,
  and the new JProScroll scrolls a JPro page or ScrollPane with the mouse wheel to test sticky and
  fixed nodes.

#### Bugfixes
* On the web, `ExtensionFilter.ANY` accepts any file again. Since JPro 2026.1 it rejected every
  upload.
* A failed upload now fails its `uploadFileAsync()` future instead of never completing.
* On the desktop, a FileDropper without an extension filter no longer drops every file, and
  extensions are matched ignoring case.
* Links set with `LinkUtil.setLink` are no longer an extra Tab stop and show no browser focus
  outline.

#### Breaking
* **jpro-playwright:** select nodes by `.jpro-id-<id>` instead of `#jpro-<id>`, as JPro 2026.4.0
  mirrors a JavaFX id as a CSS class.
* **jpro-mail:** removed, as it was hardly used. The last version is 0.7.3.
* **jpro-file:** ExtensionFilter no longer handles directories (`DIRECTORY`, `allowDirectory()`
  and the `of(...)` overload with a boolean are gone). Use DirectoryOpenPicker instead.
  FileOpenPicker and FileDropper take files only and ignore dropped folders.
* **jpro-file:** the picker implementations moved to `one.jpro.platform.file.picker.impl`. Create
  pickers with the `create(...)` methods of FileOpenPicker, FileSavePicker and DirectoryOpenPicker.

## 0.7.x

### 0.7.3 (August 7, 2026)
Removed the old unmaintained JPMS dependencies. 

### 0.7.2 (June 29, 2026)

#### Features
* `jpro-auth-routing`: Added `RoutingAuth`, a high-level entry point for adding Google / OAuth2 / username-password login to a `RouteApp` (plus `dummy`/`defaultUser` logins for tests and desktop). See the module README and the `routing-auth` example.
* `jpro-webrtc`: Added a README and Javadoc, plus an `RTCPeerConnection.addStream(MediaStream)` convenience.
* `jpro-playwright`: New module with Playwright-based test utilities. (#122)

#### Bugfixes
* `jpro-routing`: Fixed a removed-children memory leak on JavaFX 25. (#115)

#### Breaking
* `jpro-auth-routing`: Renamed the auth route transformers from `*Filter` to `*Transformer` (`AuthBasicFilter`, `AuthBasicOAuth2Filter`, `AuthRestrictionFilter`) and `AuthUIProvider.createFilter()` to `createTransformer()`.
* `jpro-webrtc`: Encapsulated the public API — connection states are read-only properties (`connectionStateProperty()`, …), `getTracks()`/`getIceCandidates()` replace the public lists, `setOnNewIceCandidate`/`setOnNegotiationNeeded` replace the public callback fields, and `MediaStream.js` is now `MediaStream.js()`.

### 0.7.1 (June 14, 2026)

#### Bugfixes
* Updated SimpleFX to 3.3.3, fixing Maven dependency resolution. 0.7.0 failed for Maven consumers because the SimpleFX umbrella was a JAR used as a Maven `<parent>`, which dropped the transitive simplefx modules; `jpro-routing` and `jpro-dynamic-css` now depend on `simplefx-extended`.

### 0.7.0 (June 13, 2026)

#### Features
* `jpro-routing`: `Transformers.mapPage(Page -> Page)` applies a transform to the route's pages, leaving redirects and empty responses untouched.
* `jpro-routing`: `Page.withTitle`, `Page.withDescription`, `Page.withFullscreen` return a copy of a page with one property changed.

#### Improvements
* `jpro-routing`: Documented Pages, transformers, containers, popups and dev tools in the README.
* `jpro-routing`: Page-decorating transformers now preserve all page properties (`onClose`, `saveScrollPosition`, `handleRequest`, `subPage`), not only title/description/content/fullscreen.
* Updated SimpleFX to 3.3.2.
* The build derives its version from git tags (see `RELEASING.md`); releases are cut with `./tagRelease.sh X.Y.Z`.

#### Breaking
* `jpro-routing`: Renamed `View` to `Page`. Affects `Response.page(...)` (was `Response.view`), `SessionManager.getPage()` (was `getView`), `Page.fromNode(...)`, `subPage()`, and `NodePage`.
* `jpro-routing`: Renamed the `Filter` type (`Route => Route`) to `Transformer`. `Route.filter`/`filterWhen`/`filterWhenFuture` are now `transform`/`transformWhen`/`transformWhenFuture`; the `Filters` object is `Transformers` (with `Transformers.fullscreen` replacing `FullscreenFilter`); the built-in implementations are renamed (`ContainerTransformer`, `DevTransformer`, `StatisticsTransformer`, `StyleClassTransformer`, `StylesheetsTransformer`, `LinkHeaderTransformer`, `StatefulTransformer`, `RouteUtils.transition`/`sideTransition`). Authentication classes keep the `Filter` name (`AuthBasicFilter`, `AuthBasicOAuth2Filter`, `AuthRestrictionFilter`). The package `one.jpro.platform.routing.filter.container` is now `one.jpro.platform.routing.container`.

## 0.6.x

### 0.6.3 (May 25, 2026)

#### Features
* `jpro-mdfx`: Optional copy-to-clipboard button on code blocks via `-mdfx-add-copy-button: true;` (#104).
* `jpro-mdfx`: Code themes and grammars now accept absolute classpath paths or URIs (`file:`, `https:`, `jar:`). Custom grammars register via `MarkdownCodeBlock.languageToGrammar().put(...)` — closes #97. Builds on #103 by @Dansoftowner.
* `jpro-mdfx`: `MarkdownView.generateFencedCodeBlock(code, language)` override hook for custom code-block rendering (#102 by @Dansoftowner).
* `jpro-mdfx`: Horizontal scrolling for code blocks via `-mdfx-scrollable: true;` (#101 by @Dansoftowner).
* `jpro-mdfx`: `http`/`rest` syntax highlighting (#99 by @Dansoftowner).
* `jpro-routing`: `Filters.stylesheets(...)` / `Filters.styleClasses(...)` let stylesheets and style classes be declared as part of a Route, scoped to that route's subtree (#95, #96).

#### Improvements
* `jpro-mdfx`: Removed `javafx.fxml` from module dependencies (#98 by @Dansoftowner).
* `jpro-routing`: Redesigned `ContainerFilter` with a new `StatefulFilter` base. **Breaking**: removes `ContainerFactory` and `ContainerFilter.create(...)` (#95).

### 0.6.2 (April 1, 2026)

#### Improvements
* Changed `jpro-mdfx` dependency on the YouTube module to `requires static`, so applications that don't use YouTube integration no longer need `javafx.web` in their runtime image.

#### Bugfixes
* Fixed FlexBox `prefSize`/`minSize` computation to correctly simulate wrap line-breaking when the available dimension is known.
* Fixed links created via `LinkUtil.setLink` not behaving as proper browser links (no pointer cursor, no right-click "Open in new tab") due to inherited `pointer-events: none` from JPro's div wrapper. Required for JPro >= 2026.1.2.

### 0.6.1 (March 17, 2026)

#### Bugfixes
* Fixed `SEOUtils` to work correctly when JPro isn't used.
* Fixed regression for MDFX — code theme via CSS was not applied.

### 0.6.0 (March 2026)

#### Features
* Added FlexBox layout implementation.
* Added Dynamic CSS module, which allows defining a stylesheet via a string property — useful for live-editing CSS in examples.
* Added syntax-highlighted code blocks to `jpro-mdfx` using TextMate grammars via tm4javafx.

#### Improvements
* Improved documentation for FlexBox and dynamic CSS.
* Updated internal Scala and SimpleFX versions.
* Improved documentation structure, now better suited for the experimental [ai-docs](https://github.com/JPro-one/ai-docs) plugin.

## 0.5.x
### 0.5.8 (February 20, 2026)
#### Features
* Added AuthUIProvider to the `jpro-auth-routing` module. This filters can be used, to limit access to the whole app,
without the need to change anything in the RouteApp.
* Added the class AuthUIProvider - which simplifies making the different
authentication methods configurable in an application.
* Added new class `SEOUtil` to `jpro-routing-core` module. This can be used to mark certain nodes as H1, H2, etc. for SEO purposes.
* Added default 404 page to `jpro-routing`.
* Enhanced AppCrawler to track link sources and improve logging for redirects and dead links.

#### Improvements
* Improved redirect loop handling in `jpro-routing`.
* Updated various dependencies to their latest versions.
* Upgraded Gradle wrapper to version `8.14.2`.

#### Miscellaneous
* Removed AuthJwtFilter, because it was not used anywhere and seemed to be a leftover from the past.

#### Bugfixes
* `jpro-mdfx`, works now properly with JavaFX25. Previously the layouting of Listings was broken.
* Fixed Auth to use Base64 encoder instead of Base64URL encoder for the Authorization header.
* Fixed OAuthFilter to check the redirect URI correctly when it contains the full domain.
* Fixed Statistics Filter min-width issue that could break the layout of the application.
* Fixed ctrl+click default behavior for links in `jpro-routing`.

### 0.5.7 (June 5, 2025)

#### Features
* Added for `jpro-mdfx` new StyleClasses `top`, `right`, `bottom`, `left` to the `MarkdownView` class.
These can be used to style tables in markdown.
* Moved CopyUtil from jpro-routing-core to jpro-utils. It's now written in Java and doesn't add Scala dependencies.
* Added the `UserPlatform` class to `jpro-util`. It now detects the user’s platform and determines the appropriate action key. This functionality is particularly valuable for JPro, as it operates seamlessly within the browser.
* Added SizeTester to `jpro-routing`, which allows to ensure that the whole app is responsive.
* Reworked `jpro-routing-popup` API.

#### Improvements
* Removed Logback runtime dependency from `jpro-file` module.

#### Bufixes
* Fixed bug in `jpro-mdfx`, when using MDFXUtil to extract chapters, some header like H3 were removed.
* Improved the MemoryTester for `jpro-routing` which allows to automatically check your app for memory-leaks as a unit test.

### 0.5.6 (March 14, 2025)

#### Bugfixes
* Fix initialization values for native file choosers in the `jpro-file` module before displaying dialogs.
* Modify `NodeUtils.addEventHandler` in the `jpro-file` module to replace the existing handler with the new one.
* Update `ExtensionFilter.toJavaFXExtensionFilter` in the `jpro-file` module to support extension filters for
directories.

----------------------

### 0.5.5 (March 13, 2025)

#### Features
* Introduced new methods `Filters.description` and `Filters.titleAndDescription` to enhance filtering capabilities.

#### Bugfixes
* Fixed a regression introduced in version `0.5.3` that prevented file choosers from initializing with the correct
directory and file name.

----------------------

### 0.5.4 (February 28, 2025)

#### Improvements
* Integrate the modularized versions of `jjwt-api`, `jjwt-impl` and `jjwt-orgjson` libraries into to `jpro-auth-core` to
produce a fully JPMS-compliant module.

----------------------

### 0.5.3 (February 27, 2025)

#### Features
* `JWT Handling Migration`: Transition from Auth0 to JJWT (Java JWT) for managing JSON Web Tokens. This migration
improves functionality and maintainability by eliminating third-party dependencies, such as Guava.
* `Directory Handling Enhancements`: Redefined the behavior of `jpro-file` for handling directories. Extension Filters
now include an `allowDirectory` flag. Additionally, the `DirectoryOpenPicker` has been removed; instead, the
`FileOpenPicker`, `FileSavePicker`, and `FileDropper` components now support directory operations.

----------------------

### 0.5.2 (February 4, 2025)

#### Features
* Added DirectoryOpenPicker to the jpro-file module. This allows the user to select a directory instead of a file.

#### Bugfixes
* Fixed issue, with jpro-file. FileDropper file extensions are now handled case-insensitive, like in the rest of jpro-file.

----------------------

### 0.5.1 (January 31, 2025)

#### Features
* Routing, added `Filters.title(String title)` method to set the title of the page.
* Added simple Filters for error and notfound pages.
* Markdown: Added utility class `MDFXUtil.java`.

#### Improvements
* Updated **JPro** to version `2025.1.0`.
* Updated **JavaFX** dependencies to version `17.0.14`.
* Updated **SimpleFX** dependencies to version `3.2.40`.

#### Bugfixes
* Fixed weak listeners setup in `jpro-file` module.
* MDFX now properly handles escaped characters in the markdown text.
* Fixed issue with the ImageManager. Sometimes the image didn't update correctly.

----------------------

### 0.5.0 (November 25, 2024)

#### Improvements
* Synchronize selected extension filter for the native file choosers in the `jpro-file` module.

#### Bugfixes
* Resolved an issue in the native implementation of `FileOpenPicker` and `FileSavePicker` within the `jpro-file` module
that prevented the addition of duplicate event handlers to the provided node.

----------------------

## 0.4.x

### 0.4.4 (November 8, 2024)

#### Improvements
* Updated **JPro** to version `2024.4.1`. Starting with this release `jpro-webapi` module is pulled from Maven Central
Repository.

#### Features
* Merge the content of `internal-openlink`, `internal-util`, `freeze-detector` and `tree-showing` modules under the
`jpro-utils` module. This module will offer essential tools to enhance the development of **JPro/JavaFX** applications.

----------------------

### 0.4.3 (October 31, 2024)

#### Improvements
* Configure publishing of the all `JPro Platform` modules to the Maven Central repository.

----------------------

### 0.4.2 (October 18, 2024)

#### Improvements
* Updated **JPro** to version `2024.3.3`.
* Updated **SimpleFX** dependencies to version `3.2.37`.
* Updated **JNodes** dependencies to version `0.8.3`.
* Enable TestFX unit tests on the CI pipeline and use Monocle to enable the `headless` mode.
* Integrate modularized versions of `TestFX` and `Monocle` into our testing infrastructure in alignment with the Java
Platform Module System.
* Integrate modularized versions of `eclipse-collections-api` and `eclipse-collections` libraries to the platform to
produce JPMS-compliant modules.

#### Features
* Register an `extensionFilters` listener to the native (desktop) implementation FileSavePicker in the `jpro-file`
module. The listener can be used to filter the files that are displayed in the file save picker dialog based on the file
extension.

#### Bugfixes
* Fixed the binding of the port in the local server implementation inside the `jpro-core` module to occur only when
necessary, rather than during server creation.
* Fixed exception thrown on Windows platform when using FileStorage class from `jpro-file` module to create temporary
files.

----------------------

### 0.4.1 (August 29, 2024)

#### Features
* Make the `jpro-auth-core` module JPMS-compliant.

#### Improvements
* Updated **JPro** to version `2024.3.2`.
* Updated **JavaFX** dependencies to version `17.0.12`.
* Updated **SimpleFX** dependencies to version `3.2.36`.

----------------------

### 0.4.0 (July 11, 2024)

#### Features
* Implemented and added `jpro-mail` module to the platform. This module provides an API to send emails from a 
JavaFX/JPro application.

#### Improvements
* Updated **JPro** to version `2024.3.0`.
* Updated **SimpleFX** dependencies to version `3.2.35`. The `SimpleFX` modules are in compliance with the Java 
Platform Module System.
* Updated **JMemoryBuddy** dependency to version `0.5.6`. This module is also now in compliance with the Java Platform
Module System.
* Updated **JNodes** dependencies to version `0.8.2`.
* Added `popup` sample application to the examples list for the `jpro-routing-popup` module.

#### Bugfixes
* Export `jpro-routing-core` module from `jpro-routing-dev` module to make it available externally when only
`jpro-routing-dev` is included in the project.
* Fixed some dependency requirements in the `JPro Routing` modules.
* Fixed the stylesheet path in the `jpro-routing-popup` module for the SimplePopup control.

----------------------

## Old Versions

### 0.3.2 (June 12, 2024)

#### Improvements
* Improved error handling in the `jpro-sipjs` module.

#### Bugfixes
* Fixed URI normalization for local addresses ikn the `jpro-auth-core` module.
* Fixed a NPE thrown if the session only has redirects in the `jpro-routing-core` module.
* Routing refreshes no longer adds a new entry to the browser's history.
* Fixed hangup button in the SipJS Demos. If an error happens, getting a screen, it is now logged.
Screen sharing button "toggles" now it's state - making it possible to switch back to video.

----------------------

### 0.3.1 (May 14, 2024)

#### Bugfixes
* Fixed the retrieval of the domain from the request in the Request class in the `jpro-routing-core` module. Now `domain`
in the route is correctly matched with the request domain.
* Fix the server url when `useLoopbackIpAddress` OAuth2 option is used.

----------------------

### 0.3.0 (May 6, 2024)

#### Improvements
* Updated **JPro** to version `2024.2.0`.
* Updated **JavaFX** dependencies to version `17.0.11`.
* Updated **SimpleFX** dependencies to version `3.2.33`.
* Some minor SipJS improvements.

----------------------

### 0.2.17 (May 1, 2024)

#### Features
* Added `runAsync` method to the `CommandRunner` class in the `jpro-internal-util` module. This method can be used
  to run a command asynchronously. This is useful for long-running commands that should not block the main thread.

----------------------

### 0.2.16 (April 8, 2024)

#### Features
* Added `setPrintToConsole` method to CommandRunner class in the `jpro-internal-util` module. This method can be used
  to set the print output of the command runner to the console. This is useful for debugging purposes.

----------------------

### 0.2.15 (March 21, 2024)

#### Improvements
* Updated **SimpleFX** dependencies to version `3.2.32`.
* Added `ensemble` running command in the documentation.

#### Features
* Added native support to `jpro-media` module for the Linux `arm64` architecture.
* Added `getAttribute(String key)` method to the User class in `jpro-auth-core` module. This will help developers to
easily retrieve attributes from the user object. Add also `getEmail()` method to simplify the retrieval of the email
from the attribute.
* Added `UserSession` class to the authentication filters to simplify the User storage and retrieval process.

#### Bugfixes
* Minor fixes and documentation improvements.

----------------------

### 0.2.14 (March 5, 2024)

#### Changes
* Renamed `jpro-sessions` module to `jpro-session`.

----------------------

### 0.2.13 (February 14, 2024)

#### Features
* Added `jpro-internal-util` module to the platform. This module contains internal utilities that are used by other
  modules in the platform. `PlatformUtils` moved from `jpro-internal-openlink` to this module in the process.

----------------------
### 0.2.12 (February 7. 2024)

#### Improvements
* Updated **SimpleFX** to version `3.2.30`.

#### Features
* Added the `jpro-scenegraph` module, which can be used to create a human and AI friendly 
  String representation of a scene graph.

----------------------
### 0.2.11 (January 22, 2024)

#### Features
* Added `basic` authentication API to the `jpro-auth-core` module. This API can be used to authenticate users
  with a username and password. Checkout the `jpro-auth-core` module documentation for more details or the provided
  example on how to use it.
* Added `AuthFilter` to the `jpro-auth-routing` module. This filter can be used to authenticate users with a 
  username and password. Checkout the `jpro-auth-routing` module documentation for more details or the provided
  example on how to use it.

#### Changes
* Renamed authentication filter classes in the `jpro-auth-routing` module to be more consistent with the rest of the
  platform. Specifically, the `OAuth2Filter` class was renamed to `AuthOAuth2Filter` and the `JWTFilter` class was
  renamed to `AuthJWTFilter`.

#### Improvements
* Updated JPro dependencies to version `2024.1.0`.
* Updated **JavaFX** dependencies to version `17.0.10`.
* Improved the `jpro-auth-core` module documentation.

----------------------
### 0.2.10 (December 29, 2023)

#### Features
* Added `IncrementalLoading` to the routing module. Checkout the routing documentation for more details.
* In the `jpro-auth-core` module added Google specific implementation for token introspection.

#### Improvements
* The statistics and dev filter now have backgrounds and a slightly better design.
* Improved the FreezeDetector module.
* Added ContainerVBox which can be used to create a `ContainerFilter`.
* Simplify the authorization process for a given OAuth2 authentication provider via the `jpro-auth-routing` module
by calling the `OAuth2Filter.authorize` method.

----------------------
### 0.2.9 (December 21, 2023)

#### Changes
* Moved Methods from RouteUtils to Route - for more consistent APIs.
* Removed the methods Route.getView and Route.getNode for more consistent APIs.

#### Improvements
* Added Documentation for `jpro-routing` modules.

----------------------
### 0.2.8 (December 19, 2023)

#### Changes
* Changed the types in the Routing. In most cases these are still compatible because utility methods are used.
  This made the API easier to use by hiding complexity which is only needed in rare cases. 
  - Before: `Route: Request => FXFuture[Response]`
  - Now: `Route: Request => Response` where `Response: FXFuture[ResponseResult]`

* Fixed parts of the `Route.when` api, which had unexpected argument types.
* Removed `ResponseUtils.redirect` and replaced it with `Response.redirect` and also added `Response.fromNode`

#### Improvements
* Updated JPro to version `2023.3.3`.
* Simplified the creation and usage of all OpenID based OAuth2 authentication providers in the `jpro-auth-core` module.
* Added `login` example for JPro Auth modules. This example shows how to use the JPro Auth modules to authenticate
  users in a JPro application. Simplify the launch of examples in the process.

#### Features
* Added `jpro-auth-routing` module to the platform that provides the API to simplify the combination of  routing 
  capabilities during the authentication process. Simultaneously, `jpro-auth` module was renamed to `jpro-auth-core`
  and everything under `one.jpro.platform.auth` package was moved to `one.jpro.platform.auth.core` package.

#### Bugfixes
* Fixed web implementation of the `mediaView` **freezing** after the node was removed from the scene and then added 
  back.

----------------------
### 0.2.7 (December 8, 2023)

#### Improvements
* Updated JPro to version `2023.3.2`.
* Updated **SimpleFX** to version `3.2.27`.
* Improve documentation for the `jpro-media` module.

#### Features
* Added `jpro-file` module to the platform. For more information, navigate to the 
  [jpro-file](https://github.com/JPro-one/JPro-Platform/tree/main/jpro-file#readme) module.
* Added `jpro-webartc` module to the platform. Provides an API to use WebRTC in JPro running application.
* Added `jpro-youtube` module to the platform. Makes easy to embed a YouTube video by simply using `YoutubeNode`.
* Added `ensemble` module to publish platform examples.
* Added Image and YouTube extensions to the `jpro-mdfx` module.
* Added Domain Filters to the `jpro-routing-core` module. This is a simple example on how to use it:

```java
public class DomainExample extends RouteApp {
  @Override
  public Route createRoute() {
    return Route.empty()
            .domain("127.0.0.1", request -> FXFuture.unit(new Redirect("http://localhost:" +
                    request.port() + request.path() + toQueryString(request.queryParameters()))));
  }
}
```

#### Bugfixes
* In `jpro-media` module, correctly reassign a media engine to the 
  [WebMediaView](https://github.com/JPro-one/JPro-Platform/blob/main/jpro-media/src/main/java/one/jpro/platform/media/WebMediaView.java) 
  by calling `setMediaEngine` method when running via JPro.
* In `jpro-media` module, correctly resize the video element in the
  [WebMediaView](https://github.com/JPro-one/JPro-Platform/blob/main/jpro-media/src/main/java/one/jpro/platform/media/WebMediaView.java)
  after calling `setMediaEngine` method when running via JPro.

#### Changes
* In the `jpro-auth` module, the package named `one.jpro.platform.auth.oath2` was correctly renamed to 
`one.jpro.platform.auth.oauth2`.

----------------------
### 0.2.6 (September 28, 2023)

#### Improvements
* Updated JPro to version `2023.3.0`.
* Update **SimpleFX** to version `3.2.25`.

#### Features
* Add `deleteCache` script for Windows platform. This script is used to delete the jars related to JPro Platform
  modules from Gradle and Maven locally on Windows.

#### Bugfixes
* Provide a more compatible solution to open URls on Windows platform via the OpenLink internal module.

----------------------
### 0.2.5 (September 28, 2023)

#### Improvements
* Improved **Null** checks for URLs and logging in the OpenLink internal module.

#### Bugfixes
* ScrollPane hotfix applied in the `jpro-scrollpane` module.

----------------------
### 0.2.4 (September 27, 2023)

* Migrating everything from `JPro Utils` to the platform. Change module prefixes to `one.jpro.platform` 
  in the process.
* Importing `jpro-routing` projects under the platform.
* Add `jpro-image-manager` module to the platform.
* Add `jpro-mdfx` module to the platform.
* Add `jpro-internal-openlink` module to the platform.
* Add `deleteCache` script for Linux/macOS platform. This script is used to delete the jars related to JPro Platform
  modules from Gradle and Maven locally on Linux/macOS.

#### Features
* Added new **StatisticsFilter** to the `jpro-routing-core` module.
* Java version compatibility for the Openlink module is now set to `11`.

#### Bugfixes
* Fixed routing on the desktop platform.