package one.jpro.platform.routing.dev

import com.jpro.webapi.WebAPI
import one.jpro.jmemorybuddy.JMemoryBuddyLive
import fr.brouillard.oss.cssfx.CSSFX
import one.jpro.platform.routing.container.{ContainerTransformer, ReactiveContainer}
import one.jpro.platform.routing.{Transformer, LinkUtil}
import org.kordamp.ikonli.javafx.FontIcon
import org.scenicview.ScenicView
import org.slf4j.{Logger, LoggerFactory}
import scala.language.postfixOps
import simplefx.all._
import simplefx.core._
import simplefx.experimental._

object DevTransformer {

  private lazy val logger: Logger = LoggerFactory.getLogger(getClass.getName)

  def create(): Transformer = {
    CSSFX.start()
    ContainerTransformer.fromReactiveContainer(() => new DevContainer)
  }

  private class DevContainer extends VBox with ReactiveContainer { CONTAINER =>
    this.stylesheets <++ DevTransformer.getClass.getResource("/one/jpro/platform/routing/dev/devfilter.css").toExternalForm

    this.styleClass <++ "devfilter-vbox"
    override def toString(): String = s"DevTransformer(content=$content)"

    @Bind var report: JMemoryBuddyLive.Report = JMemoryBuddyLive.getReport
    request --> updateReport()
    def updateReport(): Unit = {
      logger.debug("Calling GC (DevTransformer)")
      System.gc()
      report = JMemoryBuddyLive.getReport
    }

    this <++ new TextFlow { // Should use flexbox later
      this.styleClass <++ "devfilter-hbox"
      this <++ new Button() {
        this.styleClass ::= "devfilter-icon-button"
        this.graphic = new FontIcon("eva-arrow-back")
        this.onAction --> {
          LinkUtil.goBack(this)
        }
      }
      this <++ new Button() {
        this.styleClass ::= "devfilter-icon-button"
        this.graphic = new FontIcon("eva-arrow-forward")
        this.onAction --> {
          LinkUtil.goForward(this)
        }
      }
      this <++ new Button() {
        this.styleClass ::= "devfilter-icon-button"
        this.graphic = new FontIcon("ion4-ios-refresh")
        this.onAction --> {
          LinkUtil.refresh(this)
        }
      }

      this <++ new TextField {
        request --> {
          if (request != null) {
            this.text = request.getPath()
          }
        }
        this.onAction --> {
          LinkUtil.gotoPage(this, getText())
        }
      }
      this <++ new Button("Scenic Page") {
        this.onAction --> {
          if (WebAPI.isBrowser) {
            val stage = new Stage()
            WebAPI.getWebAPI(CONTAINER.getScene).openStageAsPopup(stage)
            ScenicView.show(content.getScene.getRoot, stage)
          } else {
            ScenicView.show(this.scene)
          }
        }
      }
      this <++ new Label {
        this.text <-- ("Pages uncollected: " + report.uncollectedEntries.size())
        this.onClick --> { e => ??? }
      }
      this <++ new Button("Force GC") {
        this.onAction --> {
          updateReport()
          in(1 s) --> updateReport()
        }
      }
      this <++ new Label {
        def layouts: Option[Int] = if (this.scene != null) {
          Some(LinkUtil.getSessionManager(this).webApp.getLayoutCounter())
        } else None
        this.text <-- ("LayoutCounter: " + layouts.map(_.toString).getOrElse("-"))
      }
      this <++ new Label { LABEL =>
        getStyleClass.add("devfilter-focus-label")
        this.text <-- ("Focused: " + (if (this.scene == null) "" else this.scene.focusOwner))
        this.tooltip = new Tooltip() {
          this.text <-- ("Focused: " + (if (LABEL.scene == null) "" else LABEL.scene.focusOwner))
        }
      }
    }
    this <++ new StackPane {
      this.pickOnBounds = false
      javafx.scene.layout.VBox.setVgrow(this, Priority.ALWAYS)
      this.children <-- (if (content != null) List(content) else Nil)
    }
  }

}
