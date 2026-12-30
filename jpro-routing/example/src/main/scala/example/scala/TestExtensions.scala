package example.scala


import one.jpro.platform.routing.Route.{get, redirect}
import com.jpro.webapi.WebAPI
import simplefx.all._
import simplefx.core._
import simplefx.experimental._

import java.util.function.Supplier
import one.jpro.platform.routing.extensions.linkheader.LinkHeaderTransformer.Link
import fr.brouillard.oss.cssfx.CSSFX
import one.jpro.platform.routing.{Transformers, LinkUtil, Redirect, Request, Response, Route, RouteNode, RouteUtils}
import one.jpro.platform.routing.extensions.linkheader.LinkHeaderTransformer
import one.jpro.platform.routing.sessionmanager.SessionManager

class TestExtensionsApp(stage: Stage) extends RouteNode(stage) {
  this.stylesheets <++ "/one/jpro/platform/routing/extensions/linkheader/css/linkheader.css"
  
  setRoute(
    Route.empty() /* StartRoute? */
      .and(redirect("/", "/home"))
      .and(get("/home", (r) => Response.node(new Label("HOME"))))
      .and(get("/secret", (r) => Response.node(new Label("SECRET"))))
      .transform(LinkHeaderTransformer.create(Link("HOME","/home"), Link("SECRET","/secret")))
  )

  CSSFX.start()
}


object TestExtensions extends SimpleFXAppLauncher(classOf[TestExtensions])
class TestExtensions extends SimpleFXAppApplication(new SimpleFXApp(_) {
  val app = new TestExtensionsApp(stage)
  if(WebAPI.isBrowser) {
    this.root = app
  } else {
    this.scene = new Scene(app, 1400,800)
  }
  app.start(SessionManager.getDefault(app,stage))
})


