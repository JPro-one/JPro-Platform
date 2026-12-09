package one.jpro.platform.routing.sessionmanager

import javafx.scene.control.Label
import javafx.scene.layout.StackPane
import one.jpro.platform.routing.{Page, Response, ResponseResult, Route, RouteApp, Transformers}
import simplefx.experimental.FXFuture
import org.junit.jupiter.api.{BeforeAll, Test}
import simplefx.core._
import simplefx.util.Predef.intercept
import scala.concurrent.Await

object TestSessionManager {
  @BeforeAll
  def setup(): Unit = {
    Await.result(simplefx.cores.initializeCore(), (second))
  }
}
class TestSessionManager {
  @Test
  def someTests(): Unit = {
      assert(SessionManager.mergeURLs("http://a/b", "/c") == "http://a/c")
      assert(SessionManager.mergeURLs("http://a.com/b", "/") == "http://a.com/")
      assert(SessionManager.mergeURLs("http://a.com/b/c", "./d") == "http://a.com/b/d")
      assert(SessionManager.mergeURLs("http://a.com/b/c", "../d") == "http://a.com/d")
      assert(SessionManager.mergeURLs("http://a/b", "/") == "http://a/")
  }

  @Test
  def testRedirects(): Unit = {
    val route = Route.empty()
      .and(Route.get("/",r => Response.node(new Label("Empty"))))
      .path("/test", Route.empty()
        .and(Route.redirect("/","./test2"))
        .and(Route.get("/test2", r => Response.node(new Label("Yes"))))
      )

    val app = new RouteApp {
      override def createRoute(): Route = route
    }
    val stage = inFX(new javafx.stage.Stage())
    inFX(app.start(stage))

    val res = inFX(app.getSessionManager().gotoURL("/test/").future).await
    inFX {
      val url = app.getSessionManager().getURL()
      assert(url == "/test/test2")
    }
  }

  @Test
  def goingBackOntoARedirectKeepsTheForwardHistory(): Unit = {
    var locked = false
    val route = Route.empty()
      .and(Route.get("/", r => Response.node(new Label("Home"))))
      .and(Route.get("/login", r => Response.node(new Label("Login"))))
      .and(Route.get("/protected", r => if(locked) Response.redirect("/login") else Response.node(new Label("Protected"))))
      .and(Route.get("/next", r => Response.node(new Label("Next"))))

    val app = new RouteApp {
      override def createRoute(): Route = route
    }
    val stage = inFX(new javafx.stage.Stage())
    inFX(app.startFuture(stage)).future.await
    val sm = app.getSessionManager()
    inFX(sm.gotoURL("/protected").future).await
    inFX(sm.gotoURL("/next").future).await
    locked = true
    inFX(sm.goBack())
    val deadline = System.currentTimeMillis() + 5000
    while(inFX(sm.getURL()) != "/login" && System.currentTimeMillis() < deadline) Thread.sleep(20)
    inFX {
      assert(sm.getURL() == "/login", sm.getURL())
      assert(sm.historyCurrent.path == "/login", sm.historyCurrent)
      assert(sm.historyBackward.map(_.path) == List("/"), sm.historyBackward)
      assert(sm.historyForward.map(_.path) == List("/next"), sm.historyForward)
    }
  }

  @Test
  def aNavigationThatFinishesAfterANewerOneIsIgnored(): Unit = {
    val slow = new java.util.concurrent.CompletableFuture[ResponseResult]()
    val route = Route.empty()
      .and(Route.get("/", r => Response.node(new Label("Home"))))
      .and(Route.get("/slow", r => Response.fromFutureResult(FXFuture.fromJava(slow))))
      .and(Route.get("/fast", r => Response.node(new Label("Fast"))))

    val app = new RouteApp {
      override def createRoute(): Route = route
    }
    val stage = inFX(new javafx.stage.Stage())
    inFX(app.startFuture(stage)).future.await
    val sm = app.getSessionManager()
    val slowResponse = inFX(sm.gotoURL("/slow"))
    inFX(sm.gotoURL("/fast").future).await
    inFX(slow.complete(Page.fromNode(new Label("Slow"))))
    inFX(slowResponse.future).await
    inFX {
      assert(sm.getURL() == "/fast", sm.getURL())
      assert(sm.historyCurrent.path == "/fast", sm.historyCurrent)
      assert(sm.historyBackward.map(_.path) == List("/"), sm.historyBackward)
    }
  }

