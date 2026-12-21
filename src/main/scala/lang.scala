package shared

import org.scalajs.dom

/** UI language. Swedish is the default. */
enum Lang:
  case Sv, En

object Lang:
  /** The choice is remembered in the browser (localStorage), so English stays selected after a
    * reload. Storage can be unavailable (some privacy modes throw on access): then we fall back
    * to Swedish and simply do not remember. */
  private val storageKey = "muntabot.lang"

  private def load(): Lang =
    try if dom.window.localStorage.getItem(storageKey) == "En" then En else Sv
    catch case _: Throwable => Sv

  private def save(l: Lang): Unit =
    try dom.window.localStorage.setItem(storageKey, l.toString)
    catch case _: Throwable => ()

  /** Declare the page language on <html lang="..."> so the browser does not offer to machine-
    * translate an English page as if it were Swedish. */
  private def applyHtmlLang(l: Lang): Unit =
    val root = dom.document.documentElement
    if root != null then root.setAttribute("lang", if l == En then "en" else "sv")

  var current: Lang =
    val l = load()
    applyHtmlLang(l)
    l

  /** Change the language, remember it in the browser and update <html lang>. */
  def set(l: Lang): Unit =
    current = l
    save(l)
    applyHtmlLang(l)

  def isEn: Boolean = current == En

/** The quest data for the currently selected language. */
def terms: Seq[(Week, Concepts | Contrasts | Code)] =
  if Lang.isEn then termsEn else termsSv
