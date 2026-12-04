package one.jpro.platform.routing.crawl

import one.jpro.platform.routing.crawl.AppCrawler.{CrawlReportApp, CrawlReportPage}
import one.jpro.platform.routing.sessionmanager.{SessionManager, SessionManagerDesktop, SessionManagerDummy}
import one.jpro.platform.routing.{LinkUtil, Redirect, Request, Response, Route, RouteApp, RouteNode, SessionManagerContext, Page}
import org.slf4j.{Logger, LoggerFactory}
import simplefx.all._
import simplefx.core._
import simplefx.experimental._

import java.io.File
import java.util.function.Supplier
import scala.collection.JavaConverters._

object AppCrawler {

  private lazy val logger: Logger = LoggerFactory.getLogger(getClass.getName)

  case class LinkInfo(url: String, description: String)

  case class ImageInfo(url: String, description: String)

  case class CrawlReportPage(path: String, links: java.util.List[LinkInfo], pictures: java.util.List[ImageInfo], title: String, description: String)

  case class CrawlReportApp(pages: java.util.List[String], reports: java.util.List[CrawlReportPage], deadLinks: java.util.List[String])


  def crawlPage(page: Page): CrawlReportPage = {
    var foundLinks: List[LinkInfo] = Nil
    var images: List[ImageInfo] = Nil

    var visitedNodes: Set[Node] = Set()

    def crawlNode(x: Node): Unit = {
      if (x == null) return
      if (visitedNodes.contains(x)) return
      visitedNodes += x
      if (x.getProperties.containsKey("link")) {
        val link = x.getProperties.get("link").asInstanceOf[String]
        if (link != null) {
          var desc = x.getProperties.get("description").asInstanceOf[String]
          if (desc == null) desc = ""
          foundLinks ::= LinkInfo(link, desc)
        }
      }

      if (x.isInstanceOf[Parent]) {
        x.asInstanceOf[Parent].childrenUnmodifiable.map(x => crawlNode(x))
      }
      if (x.isInstanceOf[Labeled]) {
        crawlNode(x.asInstanceOf[Labeled].graphic)
      }
      if (x.isInstanceOf[ScrollPane]) {
        crawlNode(x.asInstanceOf[ScrollPane].content)
      }
      if (x.isInstanceOf[ListView[_]]) {
        val lview = x.asInstanceOf[ListView[Any]]
        if (lview.getItems != null) {
          lview.getItems.asScala.zipWithIndex.foreach { case (item, index) =>
            val factory = lview.cellFactoryProperty().get()
            if (factory != null) {
              val cell: ListCell[Any] = factory.call(lview)
              cell.setItem(item)
              cell.updateIndex(index)
              cell.updateListView(lview)
              cell.layout()
              crawlNode(cell)
            }
          }
        }
      }
      if (x.isInstanceOf[Region]) {
        val region = x.asInstanceOf[Region]
        var rimages = List.empty[Image]
        if (region.border != null && region.border.getImages != null) rimages :::= region.border.getImages.asScala.map(_.getImage).toList
        if (region.background != null && region.background.getImages != null) rimages :::= region.background.getImages.asScala.map(_.getImage).toList
        rimages.foreach { image =>
          val imgURL = getImageURL(image)
          if (imgURL != null) {
            images ::= ImageInfo(imgURL, region.accessibleRoleDescription)
          }
        }
      }
      if (x.isInstanceOf[ImageView]) {
        val page = x.asInstanceOf[ImageView]
        if (page.image != null) {
          val url = getImageURL(page.image)
          val description = page.accessibleRoleDescription
          if (url != null) {
            images ::= ImageInfo(url, description)
          }
        }
      }
    }

    val node = page.realContent
    crawlNode(page.realContent)

    CrawlReportPage(page.url, foundLinks.reverse.asJava, images.reverse.asJava, page.title, page.description)
  }

  def crawlRoute(prefix: String, createRoute: Supplier[Route]): CrawlReportApp = {
    // SimpleFX must be first touched on the FX thread; bootstrap it here so callers don't have to
    // (otherwise the first off-FX-thread touch fails with "Core was first triggered from thread ...").
    scala.concurrent.Await.result(simplefx.cores.initializeCore(),
      scala.concurrent.duration.Duration(30, java.util.concurrent.TimeUnit.SECONDS))
    val crawler = new AppCrawler(prefix, () => {
      routeToRouteNode(createRoute.get())
    })
    crawler.crawlAll()
  }

  def routeToRouteNode(route: Route): RouteNode = {
    val stage = new Stage
    val routeNode = new RouteNode(stage)
    stage.setScene(new Scene(routeNode))
    val sm = new SessionManagerDesktop(routeNode)
    routeNode.setRoute(route)
    routeNode.start(sm)
    stage.show()
    routeNode
  }

  def getImageURL(x: Image): String = {
    if(x.getUrl == null) return null;
    val url = simplifyAndEncode(x.getUrl)
    if(url.startsWith("http")) {
      url
    } else {
      "/jpro/app/default/resourcesencoded/" + url
    }
  }

  def simplifyAndEncode(x: String) = encodeSlashes(simplifyURL(x))
  def encodeSlashes(x: String): String = {
    x.replaceAllLiterally("/1", "/11")
      .replaceRepeatedly("//", "/1/")
  }

