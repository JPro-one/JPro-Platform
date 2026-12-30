package example.scala

import com.jpro.webapi.{HTMLView, WebAPI}
import one.jpro.jmemorybuddy.JMemoryBuddyLive
import one.jpro.platform.routing.LinkUtil._
import one.jpro.platform.routing.Route._
import one.jpro.platform.routing.sessionmanager.SessionManager
import one.jpro.platform.routing._
import one.jpro.platform.routing.dev.{DevTransformer, StatisticsTransformer}
import one.jpro.platform.routing.performance.IncrementalLoading
import org.controlsfx.control.PopOver
import simplefx.all._
import simplefx.core._

import scala.jdk.CollectionConverters._

class TestWebApplication extends RouteApp {

  override def createRoute(): Route = {
    if(getRouteNode() != null) {
      getRouteNode().stylesheets ::= "test.css"
    }

    Route.empty()
      .and(get("", (r) => Response.page(new MainView)))
      .and(get("/", (r) => Response.page(new MainView)))
      .and(get("/redirect2", r => Response.redirect("https://google.com")))
      .and(get("/main", (r) => Response.page(new MainView)))
      .and(get("/green", (r) => Response.page(new GreenView)))
      .and(get("/sub", (r) => Response.page(new SubView)))
      .and(get("/redirect", r => Response.redirect( "/sub")))
      .and(get("/paralax", (r) => Response.page(new ParalaxPage)))
      .and(get("/pdf", (r) => Response.page(new PDFTest)))
      .and(get("/leak", (r) => Response.page(new LeakingPage)))
      .and(get("/collect", (r) => Response.page(new CollectingPage)))
      .and(get("/incremental", (r) => Response.page(new IncrementalPage)))
      .and(get("/jmemorybuddy", (r) => Response.page(new JMemoryBuddyPage)))
      .and(get("/100", (r) => Response.page(new ManyNodes(100))))
      .and(get("/200", (r) => Response.page(new ManyNodes(200))))
      .and(get("/400", (r) => Response.page(new ManyNodes(400))))
      .and(get("/800", (r) => Response.page(new ManyNodes(800))))
      .and(get("/1600", (r) => Response.page(new ManyNodes(1600))))
      .and(get("/3200", (r) => Response.page(new ManyNodes(3200))))
      .and(get("/6400", (r) => Response.page(new ManyNodes(6400))))
      .and(get("/it's\" tricky", (r) => Response.page(new MainView)))
      .and(get("/it's\" tricky", (r) => Response.page(new MainView)))
      .transform(DevTransformer.create())
      .transform(StatisticsTransformer.create())
  }


}

class Header(page: Page, sessionManager: SessionManager) extends HBox {
  this.padding = Insets(10)
  this.spacing = 10
  class HeaderLink(str: String, url: String) extends Label (str) {
    this.styleClass ::= "header-link"
    if(url.nonEmpty) {
      setLink(this, url, Some(str))
    }
  }
  this <++ new HeaderLink("main"    , "/main")
  this <++ new HeaderLink("subpage" , "/sub" )
  this <++ new HeaderLink("redirect", "/redirect" )
  //this <++ new HeaderLink("tricky!" , "/it's\" tricky" )
  this <++ new HeaderLink("google"  , "http://google.com" )
  this <++ new HeaderLink("paralax" , "/paralax" )
  //this <++ new HeaderLink("dead"    , "/as df" )
  this <++ new HeaderLink("green"   , "/green" )
  this <++ new HeaderLink("pdf"     , "/pdf" )
  this <++ new HeaderLink("100"     , "/100" )
  this <++ new HeaderLink("200"     , "/200" )
  this <++ new HeaderLink("400"     , "/400" )
  this <++ new HeaderLink("800"     , "/800" )
  this <++ new HeaderLink("1600"    , "/1600" )
  this <++ new HeaderLink("3200"    , "/3200" )
  this <++ new HeaderLink("6400"    , "/6400" )
  this <++ new HeaderLink("leak"    , "/leak" )
  this <++ new HeaderLink("incremental"    , "/incremental" )
  this <++ new HeaderLink("collect"    , "/collect" )
  this <++ new HeaderLink("jmemorybuddy"    , "/jmemorybuddy" )
  this <++ new HeaderLink("No Link" , "" ) {
    setLink(this, "/?1", Some("/?1"))
  }
  this <++ new HeaderLink("ManyLinks" , "" ) {
    setLink(this, "/?1", Some("/?1"))
    setLink(this, "/?2", Some("/?2"))
    setLink(this, "/?3", Some("/?3"))
    setLink(this, "/?4", Some("/?4"))
    setLink(this, "/?5", Some("/?5"))
    setLink(this, "/?6", Some("/?6"))
    setLink(this, "/?7", Some("/?7"))
  }
}
class Header2(page: Page, sessionManager: SessionManager) extends HBox {
  this <++ new Label(page.url)

