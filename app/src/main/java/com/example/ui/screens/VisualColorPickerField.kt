package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.WhiteText
import java.util.Locale

internal val DEFAULT_QUICK_COLOR_PRESETS = listOf(
  "#FFFFFF",
  "#F7F1E3",
  "#FFF1D1",
  "#D2B46C",
  "#D4AF37",
  "#1B4D46",
  "#25D366",
  "#1565C0",
  "#C62828",
  "#111111",
)

private val DIALOG_COLOR_GRID = listOf(
  "#FFFFFF", "#F7F1E3", "#FFF1D1", "#FFE0B2", "#FFCCBC", "#F8BBD0",
  "#E1BEE7", "#D1C4E9", "#BBDEFB", "#B2EBF2", "#C8E6C9", "#DCEDC8",
  "#D4AF37", "#D2B46C", "#FF9800", "#E53935", "#D81B60", "#8E24AA",
  "#1E88E5", "#00897B", "#25D366", "#1B4D46", "#4E342E", "#111111",
)

internal fun parseHexColorOrDefault(hex: String, fallback: Color = Color.White): Color =
  runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }.getOrDefault(fallback)

internal fun rgbToHex(red: Int, green: Int, blue: Int): String =
  String.format(
    Locale.US,
    "#%02X%02X%02X",
    red.coerceIn(0, 255),
    green.coerceIn(0, 255),
    blue.coerceIn(0, 255),
  )

@Composable
internal fun VisualColorPickerField(
  label: String,
  selectedHex: String,
  onColorSelected: (String) -> Unit,
  enabled: Boolean = true,
  quickPresets: List<String> = DEFAULT_QUICK_COLOR_PRESETS,
  modifier: Modifier = Modifier,
) {
  var showDialog by remember { mutableStateOf(false) }
  val selectedColor = remember(selectedHex) { parseHexColorOrDefault(selectedHex, Color.White) }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label,
      color = DarkPetrolGreen,
      fontSize = 14.sp,
      fontWeight = FontWeight.SemiBold,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Current color preview circle
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(selectedColor)
          .border(2.5.dp, DarkPetrolGreen, CircleShape)
          .padding(3.dp)
          .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
      )

      // Quick color presets row
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        quickPresets.forEach { presetHex ->
          val swatchColor = parseHexColorOrDefault(presetHex)
          val isSelected = selectedHex.trim().equals(presetHex, ignoreCase = true)
          Box(
            modifier = Modifier
              .size(34.dp)
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(swatchColor)
              .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) DarkPetrolGreen else DarkPetrolGreen.copy(alpha = 0.35f),
                shape = CircleShape,
              )
              .clickable(enabled = enabled) { onColorSelected(presetHex.uppercase(Locale.US)) }
          )
        }
      }
    }

    OutlinedButton(
      onClick = { showDialog = true },
      enabled = enabled,
      border = BorderStroke(1.dp, DarkPetrolGreen),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Palette,
        contentDescription = "تخصيص أي لون",
        tint = DarkPetrolGreen,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "تخصيص أي لون",
        color = DarkPetrolGreen,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }

  if (showDialog) {
    VisualColorPickerDialog(
      title = label,
      initialHex = selectedHex,
      onDismiss = { showDialog = false },
      onConfirm = { chosenHex ->
        showDialog = false
        onColorSelected(chosenHex)
      },
    )
  }
}

