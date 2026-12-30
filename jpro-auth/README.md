# JPro Auth

## Introduction

Rely on this library to add sophisticated authentication and authorization to your **JPro/JavaFX**. At the core, it
provides the interfaces and classes that can be used as a foundation during the authentication and authorization
process, backed by different providers that can also be created, extended or customized via a fine control access with
a degree of customization that can accommodate even the most complex security requirements. By implementing the OAuth
2.0 specifications (the industry-standard protocol for authorization) and to some extent OpenID Connect Discovery, it
allows us to integrate with a wide range of identity providers, including Google, Microsoft, Keycloak and more. To
enhance performance and responsiveness, it supports asynchronous operations preventing UI blocking during authentication
processes.

## Features

- Authentication Simplified
- Flexible and Scalable Architecture
- Comprehensive Identity Providers
- Versatile Authentication Support
- Advanced Protocol Implementation
- Asynchronous Operations

## Architecture Overview

1. Basic concepts
    - **Authentication**: The process of verifying the identity of a user.
    - **Authorization**: The process of verifying whether a user has the necessary permissions to perform a task or to
      access a resource.
    - **Credentials**: A set of data that is used to authenticate a user. The data can be a username and password, or a
      JWT token, or other authentication methods such as OAuth2 that is issued by an identity provider.
    - **Authentication Provider**: An authentication provider is a system or service that verifies and confirms the
      identity of users seeking to access an application or service. It validates user credentials, such as usernames
      and passwords or security tokens, to ensure that users are authenticated.

2. Advanced concepts
    - **Identity Provider**: A service  that authenticates users and issues credentials to third-party applications or
      websites, enabling users to access these services without the need to create new accounts. Examples of identity
      providers include Google, Microsoft, and Keycloak, among other OAuth2 providers.
    - **OAuth2**: An open standard for access delegation, widely utilized to allow internet users to grant websites or
      applications access to their information without sharing their passwords. It provides a secure and standardized
      method for authorization across different services.
    - **OpenID Discovery**: An open standard for authentication, commonly used as a way for Internet users to log in to
      websites or applications using their existing accounts from other websites but without giving them the passwords.