  this <++ new Button("Backward") {
    this.disable <-- (!WebAPI.isBrowser && sessionManager.historyBackward.isEmpty)
    this.onAction --> {
      goBack(this)
    }
  }
  this <++ new Button("Forward") {
    this.disable <-- (!WebAPI.isBrowser && sessionManager.historyForward.isEmpty)
    this.onAction --> {
      goForward(this)
    }
  }
  this <++ new Button("Backward2") {
    this.onAction --> { e =>
      println("page.getSessionManager(): " + page.getSessionManager())
      page.getSessionManager().goBack()
    }
  }
}

class Footer(sessionManager: SessionManager) extends HBox {
  this.spacing = 10
  this <++ new Label("asd")
  this <++ new Label("url: " + sessionManager.url)
  this <++ new Button("refresh") {
    this.onAction --> {
      LinkUtil.refresh(this)
    }
  }
}

trait SitePage extends Page { page =>
  override lazy val realContent: VBox = {
    val theContent = content
    new VBox {
  // Cousing leak? style = "-fx-background-color: white;"
    //  transform = Scale(1.3,1.3)
      this.spacing = 10
      this <++ new Header(page, getSessionManager())
      this <++ new Header2(page, getSessionManager())
      javafx.scene.layout.VBox.setVgrow(theContent,Priority.ALWAYS)
      this <++ theContent
      this <++ new Footer(getSessionManager())
    }
  }

  override def handleRequest(x: Request): Boolean = {
    println("handleRequest called: " + x)
    return false;
  }
}

class UnknownPage(x: String) extends SitePage {
  def title = "Unknown page: " + x
  def description = "Unknown page: " + x

  override def fullscreen = false

  def content = new Label("UNKNOWN PAGE: " + x) { this.font = new Font(60)}
}

class GreenView() extends SitePage {
  def title = "Green Page"
  def description = "desc Main"

  override def fullscreen = false

  def content = new StackPane { this.style = "-fx-background-color: green;"}
}

class MainView extends SitePage {
  def title = "Main"
  def description = "desc Main"

  lazy val content = new VBox {
    this.spacing = 100
    def addGoogle: Node = {
      new StackPane(new Label("GOOGLE EXTERNAL") {
        this.font = new Font(60);
      }) {
        LinkUtil.setExternalLink(this, "http://google.com")
        /*this <++ new HTMLView {
          setContent(
            """
              |<a style="display: block; width: 100%; height: 100%; background-color: #66666666;" href="http://google.com"></a>
            """.stripMargin
          )
        }*/
      }
    }
    this <++ addGoogle
    this <++ new Label(" label 123") { this.font = new Font(60)}
    this <++ new Button("Open Popup") { button =>
      this.onAction --> {
        val content = new VBox { box =>
          this <++ new Label("Im A Link to Google!") {
            setLink(this,"http://google.com")
          }
          this <++ addGoogle
        }
        new PopOver(content) {
        }.show(button)
      }
    }
    this <++ new VBox {
      this.style = "-fx-background-color: yellow; -fx-padding: 50px;"
      this <++ new Label("Nested Links")
      this <++ new Label("Yellow")
      LinkUtil.setLink(this, "/yellow")
      this <++ new Label("RED") {
        this.style = "-fx-background-color: red;"
        this.font = new Font(60)
        LinkUtil.setLink(this, "/red")
      }
    }
    /*
    this <++ new Button("Copy Text") {
      CopyUtil.setCopyOnClick(this, "Hello \"World\"!")
    }
    this <++ new Button("Copy Text2") {
      CopyUtil.setCopyOnClick(this, "Hello \n\n'`\"World\"!")
    }*/
    this <++ new Label(" label 123") { this.font = new Font(60)}
    this <++ new Label(" label 123") { this.font = new Font(60)}
    this <++ addGoogle
    this <++ new Label("paralax" ) { this.font = new Font(60); setLink(this, "/paralax" ) }

  }
}

