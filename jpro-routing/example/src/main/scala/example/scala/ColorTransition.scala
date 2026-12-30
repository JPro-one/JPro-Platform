package example.scala

import one.jpro.platform.routing.Route.{get, redirect}
import com.jpro.webapi.WebAPI
import one.jpro.platform.routing.{Transformers, LinkUtil, Response, Route, RouteNode, RouteUtils}
import one.jpro.platform.routing.sessionmanager.SessionManager
import simplefx.all._
import simplefx.core._
import one.jpro.platform.routing.dev.DevTransformer

class ColorTransition(stage: Stage) extends RouteNode(stage) {
  private def format(v: Double) = {
    val in = Integer.toHexString((v * 255).round.toInt)
    if (in.length == 1) "0" + in
    else in
  }
  def toHexString(value: Color): String = "#" + (format(value.getRed) + format(value.getGreen) + format(value.getBlue) + format(value.getOpacity)).toUpperCase
  def gen(x: String, next: String, color: Color): Response = Response.node(new StackPane {
    LinkUtil.setLink(this,next)
    this <++ new Label(x) {
      this.style = "-fx-font-size: 36px;"
    }
    this.style = s"-fx-background-color: ${toHexString(color)};"
  })
  /* Util rename into LinkUtil */
  setRoute(
    Route.empty() /* StartRoute? */
      .and(redirect("/", "/green"))
      .and(get("/green", r => gen("Green","/red", Color.GREEN)))
      .and(get("/red", r => gen("Red", "/blue", Color.RED)))
      .and(get("/blue", r => gen("Blue", "/yellow", Color.BLUE)))
      .and(get("/yellow", r => gen("Yellow", "/red", Color.YELLOW)))
      .path("/colors",
        Route.empty()
          .and(get("/green", r => gen("Green","./red", Color.GREEN)))
          .and(get("/red", r => gen("Red", "./green", Color.RED)))
      )
      // Alternative names: with, apply, map, use, modify, wrap, transform
      // enhancer, operations
      .transform(Transformers.fullscreen(true))
      .transform(RouteUtils.sideTransition(1))
      .transform(DevTransformer.create())
  )
}


object ColorTransitionApp extends SimpleFXAppLauncher(classOf[ColorTransitionApp])
class ColorTransitionApp extends SimpleFXAppApplication(new SimpleFXApp(_) {
  val app = new ColorTransition(stage)
  if(WebAPI.isBrowser) {
    this.root = app
  } else {
    this.scene = new Scene(app, 1400,800)
  }
  app.start(SessionManager.getDefault(app,stage))
})
