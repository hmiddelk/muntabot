package shared

import org.scalajs.dom.document
import muntabot.Muntabot
import rehearsal.Rehearsal

val apps: Array[App] = Array(Muntabot, Rehearsal)

abstract class App:
  val page: String
  def currentSubpage: String = ""
  def link = s"$page/$currentSubpage"
  def title: String // a def, so a title can follow the current language
  def setupUI(): Unit
  def run: Unit =
    document.title = title
    setupUI()
object App:
  def runApp(page: String): Unit =
    var notFound = true
    for app <- apps do
      if page == app.page then
        notFound = false
        app.run

    if (notFound) then Document.pageNotFound()
