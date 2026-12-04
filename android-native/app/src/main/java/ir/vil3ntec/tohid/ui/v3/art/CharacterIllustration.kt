package ir.vil3ntec.tohid.ui.v3.art

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import ir.vil3ntec.tohid.ui.Platform
import ir.vil3ntec.tohid.ui.screens.Motion
import ir.vil3ntec.tohid.ui.v3.LocalV3Covered
import ir.vil3ntec.tohid.ui.v3.V3Depth
import ir.vil3ntec.tohid.ui.v3.art.platform.rememberResumed
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

// The first frames play once at 12 fps. The last 32 sample one quiet breathing cycle.
internal val LocalCharacterDecoder = staticCompositionLocalOf<CoroutineDispatcher> { Dispatchers.Default }

private const val FRAME_WIDTH = 176
private const val FRAME_HEIGHT = 112
private const val COLUMNS = 8
private const val IDLE_FRAMES = 32
private const val IDLE_SECONDS = 5.4f

@Composable
internal fun CharacterIllustration(kind: V3ArtKind, modifier: Modifier) {
  val route = LocalCharacterRoute.current
  val scene = remember(kind, route) { CharacterScene.forState(kind, route) }
  key(scene) {
    val context = LocalContext.current
    val motion = Motion.enabled
    val decoder = LocalCharacterDecoder.current
    var pixels by remember { mutableStateOf(IntSize.Zero) }
    // Use the original high-resolution illustration when the small atlas would be enlarged.
    val useAtlas = motion && min(pixels.width / FRAME_WIDTH.toFloat(), pixels.height / FRAME_HEIGHT.toFloat()) <= 1.25f
    val image by key(useAtlas) {
      produceState<ImageBitmap?>(null, context, pixels == IntSize.Zero) {
        if (pixels != IntSize.Zero) {
          val asset = if (useAtlas) scene.asset else scene.asset + "-still"
          value = withContext(decoder) { Platform.characterImage(context, asset) }
        }
      }
    }
    var onScreen by remember { mutableStateOf(true) }
    val resumed = rememberResumed()
    val running = motion && onScreen && resumed && !LocalV3Covered.current && V3Depth.sheets.intValue <= LocalArtLayer.current
    val intro = if (useAtlas) scene.introFrames / 12f else 0f
    val elapsed = rememberArtElapsed(running && image != null, intro, IDLE_SECONDS)
    val frame by remember(scene) {
      derivedStateOf {
        val t = elapsed.floatValue
        if (t < intro) (t * 12).toInt()
        else scene.introFrames + ((t - intro) * IDLE_FRAMES / IDLE_SECONDS).toInt().coerceIn(0, IDLE_FRAMES - 1)
      }
    }
    Canvas(modifier.onSizeChanged { pixels = it }.onGloballyPositioned {
      val bounds = it.boundsInWindow()
      onScreen = bounds.width > 0 && bounds.height > 0
    }.clearAndSetSemantics {
      this[V3ArtKindKey] = kind
      this[V3ArtAnimatedKey] = running
      this[V3ArtCharacterKey] = true
    }) {
      val bitmap = image ?: return@Canvas
      val src = if (useAtlas) IntSize(FRAME_WIDTH, FRAME_HEIGHT) else IntSize(bitmap.width, bitmap.height)
      val start = if (useAtlas) IntOffset(frame % COLUMNS * src.width, frame / COLUMNS * src.height) else IntOffset.Zero
      val scale = min(size.width / src.width, size.height / src.height)
      val dest = IntSize((src.width * scale).roundToInt(), (src.height * scale).roundToInt())
      val lift = if (motion && !useAtlas) {
        (1f - cos(2 * PI * elapsed.floatValue / IDLE_SECONDS).toFloat()) * dest.height * .006f
      } else 0f
      val offset = IntOffset(((size.width - dest.width) / 2).roundToInt(), ((size.height - dest.height) / 2 - lift).roundToInt())
      drawImage(bitmap, srcOffset = start, srcSize = src, dstOffset = offset, dstSize = dest, filterQuality = FilterQuality.Medium)
    }
  }
}