  @Test
  def navigationsStartedOneAfterTheOtherAreBothShown(): Unit = {
    val route = Route.empty()
      .and(Route.get("/", r => Response.node(new Label("Home"))))
      .and(Route.get("/list", r => Response.node(new Label("List"))))
      .and(Route.get("/list/1", r => Response.node(new Label("Entry"))))

    val app = new RouteApp {
      override def createRoute(): Route = route
    }
    val stage = inFX(new javafx.stage.Stage())
    inFX(app.startFuture(stage)).future.await
    val sm = app.getSessionManager()
    val last = inFX {
      sm.gotoURL("/list")
      sm.gotoURL("/list/1")
    }
    inFX(last.future).await
    inFX {
      assert(sm.getURL() == "/list/1", sm.getURL())
      assert(sm.historyBackward.map(_.path) == List("/list", "/"), sm.historyBackward)
    }
  }

  @Test
  def testPageCreatedOnce(): Unit = {
    var i = 0
    val route = Route.empty()
      .and(Route.get("/", r => Response.node(new StackPane {
        i += 1
      })))

    val app = new RouteApp {
      override def createRoute(): Route = route
    }
    val stage = inFX(new javafx.stage.Stage())
    inFX(app.startFuture(stage)).future.await
    assert(i == 1)
    inFX(app.getSessionManager().gotoURL("/").future).await
    assert(i == 2)
  }

  @Test
  def testErrorPage(): Unit = {
    val route = Route.empty()
      .and(Route.get("/",r => Response.node(new Label("Empty"))))
      .and(Route.get("/error", r => throw new Exception("Error")))
      .and(Route.get("/error2", r => Response.error(new Exception("Error2"))))
      .transform(Transformers.errorPage())

    val app = new RouteApp {
      override def createRoute(): Route = route
    }
    val stage = inFX(new javafx.stage.Stage())
    inFX(app.startFuture(stage)).future.await

    val res1 = inFX(app.getSessionManager().gotoURL("/error").future).await
    inFX {
      val page = app.getSessionManager().page
      assert(page.realContent.asInstanceOf[Label].getText.contains("Error"), page.realContent.asInstanceOf[Label].getText)
    }

    val res2 = inFX(app.getSessionManager().gotoURL("/error2").future).await
    inFX {
      val page = app.getSessionManager().page
      assert(page.realContent.asInstanceOf[Label].getText.contains("Error2"), page.realContent.asInstanceOf[Label].getText)
    }
  }

  /* content has changed, so test is now invalid.
  @Test
  def testNotFoundPage(): Unit = {
    val route = Route.empty()
      .and(Route.get("/",r => Response.node(new Label("Empty"))))
      .transform(Transformers.notFoundPage())
      .transform(Transformers.notFoundPage(r => Response.node(new Label("Not Found: " + r.getPath()))))


    val app = new RouteApp {
      override def createRoute(): Route = route
    }
    val stage = inFX(new javafx.stage.Stage())
    inFX(app.startFuture(stage)).future.await

    val res = inFX(app.getSessionManager().gotoURL("/notfound").future).await
    inFX {
      val page = app.getSessionManager().page
      assert(page.realContent.asInstanceOf[Label].getText.contains("Not Found"), page.realContent.asInstanceOf[Label].getText)
      println("Label Text: " + page.realContent.asInstanceOf[Label].getText)
    }
  }*/

  @Test
  def testLoop(): Unit = {
    val route = Route.empty()
      .and(Route.get("/", r => Response.redirect("/")))

    val app = new RouteApp {
      override def createRoute(): Route = route
    }

    val stage = inFX(new javafx.stage.Stage())
    val error: Exception = intercept[Exception](inFX(app.startFuture(stage)).future.await)
    assert(error.getMessage.contains("Too many redirects"))
  }
}
