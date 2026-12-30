package one.jpro.platform.routing.crawl

import javafx.application.Platform
import javafx.scene.control.Label
import one.jpro.platform.routing.crawl.TestUtils.{LeakStage, Page1, Page2}
import one.jpro.platform.routing.{Request, Response, Route, RouteNode}
import org.junit.jupiter.api.{BeforeAll, Test}
import simplefx.core.inFX
import simplefx.util.Predef.intercept

object TestMemoryTester {
  @BeforeAll
  def init(): Unit = inFX {
    Platform.setImplicitExit(false)
  }
}
class TestMemoryTester {

  @Test
  def simpleTest(): Unit = {
    def route = Route.empty()
        .and(Route.get("/", r => Response.page(new Page1)))
        .and(Route.get("/page2", r => Response.page(new Page2)))
        .and(Route.get("/page4", r => Response.page(new Page2)))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    MemoryTester.testForLeaks(result, () => route)
  }

  @Test
  def simpleFailingTest(): Unit = {
    val page2 = new Page2
    def route = Route.empty()
        .and(Route.get("/", r => Response.page(new Page1)))
        .and(Route.get("/page2", r => Response.page(page2)))
        .and(Route.get("/page4", r => Response.page(new Page2)))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    intercept[Throwable](MemoryTester.testForLeaks(result, () => route))
  }

  @Test
  def simpleFailingTest2(): Unit = {
    var node2 = new Label()

    def route = Route.empty()
        .and(Route.get("/", r => Response.page(new Page1)))
        .and(Route.get("/page2", r => Response.node(node2)))
        .and(Route.get("/page4", r => Response.page(new Page2)))

    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    intercept[Throwable](MemoryTester.testForLeaks(result, () => route))
  }


  // Mirrors jpro-website CheckForLeaks.routeWithLeaf: same shape, only the "/x" leaf differs.
  private def routeWithLeaf(leaf: () => javafx.scene.Node): () => Route = () =>
    Route.empty()
      .and(Route.get("/", r => {
        val link = new javafx.scene.control.Label("to x")
        one.jpro.platform.routing.LinkUtil.setLink(link, "/x", "desc")
        Response.node(new javafx.scene.layout.VBox(link))
      }))
      .and(Route.get("/x", r => Response.node(leaf())))

  private def crawlAndCheck(route: () => Route): Unit = {
    val result = AppCrawler.crawlRoute("http://localhost", () => route())
    MemoryTester.testForLeaks(result, () => route())
  }

  @Test
  def textFlowLeakTest(): Unit =
    crawlAndCheck(routeWithLeaf(() => new javafx.scene.text.TextFlow(new javafx.scene.text.Text("hello world"))))

  @Test
  def handlersRunOnFXThread(): Unit = {
    def route = Route.get("/", r => {
      val label = new Label()
      one.jpro.platform.routing.LinkUtil.setLink(label, "/", "desc")
      Response.node(new javafx.scene.layout.StackPane(label))
    })
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    MemoryTester.testForLeaks(result, () => route)
  }

  @Test
  def simpleFailingTest3(): Unit = {

    val route: Route = Route.empty()
      .and(Route.get("/", r => Response.page(new Page1)))
      .and(Route.get("/page2", r => Response.node(new LeakStage)))
      .and(Route.get("/page4", r => Response.page(new Page2)))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    intercept[Throwable](MemoryTester.testForLeaks(result, () => route)) // fails because the webapp is not collectable
  }

}
