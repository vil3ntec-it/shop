package ir.vil3ntec.tohid.ui.theme

import androidx.compose.ui.graphics.Color

/** Fixed contrast for the terminal navigation, including when the work area uses a light theme. */
internal object TerminalRail {
  val base = Color(0xFF101D37)
  val line = Color(0xFF304567)
  val hover = Color(0xFF23395D)
  val active = Color(0xFF2447CC)
  val text = Color(0xFFF4F8FF)
  val secondary = Color(0xFFBFCAE1)
  val depth = Color(0xFF10142E)
  val indigo = Color(0xFF6860E6)
  val ocean = Color(0xFF1583E3)
  val rose = Color(0xFFFF919E)
  val mint = Color(0xFF58E4BB)
  val amber = Color(0xFFFFC26F)
  val sky = Color(0xFF76C9FF)
  val lilac = Color(0xFFBAA7FF)
  val marker = Color(0xFF64E3D4)
}

/** Desktop-only surfaces. Table labels use the same contrast in both themes. */
internal object TerminalSurfaces {
  val lightWorkspace = Color(0xFFEFF2F6)
  val lightTableBand = Color(0xFF222D40)
  val darkTableBand = Color(0xFF303D51)
  val tableAccent = Color(0xFFBDEBE7)
}
