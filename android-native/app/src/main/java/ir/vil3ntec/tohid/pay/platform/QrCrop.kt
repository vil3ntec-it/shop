package ir.vil3ntec.tohid.pay.platform

import androidx.compose.ui.unit.IntRect
import kotlin.math.roundToInt

/** Coordinates in the upright image. The square is measured against its shorter side. */
internal data class QrCrop(val x: Float = .5f, val y: Float = .5f, val fraction: Float = 1f) {
  fun bounds(width: Int, height: Int): IntRect {
    val side = (minOf(width, height) * fraction).roundToInt().coerceIn(1, minOf(width, height))
    val left = (x * width - side / 2f).roundToInt().coerceIn(0, width - side)
    val top = (y * height - side / 2f).roundToInt().coerceIn(0, height - side)
    return IntRect(left, top, left + side, top + side)
  }
}

internal sealed interface QrRaster {
  class Image(val bytes: ByteArray) : QrRaster
  data object Invalid : QrRaster
  data object TooBig : QrRaster
}

internal suspend fun prepareQr(bytes: ByteArray, crop: QrCrop?): ShopQrPicture.Prep =
  when (val result = ShopQrPicture.render(bytes, crop, ShopQrPicture.MAX_SIDE)) {
    QrRaster.Invalid -> ShopQrPicture.Prep.NotImage
    QrRaster.TooBig -> ShopQrPicture.Prep.TooBig
    is QrRaster.Image -> ShopQrPicture.read(result.bytes)?.let { ShopQrPicture.Prep.Ok(result.bytes, it) }
      ?: ShopQrPicture.Prep.NoQr
  }