class ManyNodes(size: Int) extends SitePage {
  def title = "ManyNodes " + size

  def description = "desc ManyNodes"

  lazy val content = new VBox {

    this <++ new Label("ManyNodes " + size) { this.font = new Font(60)}

    this <++ new VBox {
      this.spacing = 10
      this.children = (1 to size).map { i =>
        new Label("Node " + i) { this.font = new Font(15)}
      }.toList
    }
  }
}

class SubView extends SitePage {
  def title = "SubView"
  def description = "desc Sub"
  override def fullscreen=false

  lazy val content = new VBox {
    this <++ new Label("SUBVIEW") { this.font = new Font(60); this.padding = Insets(100)}
    this <++ new Label("SUBVIEW") { this.font = new Font(60); this.padding = Insets(100)}
    this <++ new Label("SUBVIEW") { this.font = new Font(60); this.padding = Insets(100)}
    this <++ new Label("SUBVIEW") { this.font = new Font(60); this.padding = Insets(100)}
    this <++ new Label("I'm fullscreen!") { this.font = new Font(60)}
  }
}

class IncrementalPage extends SitePage {
  def title = "Incremental"
  def description = "desc Incremental"

  val content = new VBox {
    (1 to 100).map { i =>
      val n = new Label("Node " + i)
      IncrementalLoading.loadNode(n)
      this <++ n
    }
  }
}

class PDFTest extends SitePage {
  def title = "pdf"
  def description = "pdf desc"

  lazy val content = new VBox {
    this <++ new Label("PAGE 1") { this.font = new Font(60)}
    this <++ new HTMLView("<div style=\"break-after:page\"></div>")
    this <++ new Label("PAGE 2") { this.font = new Font(60)}
    this <++ new HTMLView("<div style=\"break-after:page\"></div>")
    this <++ new Label("PAGE 3") { this.font = new Font(60)}
  }
}
object LeakingPage {
  var instances: List[Page] = Nil
}
class LeakingPage extends SitePage {
  def title = "leak"
  def description = "leaks"

  LeakingPage.instances ::= this

  val content = new VBox {
    this <++ new Label("Leaks") { this.font = new Font(60)}
  }
}
class CollectingPage extends SitePage {
  def title = "collect"
  def description = "collect"

  LeakingPage.instances ::= this

  override def onClose(): Unit = {
    println("onClose called!")
    LeakingPage.instances = LeakingPage.instances.filter(_ != this)
  }

  val content = new VBox {
    this <++ new Label("Leaks") { this.font = new Font(60)}
  }
}
class JMemoryBuddyPage extends SitePage {
  def title = "buddy"
  def description = "buddy"

  System.gc()

  val content = new VBox {
    this <++ new Label() {
      this.text = JMemoryBuddyLive.getReport.toString
      this.wrapText = true
    }
    this <++ new Label() {
      this.text = JMemoryBuddyLive.getReport.uncollectedEntries.asScala.map(_.name).mkString("\n")
      this.wrapText = true
    }
  }
}

class ParalaxPage extends SitePage {
  def title = "Paralax"
  def description = "desc Para"

  //override def saveScrollPosition: Boolean = false

  val img1 = getClass().getResource("/images/img1.jpg")

  val content = new StackPane {
    this <++ new Region {
      this.maxWidthProp = 5
      this.style = "-fx-background-color: green;"
    }
    this <++ new VBox {
      this.spacing = 200

      this <++ new ParallaxView(img1) {
        this.minWH = (250,300)
        this.style = "-fx-border-width:1; -fx-border-color:black;"
      }
      this <++ new ParallaxView(img1) {
        this.minWH = (250,400)
        this.style = "-fx-border-width:1; -fx-border-color:black;"
      }
      this <++ new ParallaxView(img1) {
        this.minWH = (250,400)
        this.style = "-fx-border-width:1; -fx-border-color:black;"
      }
      this <++ new Label("asdf")
      this <++ new Label("asdf")
      this <++ new Label("asdf")
    }
    this <++ new Region {
      this.maxWidthProp = 5
      this.style = "-fx-background-color: green;"
    }
  }

}

