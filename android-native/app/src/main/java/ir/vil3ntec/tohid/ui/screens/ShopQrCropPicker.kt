package ir.vil3ntec.tohid.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import ir.vil3ntec.tohid.core.i18n.Str
import ir.vil3ntec.tohid.core.i18n.StrGoods
import ir.vil3ntec.tohid.core.i18n.StrTillPay
import ir.vil3ntec.tohid.pay.platform.*
import ir.vil3ntec.tohid.ui.v3.V3LiveSpinner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun rememberShopQrCropPicker(onSelected: (ShopQrPicture.Prep.Ok) -> Boolean, onError: (String) -> Unit): () -> Unit {
  var source by remember { mutableStateOf<ByteArray?>(null) }
  val pick = ShopQrPicture.picker { if (it == null) onError(StrGoods.notImage) else source = it }
  source?.let { bytes ->
    key(bytes) {
      var preview by remember { mutableStateOf<ImageBitmap?>(null) }
      var crop by remember { mutableStateOf(QrCrop()) }
      var applying by remember { mutableStateOf(false) }
      var error by remember { mutableStateOf<String?>(null) }
      LaunchedEffect(bytes) {
        val raster = ShopQrPicture.render(bytes, null, ShopQrPicture.MAX_SIDE)
        preview = (raster as? QrRaster.Image)?.let { withContext(Dispatchers.Default) { ShopQrPicture.bitmap(it.bytes) } }
        if (preview == null) {
          onError(if (raster == QrRaster.TooBig) StrGoods.imageTooBig else StrGoods.notImage)
          source = null
        }
      }
      LaunchedEffect(applying) {
        if (applying) {
          when (val result = prepareQr(bytes, crop)) {
            is ShopQrPicture.Prep.Ok -> if (onSelected(result)) source = null
            ShopQrPicture.Prep.NoQr -> error = StrTillPay.qrImageNoQr
            ShopQrPicture.Prep.NotImage -> error = StrGoods.notImage
            ShopQrPicture.Prep.TooBig -> error = StrGoods.imageTooBig
          }
          applying = false
        }
      }
      AlertDialog(
        onDismissRequest = { source = null },
        title = { Text(StrTillPay.cropQr) },
        text = {
          Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(StrTillPay.cropQrHint)
            preview?.let { image ->
              QrCropArea(image, crop, !applying) { crop = it; error = null }
              Slider(value = crop.fraction, onValueChange = { crop = crop.copy(fraction = it); error = null },
                enabled = !applying, valueRange = .05f..1f, modifier = Modifier.semantics { contentDescription = StrTillPay.cropSize })
            }
            if (preview == null || applying) V3LiveSpinner(Modifier.size(24.dp))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
          }
        },
        confirmButton = { TextButton(enabled = preview != null && !applying, onClick = { applying = true }) { Text(StrTillPay.useCrop) } },
        dismissButton = { TextButton(onClick = { source = null }) { Text(Str.close) } },
      )
    }
  }
  return pick
}

private fun fitted(frame: IntSize, bitmap: ImageBitmap): IntRect {
  val scale = minOf(frame.width.toFloat() / bitmap.width, frame.height.toFloat() / bitmap.height)
  val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
  val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
  return IntRect(IntOffset((frame.width - w) / 2, (frame.height - h) / 2), IntSize(w, h))
}

@Composable
private fun QrCropArea(image: ImageBitmap, crop: QrCrop, enabled: Boolean, onChange: (QrCrop) -> Unit) {
  val latest by rememberUpdatedState(crop)
  val change by rememberUpdatedState(onChange)
  Canvas(Modifier.fillMaxWidth().height(232.dp)
    .pointerInput(image, enabled) {
      if (enabled) detectTapGestures { p ->
        val fit = fitted(size, image)
        change(latest.copy(x = ((p.x - fit.left) / fit.width).coerceIn(0f, 1f), y = ((p.y - fit.top) / fit.height).coerceIn(0f, 1f)))
      }
    }
    .pointerInput(image, enabled) {
      if (enabled) detectTransformGestures { _, dragOffset, zoom, _ ->
        val fit = fitted(size, image)
        val old = latest.bounds(fit.width, fit.height)
        change(QrCrop(((old.left + old.width / 2f + dragOffset.x) / fit.width).coerceIn(0f, 1f),
          ((old.top + old.height / 2f + dragOffset.y) / fit.height).coerceIn(0f, 1f), (latest.fraction * zoom).coerceIn(.05f, 1f)))
      }
    }) {
    val fit = fitted(IntSize(size.width.roundToInt(), size.height.roundToInt()), image)
    drawImage(image, dstOffset = fit.topLeft, dstSize = fit.size)
    val region = crop.bounds(fit.width, fit.height)
    val left = (fit.left + region.left).toFloat()
    val top = (fit.top + region.top).toFloat()
    val side = region.width.toFloat()
    clipRect(left, top, left + side, top + side, clipOp = ClipOp.Difference) { drawRect(Color.Black.copy(alpha = .55f)) }
    drawRect(Color.White, Offset(left, top), Size(side, side), style = Stroke(2.dp.toPx()))
  }
}
