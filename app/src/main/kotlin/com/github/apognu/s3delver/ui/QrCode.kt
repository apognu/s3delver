package com.github.apognu.s3delver.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

fun qrMatrix(text: String): BitMatrix = QRCodeWriter().encode(
  text,
  BarcodeFormat.QR_CODE,
  0,
  0,
  mapOf(
    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
    EncodeHintType.MARGIN to 0,
  ),
)

@Composable
fun QrCode(
  text: String,
  contentDescription: String,
  modifier: Modifier = Modifier,
  color: Color = Color.Black,
) {
  val matrix = remember(text) { qrMatrix(text) }

  Canvas(
    modifier = modifier
      .aspectRatio(1f)
      .semantics { this.contentDescription = contentDescription },
  ) {
    val module = size.width / matrix.width

    // Overlapping neighbours by half a pixel hides the antialiasing seams between modules.
    val cell = Size(module + 0.5f, module + 0.5f)

    for (y in 0 until matrix.height) {
      for (x in 0 until matrix.width) {
        if (matrix[x, y]) {
          drawRect(color, topLeft = Offset(x * module, y * module), size = cell)
        }
      }
    }
  }
}
