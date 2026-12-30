package one.jpro.platform.routing.crawl

import javafx.application.Platform
import javafx.scene.control.Label
import javafx.scene.layout.StackPane
import one.jpro.platform.routing.crawl.TestUtils.{LeakStage, Page1, Page2}
import one.jpro.platform.routing.{Request, Response, Route, RouteNode}
import org.junit.jupiter.api.{BeforeAll, Test}
import simplefx.core.inFX
import simplefx.util.Predef.intercept


object TestSizeTester {
  @BeforeAll
  def init(): Unit = inFX {
    Platform.setImplicitExit(false)
  }
}

class TestSizeTester {

  @Test
  def positiveTest1(): Unit = {
    def route = Route.empty()
      .and(Route.get("/", r => Response.node(new StackPane {{
        new Exception().printStackTrace()
      }})))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    SizeTester.testSize(10,2000,result, () => route)
  }

  @Test
  def positiveTest2(): Unit = {
    def route = Route.empty()
      .and(Route.get("/", r => Response.node(new StackPane {{
        setMinWidth(10)
        setMaxWidth(2000)
      }})))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    SizeTester.testSize(10,2000,result, () => route)
  }

  @Test
  def handlersRunOnFXThread(): Unit = {
    def route = Route.get("/", r => {
      val label = new Label()
      one.jpro.platform.routing.LinkUtil.setLink(label, "/", "desc")
      Response.node(new StackPane(label))
    })
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    SizeTester.testSize(10,2000,result, () => route)
  }

  @Test
  def negative1(): Unit = {
    def route = Route.empty()
      .and(Route.get("/", r => Response.node(new StackPane {{
        setMinWidth(11)
      }})))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    intercept[Throwable](SizeTester.testSize(10,2000,result, () => route))
  }

  @Test
  def negative2(): Unit = {
    def route = Route.empty()
      .and(Route.get("/", r => Response.node(new StackPane {{
        setMaxWidth(1999)
      }})))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    intercept[Throwable](SizeTester.testSize(10,2000,result, () => route))
  }

  @Test
  def negativeCSS(): Unit = {
    def route = Route.empty()
      .and(Route.get("/", r => Response.node(new StackPane {{
        getStylesheets.add("testfiles/size-tester-test-css.css")
        getChildren().add(new StackPane() {{
          getStyleClass.add("min-100")
        }})
      }})))
    val result = AppCrawler.crawlRoute("http://localhost", () => route)
    intercept[Throwable](SizeTester.testSize(10,2000,result, () => route))
  }


}
