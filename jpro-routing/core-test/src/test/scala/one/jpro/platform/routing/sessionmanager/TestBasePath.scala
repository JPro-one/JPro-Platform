package one.jpro.platform.routing.sessionmanager

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TestBasePath {

  private val prefixed = BasePath.of("http://host:8080/myapp", "/myapp", "http://host:8080/myapp/green")

  @Test
  def browserURLLosesThePrefix(): Unit = {
    assertEquals("http://host:8080/green", prefixed.fromBrowser("http://host:8080/myapp/green"))
    assertEquals("http://host:8080/a/b?x=%26#f", prefixed.fromBrowser("http://host:8080/myapp/a/b?x=%26#f"))
    assertEquals("http://host:8080/", prefixed.fromBrowser("http://host:8080/myapp/"))
    assertEquals("http://host:8080/", prefixed.fromBrowser("http://host:8080/myapp"))
    assertEquals("http://host:8080/?x=1", prefixed.fromBrowser("http://host:8080/myapp?x=1"))
  }

  @Test
  def urlsOutsideThePrefixStayUnchanged(): Unit = {
    assertEquals("http://host:8080/myappX/a", prefixed.fromBrowser("http://host:8080/myappX/a"))
    assertEquals("http://other/myapp/a", prefixed.fromBrowser("http://other/myapp/a"))
  }

  @Test
  def routingURLGetsThePrefix(): Unit = {
    assertEquals("/myapp/green", prefixed.toBrowser("http://host:8080/green"))
    assertEquals("/myapp/", prefixed.toBrowser("http://host:8080/"))
    assertEquals("/myapp/red?q=a%26b#f", prefixed.toBrowser("/red?q=a%26b#f"))
    assertEquals("/myapp/", prefixed.toBrowser("/"))
  }

  @Test
  def linkHrefGetsThePrefixOnlyWhenRootAbsolute(): Unit = {
    assertEquals("/myapp/red?q=a%26b#f", prefixed.hrefToBrowser("/red?q=a%26b#f"))
    assertEquals("/myapp/", prefixed.hrefToBrowser("/"))
    // absolute links leave the app, also on the same origin
    assertEquals("http://host:8080/pricing", prefixed.hrefToBrowser("http://host:8080/pricing"))
    for (link <- List("./x", "../x", "x", "?q=1", "#top", "https://example.com/a", "mailto:a@b.c", "//cdn.example.com/a.js")) {
      assertEquals(link, prefixed.hrefToBrowser(link))
    }
    assertEquals("/green", BasePath.NoPrefix.hrefToBrowser("/green"))
  }

  @Test
  def otherLinksStayUnchanged(): Unit = {
    for (link <- List("./x", "../x", "x", "?q=1", "#top", "https://example.com/a", "mailto:a@b.c", "//cdn.example.com/a.js")) {
      assertEquals(link, prefixed.toBrowser(link))
    }
  }

  @Test
  def withoutPrefixEverythingStaysUnchanged(): Unit = {
    val root = BasePath.of("http://host:8080", "", "http://host:8080/green")
    assertEquals(BasePath.NoPrefix, root)
    assertEquals("http://host:8080/green", root.fromBrowser("http://host:8080/green"))
    assertEquals("/green", root.toBrowser("/green"))
  }

  @Test
  def embeddedOutsideTheServerRootHasNoPrefix(): Unit = {
    // jpro.js loaded from the JPro server under /myapp, but the page itself is elsewhere
    assertEquals(BasePath.NoPrefix, BasePath.of("http://host:8080/myapp", "/myapp", "https://www.example.com/page"))
    assertEquals(BasePath.NoPrefix, BasePath.of("http://host:8080/myapp", "/myapp", "http://host:8080/other/page"))
    assertEquals(BasePath.NoPrefix, BasePath.of(null, "/myapp", "http://host:8080/myapp/a"))
    assertEquals(BasePath.NoPrefix, BasePath.of(null))
  }
}
