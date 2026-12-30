package one.jpro.platform.routing.crawl

import javafx.application.Platform
import one.jpro.jmemorybuddy.JMemoryBuddy
import javafx.stage.Stage
import one.jpro.platform.routing.crawl.AppCrawler.{CrawlReportApp, routeToRouteNode}
import one.jpro.platform.routing.sessionmanager.SessionManagerDesktop
import one.jpro.platform.routing.{Request, Route, RouteApp, RouteNode, Page}
import org.slf4j.{Logger, LoggerFactory}
import simplefx.core._
import simplefx.all._

import java.util.function.Supplier

object MemoryTester {

  private lazy val logger: Logger = LoggerFactory.getLogger(getClass.getName)

  def testForLeaks(report: CrawlReportApp, appFactory: Supplier[Route]): Unit = {
    testForLeaks_newStage(report.pages, appFactory)
    testForLeaks2_keepStage(report.pages, appFactory)
  }

  def testForLeaks_newStage(pages: java.util.List[String], appFactory: Supplier[Route]): Unit = {
    pages.forEach { pageURL =>
      logger.debug(s"Checking for leak for the url: $pageURL")
      JMemoryBuddy.memoryTest(checker1 => {
        val routeNode: RouteNode = inFX(routeToRouteNode(appFactory.get()))
        JMemoryBuddy.memoryTest(checker2 => {
          assert(routeNode != null, "The routeNode must not return null ")
          val page = inFX(runScheduler(routeNode.getSessionManager().gotoURL(pageURL))).future.await
          inFX(routeNode.scene.root.applyCss())

          checker2.setAsReferenced(routeNode)
          checker2.assertCollectable(page) // Hm?
          if(page.isInstanceOf[Page]) {
            checker2.assertCollectable(inFX(page.asInstanceOf[Page].realContent))
          }
          inFX(routeNode.getSessionManager().gotoURL("/")).future.await
        })
        inFX(routeNode.scene.window.asInstanceOf[Stage].close())
        checker1.assertCollectable(routeNode)
      })
    }
  }

  def testForLeaks2_keepStage(pages: java.util.List[String], appFactory: Supplier[Route]): Unit = {
    pages.forEach { pageURL =>
      JMemoryBuddy.memoryTest(checker1 => {
        val routeNode: RouteNode = inFX(routeToRouteNode(appFactory.get()))
        assert(routeNode != null, "The routeNode must not return null ")
        JMemoryBuddy.memoryTest(checker2 => {
          logger.debug(s"Checking for leak for the url: $pageURL")
          val result = inFX(runScheduler(routeNode.getSessionManager().gotoURL(pageURL))).future.await

          println("Got result: " + result)
          if (result.isInstanceOf[Page]) {
            val page = result.asInstanceOf[Page]
            // Scene Graph:
            println("Got result: " + page.realContent)
            checker2.assertCollectable(inFX(page.realContent))
            assert(page == routeNode.getSessionManager().getPage(), "The page must be the same as in the session manager")
            inFX(routeNode.scene.root.applyCss())
          }
          inFX(routeNode.getSessionManager().gotoURL("/")).future.await
        })
        inFX(routeNode.scene.window.asInstanceOf[Stage].close())
        checker1.assertCollectable(routeNode)
      })
    }
  }

}
