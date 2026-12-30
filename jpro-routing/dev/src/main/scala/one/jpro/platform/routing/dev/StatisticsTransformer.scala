package one.jpro.platform.routing.dev

import com.jpro.webapi.WebAPI
import one.jpro.platform.routing.container.{ContainerTransformer, ReactiveContainer}
import one.jpro.platform.routing.Transformer
import org.slf4j.{Logger, LoggerFactory}
import scala.language.postfixOps
import simplefx.all._
import simplefx.core._
import simplefx.experimental._
import one.jpro.platform.routing.dev.NodesHelper._
import one.jpro.platform.utils.TreeShowing

object StatisticsTransformer {

  private lazy val logger: Logger = LoggerFactory.getLogger(getClass.getName)

  def create(): Transformer = ContainerTransformer.fromReactiveContainer(() => new StatisticsContainer)

  private class StatisticsContainer extends VBox with ReactiveContainer { CONTAINER =>
    this.stylesheets <++ DevTransformer.getClass.getResource("/one/jpro/platform/routing/dev/statisticsfilter.css").toExternalForm

    this.styleClass <++ "statisticsfilter-vbox"

    override def toString(): String = s"DevTransformer(content=$content)"

    this <++ new TextFlow { // Should use flexbox later

      this.styleClass <++ "statisticsfilter-hbox"

      var webAPIData: WebAPIData = null

      if (WebAPI.isBrowser) {
        WebAPI.getWebAPI(this, (webAPI: WebAPI) => {
          webAPIData = new WebAPIData(webAPI)
          setupContent()
        })
      } else {
        setupContent()
      }

      @Bind var loadTimeFX = (0 s)
      @Bind var loadTimeJS = (0 s)

      class WebAPIData(val webAPI: WebAPI) {
        val instanceInfo = webAPI.getInstanceInfo

        @Bind val afk = instanceInfo.afkProperty.toBindable.v
        @Bind val latency = instanceInfo.latencyProperty.toBindable.v
        @Bind val background = instanceInfo.backgroundProperty.toBindable.v
        @Bind val lastUserActionTime = instanceInfo.lastActionTimeProperty.toBindable.v
        @Bind val dataSent = instanceInfo.dataSentWSProperty.toBindable.v
        @Bind val dataReceived = instanceInfo.dataReceivedWSProperty.toBindable.v
        @Bind val nodesCreated = instanceInfo.nodesCreatedProperty.toBindable.v
        @Bind val nodesSynchronized = instanceInfo.nodesSynchronizedProperty.toBindable.v
        @Bind val nodesCollected = instanceInfo.nodesCollectedProperty.toBindable.v

        @Bind var createdBeforeRequest = 0
        @Bind val createdSinceRequest = <--(nodesCreated - createdBeforeRequest)
      }


      def setupContent(): Unit = {
        request --> {
          if (WebAPI.isBrowser) {
            webAPIData.createdBeforeRequest := webAPIData.nodesCreated
          }

          val t1 = systemTime
          nextFrame --> {
            val t2 = systemTime
            val t = t2 - t1
            loadTimeFX := t
            if (WebAPI.isBrowser) {
              webAPIData.webAPI.js().evalString("1").thenAccept(_ => {
                val t3 = systemTime
                val t = t3 - t2
                loadTimeJS := t
              })
            }
          }
        }

        def toFileSizeString(x: Int): (String, String) = {
          val kb = x / 1024
          val mb = kb / 1024
          if (mb > 5) (formatInt(mb), "MB")
          else if (kb > 50) (formatInt(kb), "KB")
          else (formatInt(x), "B")
        }

        def toTimeString(x: Time): (String, String) = {
          val ms = x div millisecond
          (ms.toString, "ms")
        }
        def formatInt(x: Int): String = {
          val s = x.toString
          val l = s.length
          if (l > 3) {
            s.substring(0, l - 3) + "." + s.substring(l - 3, l)
          } else {
            s
          }
        }

        if (WebAPI.isBrowser) {
          this <++ new StatBox(true) {
            labels <++ new Label("sent: ")
            values <++ new Label() {
              this.text <-- toFileSizeString(webAPIData.dataSent.toInt)._1
            }
            units <++ new Label() {
              this.text <-- toFileSizeString(webAPIData.dataSent.toInt)._2
            }

            labels <++ new Label("received: ")
            values <++ new Label() {
              this.text <-- toFileSizeString(webAPIData.dataReceived.toInt)._1
            }
            units <++ new Label() {
              this.text <-- toFileSizeString(webAPIData.dataReceived.toInt)._2
            }
          }

          this <++ new StatBox(true) {
            labels <++ new Label("Latency: ")
            values <++ new Label() {
              this.text <-- ("" + toTimeString(webAPIData.latency * (millisecond))._1)
            }
            units <++ new Label() {
              this.text <-- ("" + toTimeString(webAPIData.latency * (millisecond))._2)
            }
          }
        }

        this <++ new StatBox(true) {
          labels <++ new Label("loadTimeFX: ")
          values <++ new Label() {
            this.text <-- ("" + toTimeString(loadTimeFX)._1)
          }
          units <++ new Label() {
            this.text <-- ("" + toTimeString(loadTimeFX)._2)
          }
          if (WebAPI.isBrowser) {
            labels <++ new Label("loadTimeJS: ")
            values <++ new Label() {
              this.text <-- ("" + toTimeString(loadTimeJS)._1)
            }
            units <++ new Label() {
              this.text <-- ("" + toTimeString(loadTimeJS)._2)
            }
          }
        }

        if (WebAPI.isBrowser) {
          this <++ new StatBox {
            labels <++ new Label("nodesSynchronized: ")
            values <++ new Label() {
              this.text <-- ("" + webAPIData.nodesSynchronized)
            }
            labels <++ new Label("createdSinceRequest: ")
            values <++ new Label() {
              this.text <-- ("" + webAPIData.createdSinceRequest)
            }
          }
        }
        this <++ new StatBox() {
          labels <++ new Label("Nodes: ")
          values <++ new Label() {
            this.text <-- ("" + formatInt(CONTAINER.treeSize))
          }
          labels <++ new Label("visible Nodes: ")
          values <++ new Label() {
            this.text <-- ("" + formatInt(CONTAINER.visibleTreeSize))
          }
        }
        this <++ new StatBox() {
          @Bind var minWidthV = 0.0
          @Bind var treeVisisble = TreeShowing.treeShowing(this).toBindable.v
          when(treeVisisble) ==> {
            every(1 s) --> {
              minWidthV := this.scene.root.minWidth(-1)
            }
          }
          labels <++ new Label("minWidth: ")
          values <++ new Label() {
            this.text <-- ("" + minWidthV)
          }
        }
      }
    }
    class StatBox(addUnits: Boolean = false) extends HBox {
      this.styleClass <++ "statisticsfilter-statbox"

      val labels = new VBox {
        this.styleClass <++ "statisticsfilter-statbox-labels"
      }
      val values = new VBox {
        this.styleClass <++ "statisticsfilter-statbox-values"
      }
      val units = new VBox {
        this.styleClass <++ "statisticsfilter-statbox-units"
      }

      this <++ labels
      this <++ values
      if (addUnits) {
        this <++ units
      }
    }
    this <++ new StackPane {
      this.pickOnBounds = false
      javafx.scene.layout.VBox.setVgrow(this, Priority.ALWAYS)
      this.children <-- (if (content != null) List(content) else Nil)
    }
  }

}
