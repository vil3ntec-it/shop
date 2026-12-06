package ir.vil3ntec.tohid.pay.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.toComposeImageBitmap
import ir.vil3ntec.tohid.core.image.ImagePrep
import ir.vil3ntec.tohid.ios.IosPickers
import java.io.File
import java.net.toByteArray
import java.net.toNSData
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreImage.CIDetector
import platform.CoreImage.CIDetectorAccuracy
import platform.CoreImage.CIDetectorAccuracyHigh
import platform.CoreImage.CIDetectorTypeQRCode
import platform.CoreImage.CIImage
import platform.CoreImage.CIQRCodeFeature
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIRectFill

object ShopQrPicture {
  const val MAX_INPUT_BYTES = 25 * 1024 * 1024
  const val MAX_SIDE = 1024
  const val CAN_READ = true

  sealed interface Prep {
    class Ok(val jpeg: ByteArray, val payload: String) : Prep
    data object NotImage : Prep
    data object TooBig : Prep
    data object NoQr : Prep
  }

  suspend fun prepare(bytes: ByteArray): Prep = withContext(Dispatchers.Default) {
    if (bytes.size > MAX_INPUT_BYTES) return@withContext Prep.TooBig
    val image = UIImage.imageWithData(bytes.toNSData()) ?: return@withContext Prep.NotImage
    val (w, h) = image.size.useContents { width * image.scale to height * image.scale }
    if (w < 1 || h < 1) return@withContext Prep.NotImage
    if (ImagePrep.tooManyPixels(w.toInt(), h.toInt())) return@withContext Prep.TooBig
    val scale = minOf(1.0, MAX_SIDE / maxOf(w, h))
    val width = (w * scale).toInt().coerceAtLeast(1).toDouble()
    val height = (h * scale).toInt().coerceAtLeast(1).toDouble()
    val rect = CGRectMake(0.0, 0.0, width, height)
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(width, height), true, 1.0)
    val jpeg = try {
      UIColor.whiteColor.setFill()
      UIRectFill(rect)
      image.drawInRect(rect)
      UIGraphicsGetImageFromCurrentImageContext()?.let { UIImageJPEGRepresentation(it, 0.92)?.toByteArray() }
    } finally {
      UIGraphicsEndImageContext()
    } ?: return@withContext Prep.NotImage
    val payload = read(jpeg) ?: return@withContext Prep.NoQr
    Prep.Ok(jpeg, payload)
  }

  suspend fun read(bytes: ByteArray): String? = withContext(Dispatchers.Default) {
    if (bytes.isEmpty() || bytes.size > MAX_INPUT_BYTES) return@withContext null
    val image = CIImage.imageWithData(bytes.toNSData()) ?: return@withContext null
    val detector = CIDetector.detectorOfType(CIDetectorTypeQRCode, context = null,
      options = mapOf(CIDetectorAccuracy to CIDetectorAccuracyHigh)) ?: return@withContext null
    detector.featuresInImage(image).filterIsInstance<CIQRCodeFeature>().mapNotNull { it.messageString?.trim() }
      .filter { it.isNotEmpty() }.distinct().singleOrNull()
  }

  fun bitmap(bytes: ByteArray): ImageBitmap? = runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

  @Composable
  fun picker(onPicked: (ByteArray?) -> Unit): () -> Unit {
    val done = rememberUpdatedState(onPicked)
    return {
      IosPickers.pickImages(1) { uris ->
        uris.firstOrNull()?.path?.let { path ->
          val file = File(path)
          done.value(runCatching { file.takeIf { it.length() in 1L..MAX_INPUT_BYTES.toLong() }?.readBytes() }.getOrNull())
        }
      }
    }
  }
}
