package one.jpro.platform.routing.extensions.linkheader

import one.jpro.platform.routing.container.{ContainerTransformer, ReactiveContainer}
import one.jpro.platform.routing.{Transformer, LinkUtil}

import scala.jdk.CollectionConverters._
import simplefx.core._
import simplefx.all._
import simplefx.experimental._

object LinkHeaderTransformer {
  case class Link(name: String, prefix: String)

  def genLink(name: String, prefix: String) = new Link(name, prefix)

  def create(x: Link*): Transformer = create(x.toList)
  def create(x: java.util.List[Link]): Transformer = create(x.asScala.toList)
  def create(x: List[Link]): Transformer = ContainerTransformer.fromReactiveContainer(() => new LinkHeaderContainer(x))

  private class LinkHeaderContainer(links: List[Link]) extends VBox with ReactiveContainer {
    this <++ new HBox {
      this.styleClass ::= "linkheader-link-hbox"
      links.map { link =>
        this <++ new Label {
          this.styleClass ::= "linkheader-link"
          this.text <-- link.name
          when(request != null && request.getPath().startsWith(link.prefix)) ==> {
            this.styleClass <++ "selected"
          }
          LinkUtil.setLink(this, link.prefix, link.name)
        }
      }
    }
    this <++ new StackPane {
      javafx.scene.layout.VBox.setVgrow(this, Priority.ALWAYS)
      this.children <-- (if (content != null) List(content) else Nil)
    }
  }
}
