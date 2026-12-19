package com.github.apognu.s3delver.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

enum class DenseButtonStyle { Filled, Tonal, Outlined }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DenseButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  style: DenseButtonStyle = DenseButtonStyle.Filled,
  enabled: Boolean = true,
  loading: Boolean = false,
) {
  val height = ButtonDefaults.ExtraSmallContainerHeight
  val shapes = ButtonDefaults.shapesFor(height)
  val padding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = icon != null || loading)
  val sized = modifier.heightIn(min = height)

  val content: @Composable RowScope.() -> Unit = {
    val iconSize = ButtonDefaults.iconSizeFor(height)

    when {
      loading -> CircularProgressIndicator(Modifier.size(iconSize), strokeWidth = 2.dp)
      icon != null -> Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
    }

    if (loading || icon != null) {
      Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
    }

    Text(text, style = ButtonDefaults.textStyleFor(height))
  }

  when (style) {
    DenseButtonStyle.Filled -> Button(onClick, shapes, sized, enabled, contentPadding = padding, content = content)
    DenseButtonStyle.Tonal -> FilledTonalButton(onClick, shapes, sized, enabled, contentPadding = padding, content = content)
    DenseButtonStyle.Outlined -> OutlinedButton(onClick, shapes, sized, enabled, contentPadding = padding, content = content)
  }
}