@Composable
private fun VisualColorPickerDialog(
  title: String,
  initialHex: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val initialColor = remember(initialHex) { parseHexColorOrDefault(initialHex, Color.White) }
  val initialArgb = initialColor.toArgb()
  val initialHsv = remember(initialArgb) {
    FloatArray(3).also { android.graphics.Color.colorToHSV(initialArgb, it) }
  }

  var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
  var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
  var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0f, 1f)) }

  var red by remember { mutableIntStateOf(android.graphics.Color.red(initialArgb)) }
  var green by remember { mutableIntStateOf(android.graphics.Color.green(initialArgb)) }
  var blue by remember { mutableIntStateOf(android.graphics.Color.blue(initialArgb)) }

  fun syncFromHsv(h: Float, s: Float, v: Float) {
    hue = h.coerceIn(0f, 360f)
    saturation = s.coerceIn(0f, 1f)
    brightness = v.coerceIn(0f, 1f)
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness))
    red = android.graphics.Color.red(argb)
    green = android.graphics.Color.green(argb)
    blue = android.graphics.Color.blue(argb)
  }

  fun syncFromRgb(r: Int, g: Int, b: Int) {
    red = r.coerceIn(0, 255)
    green = g.coerceIn(0, 255)
    blue = b.coerceIn(0, 255)
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(red, green, blue, hsv)
    hue = hsv[0].coerceIn(0f, 360f)
    saturation = hsv[1].coerceIn(0f, 1f)
    brightness = hsv[2].coerceIn(0f, 1f)
  }

  val activeColor = Color(red / 255f, green / 255f, blue / 255f)
  val hueBaseColor = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .padding(vertical = 16.dp),
      shape = RoundedCornerShape(20.dp),
      color = CreamGoldSelected,
      border = BorderStroke(1.5.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header + live color preview (no hex code displayed)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "اختيار اللون",
              color = DarkPetrolGreen,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = title,
              color = DarkTextOnGold,
              fontSize = 12.sp,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("المعاينة:", color = DarkTextOnGold, fontSize = 12.sp)
            Box(
              modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(activeColor)
                .border(2.5.dp, DarkPetrolGreen, CircleShape)
                .padding(3.dp)
                .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            )
          }
        }

        // 2D Saturation / Brightness interactive spectrum box
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, DarkPetrolGreen.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
        ) {
          Canvas(
            modifier = Modifier
              .matchParentSize()
              .pointerInput(hue) {
                detectTapGestures { offset ->
                  val s = (offset.x / size.width).coerceIn(0f, 1f)
                  val v = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                  syncFromHsv(hue, s, v)
                }
              }
              .pointerInput(hue) {
                detectDragGestures { change, _ ->
                  change.consume()
                  val s = (change.position.x / size.width).coerceIn(0f, 1f)
                  val v = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                  syncFromHsv(hue, s, v)
                }
              }
          ) {
            drawRect(
              brush = Brush.horizontalGradient(
                colors = listOf(Color.White, hueBaseColor)
              )
            )
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black)
              )
            )
            val cx = (saturation * size.width).coerceIn(0f, size.width)
            val cy = ((1f - brightness) * size.height).coerceIn(0f, size.height)
            drawCircle(
              color = Color.Black.copy(alpha = 0.65f),
              radius = 12.dp.toPx(),
              center = Offset(cx, cy),
              style = Stroke(width = 3.dp.toPx()),
            )
            drawCircle(
              color = Color.White,
              radius = 10.dp.toPx(),
              center = Offset(cx, cy),
              style = Stroke(width = 2.dp.toPx()),
            )
          }
        }

        // Full Hue spectrum bar
        Text("درجة اللون (الطيف الكامل)", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, DarkPetrolGreen.copy(alpha = 0.35f), RoundedCornerShape(50))
        ) {
          val hueColors = remember {
            listOf(
              Color.hsv(0f, 1f, 1f),
              Color.hsv(60f, 1f, 1f),
              Color.hsv(120f, 1f, 1f),
              Color.hsv(180f, 1f, 1f),
              Color.hsv(240f, 1f, 1f),
              Color.hsv(300f, 1f, 1f),
              Color.hsv(360f, 1f, 1f),
            )
          }
          Canvas(
            modifier = Modifier
              .matchParentSize()
              .pointerInput(Unit) {
                detectTapGestures { offset ->
                  val newHue = (offset.x / size.width * 360f).coerceIn(0f, 360f)
                  syncFromHsv(newHue, saturation, brightness)
                }
              }
              .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                  change.consume()
                  val newHue = (change.position.x / size.width * 360f).coerceIn(0f, 360f)
                  syncFromHsv(newHue, saturation, brightness)
                }
              }
          ) {
            drawRect(brush = Brush.horizontalGradient(colors = hueColors))
            val hx = ((hue / 360f) * size.width).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
            val hy = size.height / 2f
            drawCircle(
              color = Color.Black.copy(alpha = 0.5f),
              radius = 11.dp.toPx(),
              center = Offset(hx, hy),
              style = Stroke(width = 3.dp.toPx()),
            )
            drawCircle(
              color = Color.White,
              radius = 9.dp.toPx(),
              center = Offset(hx, hy),
              style = Stroke(width = 2.dp.toPx()),
            )
          }
        }

        // RGB Sliders
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = Color.White,
          border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text("منزلقات الألوان الأساسية (RGB)", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            RgbChannelSlider(
              label = "أحمر",
              value = red,
              tint = Color(0xFFD32F2F),
              onValueChange = { syncFromRgb(it, green, blue) },
            )
            RgbChannelSlider(
              label = "أخضر",
              value = green,
              tint = Color(0xFF2E7D32),
              onValueChange = { syncFromRgb(red, it, blue) },
            )
            RgbChannelSlider(
              label = "أزرق",
              value = blue,
              tint = Color(0xFF1565C0),
              onValueChange = { syncFromRgb(red, green, it) },
            )
          }
        }

        // Diverse preset color grid
        Text("ألوان جاهزة متنوعة", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          DIALOG_COLOR_GRID.chunked(6).forEach { rowColors ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              rowColors.forEach { presetHex ->
                val swatchColor = parseHexColorOrDefault(presetHex)
                val presetArgb = swatchColor.toArgb()
                val isMatch = android.graphics.Color.red(presetArgb) == red &&
                  android.graphics.Color.green(presetArgb) == green &&
                  android.graphics.Color.blue(presetArgb) == blue
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                      width = if (isMatch) 3.dp else 1.dp,
                      color = if (isMatch) DarkPetrolGreen else DarkPetrolGreen.copy(alpha = 0.3f),
                      shape = CircleShape,
                    )
                    .clickable {
                      syncFromRgb(
                        android.graphics.Color.red(presetArgb),
                        android.graphics.Color.green(presetArgb),
                        android.graphics.Color.blue(presetArgb),
                      )
                    }
                )
              }
            }
          }
        }

        // Confirm / Cancel buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            border = BorderStroke(1.dp, DarkPetrolGreen),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Text("إلغاء", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
          }
          Button(
            onClick = { onConfirm(rgbToHex(red, green, blue)) },
            colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Text("اعتماد اللون", color = WhiteText, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun RgbChannelSlider(
  label: String,
  value: Int,
  tint: Color,
  onValueChange: (Int) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "$label: $value",
      color = DarkTextOnGold,
      fontSize = 12.sp,
      modifier = Modifier.width(68.dp),
    )
    Slider(
      value = value.toFloat(),
      onValueChange = { onValueChange(it.toInt().coerceIn(0, 255)) },
      valueRange = 0f..255f,
      colors = SliderDefaults.colors(
        thumbColor = tint,
        activeTrackColor = tint,
      ),
      modifier = Modifier.weight(1f),
    )
  }
}
