package one.jpro.platform.routing.sessionmanager

import com.jpro.webapi.WebAPI

/**
 * Translates between the URLs the browser shows and the URLs routing works with, when a reverse
 * proxy serves JPro under a path prefix (e.g. `https://host/myapp/`, proxied to the JPro root).
 *
 * Routing stays prefix-free: routes, `Request`s and `SessionManager.getURL` see `https://host/green`,
 * while the browser shows `https://host/myapp/green`. The prefix comes from
 * [[WebAPI.getBasePath]], which JPro derives from the URL jpro.js was loaded from.
 *
 * Without a prefix, or when the page is not under the JPro server root (e.g. the app is embedded
 * into another site), every URL is returned unchanged.
 */
private[routing] final class BasePath private(root: String, val prefix: String) {
  // root: "https://host/myapp", prefix: "/myapp", origin: "https://host"
  private val origin = root.dropRight(prefix.length)

  def isEmpty: Boolean = prefix.isEmpty

  /** A browser URL to the URL routing sees: `https://host/myapp/green?a=1` -> `https://host/green?a=1`. */
  def fromBrowser(url: String): String = {
    if (isEmpty || url == null || !url.startsWith(root)) url
    else url.substring(root.length) match {
      case "" => origin + "/"
      case rest if rest.head == '/' => origin + rest
      case rest if rest.head == '?' || rest.head == '#' => origin + "/" + rest
      case _ => url // e.g. "/myappX": not under the prefix
    }
  }

  /** A link to its href: `/green` -> `/myapp/green`. Absolute links leave the app and stay unchanged. */
  def hrefToBrowser(link: String): String = {
    if (isEmpty || link == null || !isRootAbsolute(link)) link else prefix + link
  }

  /** A routing URL to the URL the address bar should show: `https://host/green` -> `/myapp/green`. */
  def toBrowser(url: String): String = {
    if (isEmpty || url == null) url
    else if (isRootAbsolute(url)) prefix + url
    else if (url.startsWith(origin + "/")) prefix + url.substring(origin.length)
    else url // relative, external, mailto:, ...
  }

  private def isRootAbsolute(url: String) = url.startsWith("/") && !url.startsWith("//")
}

private[routing] object BasePath {
  val NoPrefix: BasePath = new BasePath("", "")

  /** The prefix of the page the given WebAPI belongs to; [[NoPrefix]] if there is none or it doesn't apply. */
  def of(webAPI: WebAPI): BasePath = {
    if (webAPI == null) NoPrefix
    else of(webAPI.getServerRootURL, webAPI.getBasePath, webAPI.getBrowserURL)
  }

  def of(serverRoot: String, basePath: String, browserURL: String): BasePath = {
    val underRoot = serverRoot != null && browserURL != null &&
      (browserURL == serverRoot || List("/", "?", "#").exists(c => browserURL.startsWith(serverRoot + c)))
    if (basePath == null || basePath.isEmpty || !underRoot || !serverRoot.endsWith(basePath)) NoPrefix
    else new BasePath(serverRoot, basePath)
  }
}