3. Supported OAuth2 flows:
    - **Authorization Code Flow**: This is the most commonly used flow, where the user is redirected to the
      identity provider to authenticate and authorize the application. The authorization code grant type is used to
      obtain both access tokens and refresh tokens and is optimized for confidential clients. This flow is defined
      as part of the OAuth 2.0 specification in [RFC 6749, section 4.1](https://tools.ietf.org/html/rfc6749#section-4.1)
    - **Password Credentials Flow**: This flow is suitable in cases where the resource owner has a trust
      relationship with the client, such as the device operating system or a highly privileged application. The
      authorization server should take special care when enabling this grant type and only allow it when other
      flows are not viable. This flow is defined as part of the OAuth 2.0 specification in [RFC 6749, section 4.3](https://tools.ietf.org/html/rfc6749#section-4.3)
    - **Client Credentials Flow**: This flow involves an application exchanging its application credentials, such
      as client ID and client secret, for an access token. This flow is best suited for Machine-to-Machine (M2M)
      applications, such as CLIs, daemons, or backend services, because the system must authenticate and authorize
      the application instead of a user. This flow is defined as part of the OAuth 2.0 specification in
      [RFC 6749, section 4.4](https://tools.ietf.org/html/rfc6749#section-4.4)
    - **JWT Flow**: This flow is similar to the authorization code flow, but instead of returning an authorization
      code, the authorization server returns a signed JWT token. This flow is suitable for clients that cannot
      maintain the confidentiality of their client secret, such as native applications. This flow is defined as
      part of the OAuth 2.0 specification in [RFC 7523, section 2.1](https://tools.ietf.org/html/rfc7523#section-2.1)

4. Core Classes and Interfaces
    - The **User** class is the main implementation of the **Authentication** interface and holds information
      like `name`, optional `roles` and optional `attributes`. After a successful authentication, this information
      is immutable and cannot be changed unless a new instance is created. While roles can be used for authorization
      purposes, attributes can be used to hold additional information about the user and authentication metadata.
    - The **UserManager** provides user management capabilities, such as creating, updating and deleting users. This
      interface should be implemented depending on the needs of the application and chosen solutions.
    - The **Credentials** interface is the base interface for all credentials. Currently, there are three
      implementations:
        1. **UsernamePasswordCredentials**: This is the most basic implementation of the **Credentials** interface and
           holds a `username` and `password`.
        2. **TokenCredentials**: This implementation holds a JWT token issued by an identity provider.
        3. **OAuth2Credentials**: This implementation holds the `accessToken`, `idToken` and `refreshToken` issued by an
           OAuth2 provider.
    - The **AuthenticationProvider** interface is the base interface for all authentication providers. Authentication is
      done asynchronously by calling the `authenticate` method with a given Credentials object, resulting in a User
      object. There are two major implementations:
        1. **BasicAuthenticationProvider**: This is the most basic implementation and can be used to authenticate users
           with a `username` and `password`.
        2. **OAuth2AuthenticationProvider**: This implementation can be used to authenticate users with an OAuth2 based
           providers. Currently, we provide ready to be used, out of the box, pre-configured classes for known
           providers like Google, Microsoft and Keycloak. However, it is still possible to create a custom ones for any
           OAuth2 provider.
    - **Option** classes are used to configure the authentication and authorization process, increasing the flexibility
      of the API.
    - The **AuthAPI** class is the main entry point to the authentication and authorization process. It provides methods
      to authenticate users with a given **AuthenticationProvider** and to authorize users with a given **Credentials**
      object.

## Getting Started

### Configuration

The `jpro-auth-core` module contains the core classes and interfaces to implement authentication and authorization
processes. Add the following configuration to your project based on the build tool you are using:

- Gradle
    ```groovy
    dependencies {
          implementation("one.jpro.platform:jpro-auth-core:0.10.0")
    }
    ```
- Maven
    ```xml
    <dependencies>
      <dependency>
        <groupId>one.jpro.platform</groupId>
        <artifactId>jpro-auth-core</artifactId>
        <version>0.10.0</version>
      </dependency>
    </dependencies>
    ```

The `jpro-auth-routing` module provides additional API to simplify the combination of the routing capabilities during
the authentication process. Add the following configuration to your project based on the build tool you are using:

- Gradle
    ```groovy
    dependencies {
          implementation("one.jpro.platform:jpro-auth-routing:0.10.0")
    }
    ```
- Maven
    ```xml
    <dependencies>
      <dependency>
        <groupId>one.jpro.platform</groupId>
        <artifactId>jpro-auth-routing</artifactId>
        <version>0.10.0</version>
      </dependency>
    </dependencies>
    ```

**Note**: The `jpro-auth-core` module will automatically be included as a dependency of the `jpro-auth-routing` module,
so there is no need to add it explicitly.

### Usage

- The following example shows how to authenticate a user with a username and password using the
  `BasicAuthenticationProvider` in combination with `UsernamePasswordCredentials` class.
    ```java
    public class BasicAuthExample {
        public static void main(String[] args) {
            // Create a basic AuthenticationProvider with a single role "USER"
            BasicAuthenticationProvider basicAuthProvider = AuthAPI.basicAuth()
                    .roles(Set.of("USER"))
                    .create();
            
            // Username and Password Credentials holds the username and password
            UsernamePasswordCredentials credentials = new UsernamePasswordCredentials("someuser", "somepassword");
            
            // Authenticate the user with the credentials
            basicAuthProvider.authenticate(credentials)
                    .thenAccept(user -> {
                        System.out.println("User authenticated: " + user.getName());
                    })
                    .exceptionally(throwable -> {
                        System.out.println("Authentication failed: " + throwable.getMessage());
                        return null;
                    });
        }
    }
    ```
  
### Combined with the Routing API
Adding the `jpro-auth-routing` dependency lets you wire authentication into a `RouteApp`.

The easiest way is **`RoutingAuth`** — a single, central configuration that declares your login
methods and produces the login UI, the login page and the route transformers:

```java
RoutingAuth auth = RoutingAuth.config()
        .google(CLIENT_ID, CLIENT_SECRET)
        .usernamePassword(userManager)
        .build(this);

return Route.empty()
        .and(protectedRoutes.transform(auth.requireLogin()))
        .transform(auth.install());   // serves /login + handles callbacks
```

See the [`jpro-auth-routing` README](routing/README.md) for the full guide (it also covers dummy /
desktop "local user" logins). The lower-level building blocks below are what `RoutingAuth` is built
on, for when you need finer control:

- `UserSession` — stores the logged-in `User` in the JPro session.
- `AuthUIProviders` — factories for the login UI (`createGoogle`, `createOAuth2`, `createBasicProvider`, `dummy`, `combine`).
- `AuthBasicTransformer` — route transformer for username/password authentication.
- `AuthBasicOAuth2Transformer` — route transformer for OAuth2/OpenID authentication.

**Username/password** with `BasicAuthenticationProvider` and `AuthBasicTransformer`:

```java
public class BasicLoginApp extends RouteApp {

    private final UserManager userManager = new InMemoryUserManager();
    private final BasicAuthenticationProvider basicAuthProvider = AuthAPI.basicAuth()
            .userManager(userManager)
            .roles("USER", "ADMIN")
            .create();
    private final UsernamePasswordCredentials credentials = new UsernamePasswordCredentials();

    private static final SessionManager sessionManager = new SessionManager("basic-login-app");
    private UserSession userSession;

    @Override
    public Route createRoute() {
        var session = WebAPI.isBrowser() ? sessionManager.getSession(getWebAPI())
                                         : sessionManager.getSession("user-session");
        userSession = new UserSession(session);
        var authUIProvider = AuthUIProviders.createBasicProvider(basicAuthProvider, userSession);

        return Route.empty()
                .and(Route.get("/", request -> userSession.isLoggedIn()
                        ? Response.redirect("/user/signed-in")
                        : Response.node(authUIProvider.createAuthenticationNode())))
                .when(request -> userSession.isLoggedIn(), Route.empty()
                        .and(Route.get("/user/signed-in", request -> Response.node(new SignedInPage(this)))))
                .transform(AuthBasicTransformer.create(basicAuthProvider, credentials,
                        user -> {
                            userSession.setUser(user);
                            return Response.redirect("/user/signed-in");
                        },
                        error -> Response.node(new ErrorPage(error))));
    }
}
```

**OAuth2 (Google)** with `AuthUIProviders.createGoogle` and `AuthBasicOAuth2Transformer`:

```java
public class GoogleLoginApp extends RouteApp {

    private static final SessionManager sessionManager = new SessionManager("google-login-app");
    private UserSession userSession;

    @Override
    public Route createRoute() {
        var session = WebAPI.isBrowser() ? sessionManager.getSession(getWebAPI())
                                         : sessionManager.getSession("user-session");
        userSession = new UserSession(session);

        var googleAuthProvider = AuthAPI.googleAuth()
                .clientId("your-client-id")
                .clientSecret("your-client-secret")
                .redirectUri("/auth/google")
                .create(getStage());

        // Renders a "Sign in with Google" button that starts the OAuth2 flow.
        var uiProvider = AuthUIProviders.createGoogle(googleAuthProvider, userSession);

        return Route.empty()
                .and(Route.get("/", request -> Response.node(uiProvider.createAuthenticationNode())))
                .when(request -> userSession.isLoggedIn(), Route.empty()
                        .and(Route.get("/user/signed-in", request -> Response.node(new SignedInPage(this)))))
                .transform(AuthBasicOAuth2Transformer.create(googleAuthProvider, userSession,
                        user -> Response.redirect("/user/signed-in"),
                        error -> Response.node(new ErrorPage(error))));
    }
}
```

The OAuth2 filter matches the provider's `redirectUri` (here `/auth/google`), exchanges the
authorization code for tokens, stores the resulting `User` in the `UserSession`, and then runs
your success/error callback.

### Login security (state, PKCE, nonce)

For the authorization code flow, `authorizeUrl(...)` generates a fresh `state`, a PKCE code verifier and,
with the `openid` scope, a `nonce` for every login attempt. The callback is accepted only if its `state`
belongs to such an attempt (each attempt can be used once, for 10 minutes); the code verifier is sent with
the token request and the ID token's `nonce` must match. Values you set on the `OAuth2Credentials`
yourself are used instead of generated ones; a `state` you set must be random for every login attempt,
since a constant one disables the protection against login CSRF.

On JPro, the redirect back from the identity provider can start a new session, so the attempt is also kept
in a short-lived, host-only cookie (`jpro_oauth_*`, `Max-Age=600`, `SameSite=Lax`; on https `Secure` with the
`__Host-` prefix), deleted once the callback
is handled. It holds only random values, is set only when the user starts a login and is strictly necessary
for it; mention it in your privacy policy like your session cookie.

### Sessions and threading

* **One provider per JPro session:** a provider is bound to the `Stage` it was created with and opens the login
  page, reads the redirect and sets the login cookie in that stage's session. Create it per session, e.g. in
  `createRoute()`, never as a shared static.
* **FX thread:** call a provider's methods on the JavaFX application thread. The returned futures usually complete
  on a background thread, so move UI updates back with `Platform.runLater(...)`.

`authenticate(...)` leaves the given credentials unchanged.

### Launch the examples

**Basic login sample**

* As desktop application
  ```shell
  ./gradlew jpro-auth:example:run -Psample=basic-login
  ```
* As JPro application
  ```shell
  ./gradlew jpro-auth:example:jproRun -Psample=basic-login
  ```

**Google login sample**

* As desktop application
  ```shell
  ./gradlew jpro-auth:example:run -Psample=google-login
  ```
* As JPro application
  ```shell
  ./gradlew jpro-auth:example:jproRun -Psample=google-login
  ```

**OAuth sample**

* As desktop application
  ```shell
  ./gradlew jpro-auth:example:run -Psample=oauth
  ```
* As JPro application
  ```shell
  ./gradlew jpro-auth:example:jproRun -Psample=oauth
  ```