  private val cpTriggers = List[String]("jar!","classes", "main")
  private val local = new File("").getAbsoluteFile.toURI.toURL.toString
  private val home = new File(System.getProperty("user.home")).getAbsoluteFile.toURI.toURL.toString
  def fixFile(x: String) = "file://" + x.drop("file:".length)
  private val shortcuts = List[(String,String)](
    local -> "local://",
    "jar:" + fixFile(local) -> "jar:local://",
    home -> "home://",
    "jar:" + fixFile(home) -> "jar:home://",
  )
  implicit class ExtStr(val x: String) extends AnyVal {
    def replaceRepeatedly(oldString: String, newString: String): String = {
      val r = x.replaceAllLiterally(oldString,newString)
      if(r != x) r.replaceRepeatedly(oldString,newString) else r
    }
  }
  private def simplifyURL(x: String): String = {
    cpTriggers.collectFirst{
      Function.unlift{ (cpTrigger: String) =>
        val split = x.split(cpTrigger)
        if(split.length > 1) {
          val cp = split.last
          val idea = "cp://" + cp
          val url = classOf[javafx.scene.Node].getResource(cp)
          if (url != null && x == url.toString) {
            Some(s"cp://$cp")
          } else None
        } else None
      }}.getOrElse {
      shortcuts.collectFirst{ Function.unlift{ case (long,short) =>
        if(x.startsWith(long)) { Some(short + x.drop(long.length))}
        else None
      }}.getOrElse(x)
    }
  }
}

class AppCrawler(prefix: String, createApp: Supplier[RouteNode]) {
  import AppCrawler.logger

  assert(!isApplicationThread, "This method must not be called on the application thread")

  var toIndex = Set[String]("/")
  var indexed = Set[String]()
  var redirects = Set[String]()
  var deadLinks = Set[String]()
  var reports: List[CrawlReportPage] = List()

  private val linkSources =
    scala.collection.mutable.HashMap.empty[String, scala.collection.mutable.LinkedHashSet[String]]

  def isOwnLink(x: String): Boolean =
    x.startsWith(prefix) || x.startsWith("/")

  private def enqueue(url: String, from: String): Unit = {
    val sources =
      linkSources.getOrElseUpdate(url, scala.collection.mutable.LinkedHashSet.empty[String])
    sources += from
    if (!indexed.contains(url) && !toIndex.contains(url) && isOwnLink(url)) {
      toIndex += url
    }
  }

  private def sourcesOf(url: String): String =
    linkSources.get(url).map(_.mkString(", ")).getOrElse("<unknown>")

  def doStep(): Unit = {
    val crawlNext = toIndex.head
    toIndex -= crawlNext
    indexed += crawlNext

    logger.info(s"Crawling: $crawlNext (found from: ${sourcesOf(crawlNext)})")

    val app: RouteNode = inFX(createApp.get())
    val result = inFX {
      LinkUtil.getSessionManager(app)
      val request = Request.fromString(crawlNext)
      app.getRoute()(request)
    }.future.await

    result match {
      case Redirect(url) =>
        redirects += crawlNext
        logger.info(s"Redirect: $crawlNext -> $url (found from: ${sourcesOf(crawlNext)})")

        val fromSources = linkSources.get(crawlNext).map(_.toList).getOrElse(Nil)
        enqueue(url, crawlNext)
        fromSources.foreach(src => enqueue(url, src))

      case page: Page =>
        println(s"Page: ${page.url} crawlNext: $crawlNext")
        try {
          val newReport = inFX {
            runScheduler {
              LinkUtil.getSessionManager(app).gotoURL(crawlNext, page, pushState = false)
              page.url = crawlNext
              assert(app.scene != null, s"Scene is null for $crawlNext")
              assert(app.scene.root != null, s"Root is null for $crawlNext")
            }
            app.scene.root.applyCss()
            assert(page.realContent.parent != null, s"Parent is null for $crawlNext")
            assert(page.realContent.scene != null, s"Scene is null for $crawlNext")
            println(
              "SCENE WH: " +
                page.realContent.scene.getWidth + " " +
                page.realContent.scene.getHeight
            )
            AppCrawler.crawlPage(page)
          }

          reports = newReport :: reports

          def simplifyLink(x: String): String =
            if (x.startsWith(prefix)) x.drop(prefix.length) else x

          newReport.links.asScala
            .filter(li => isOwnLink(li.url))
            .foreach { link =>
              val url = simplifyLink(link.url)
              enqueue(url, crawlNext)
            }

        } catch {
          case ex: Throwable =>
            logger.error(
              s"Error crawling page: $crawlNext (found from: ${sourcesOf(crawlNext)})",
              ex
            )
            deadLinks += crawlNext
        }
      case null =>
        logger.warn(s"Dead link: $crawlNext (found from: ${sourcesOf(crawlNext)})")
        deadLinks += crawlNext
    }
    runLater(app.scene.window.asInstanceOf[Stage].close())
  }
  def crawlAll(): CrawlReportApp = {
    enqueue("/", "<seed>")

    while (toIndex.nonEmpty) {
      try {
        doStep()
      } catch {
        case ex: Throwable =>
          logger.error("Error in crawlAll", ex)
      }
    }

    CrawlReportApp(
      (indexed -- redirects -- deadLinks).toList.asJava,
      reports.reverse.asJava,
      deadLinks.toList.asJava
    )
  }
}
