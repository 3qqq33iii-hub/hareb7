package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.StoreCategory
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.WhiteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

@Composable
internal fun CategoryFrameAdminPanel(
  settings: List<CategoryFrameSetting>,
  isSaving: Boolean,
  feedback: String?,
  onSave: (String, ByteArray?, String, Int, Int, String, Int) -> Unit,
  onReset: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var selectedCategoryKey by remember { mutableStateOf("GLOBAL") }
  var categoryMenuExpanded by remember { mutableStateOf(false) }

  val globalSetting = settings.firstOrNull { it.categoryKey == "GLOBAL" }
  val selectedSetting = settings.firstOrNull { it.categoryKey == selectedCategoryKey }
  val effectiveSetting = selectedSetting ?: globalSetting
  val isGlobalTarget = selectedCategoryKey == "GLOBAL"
  val selectedTargetLabel = remember(selectedCategoryKey) {
    if (selectedCategoryKey == "GLOBAL") {
      "الإطار العام الافتراضي (لجميع الأقسام غير المخصصة)"
    } else {
      StoreCategory.entries.firstOrNull { it.name == selectedCategoryKey }?.title ?: selectedCategoryKey
    }
  }

  var frameWidthDp by remember { mutableStateOf(174f) }
  var frameHeightDp by remember { mutableStateOf(136f) }
  var backgroundColor by remember { mutableStateOf("#FFF1D1") }
  var textColor by remember { mutableStateOf("#2E3A45") }
  var textSizeSp by remember { mutableStateOf(14f) }
  var localFeedback by remember { mutableStateOf<String?>(null) }
  var showResetConfirmation by remember { mutableStateOf(false) }

  LaunchedEffect(
    selectedCategoryKey,
    effectiveSetting?.frameWidthDp,
    effectiveSetting?.frameHeightDp,
    effectiveSetting?.backgroundColor,
    effectiveSetting?.textColor,
    effectiveSetting?.textSizeSp,
  ) {
    frameWidthDp = (effectiveSetting?.frameWidthDp ?: 174).toFloat()
    frameHeightDp = (effectiveSetting?.frameHeightDp ?: 136).toFloat()
    backgroundColor = effectiveSetting?.backgroundColor ?: "#FFF1D1"
    textColor = effectiveSetting?.textColor ?: "#2E3A45"
    textSizeSp = (effectiveSetting?.textSizeSp ?: 14).toFloat()
  }

  val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
    if (uri != null) scope.launch {
      localFeedback = "جارٍ تجهيز الإطار ورفعه..."
      try {
        val bytes = withContext(Dispatchers.IO) { normalizeFrameImage(context, uri) }
        onSave(selectedCategoryKey, bytes, backgroundColor, frameWidthDp.toInt(), frameHeightDp.toInt(), textColor, textSizeSp.toInt())
        // The ViewModel owns the actual save result; let its success/error feedback show.
        localFeedback = null
      } catch (error: Exception) {
        localFeedback = error.message ?: "تعذر تجهيز الصورة"
      }
    }
  }

  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFFFFF8E7),
    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("إدارة إطارات الأقسام ونصوصها", color = DarkPetrolGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
      Text(
        "اختر الإطار العام الافتراضي (GLOBAL) أو خصّص الإطار، أبعاد، لون وحجم خط أسماء الأقسام.",
        color = DarkTextOnGold,
        fontSize = 12.sp,
      )

      Text("القسم المستهدف:", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
      Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { categoryMenuExpanded = true },
          enabled = !isSaving,
          modifier = Modifier.fillMaxWidth(),
        ) {
          val customTag = if (!isGlobalTarget && selectedSetting != null) " (مخصص)" else ""
          Text("$selectedTargetLabel$customTag", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(
          expanded = categoryMenuExpanded,
          onDismissRequest = { categoryMenuExpanded = false },
        ) {
          val globalHasCustom = globalSetting != null
          DropdownMenuItem(
            text = {
              Text(
                text = if (globalHasCustom) "الإطار العام الافتراضي (GLOBAL) ✓" else "الإطار العام الافتراضي (GLOBAL)",
                fontWeight = FontWeight.Bold,
                color = DarkPetrolGreen,
              )
            },
            onClick = {
              selectedCategoryKey = "GLOBAL"
              categoryMenuExpanded = false
            },
          )
          StoreCategory.publishableCategories.forEach { category ->
            val hasCustom = settings.any { it.categoryKey == category.name }
            DropdownMenuItem(
              text = {
                Text(
                  text = if (hasCustom) "${category.title} (مخصص ✓)" else category.title,
                  color = DarkTextOnGold,
                )
              },
              onClick = {
                selectedCategoryKey = category.name
                categoryMenuExpanded = false
              },
            )
          }
        }
      }

      if (!isGlobalTarget && selectedSetting == null) {
        Text(
          "هذا القسم يستخدم الإطار العام الافتراضي حالياً. أي حفظ سيجعل له إطاراً مستقلاً.",
          color = Color(0xFF64748B),
          fontSize = 11.sp,
        )
      }

      Text("معاينة الإطار والنص ($selectedTargetLabel)", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Box(
        modifier = Modifier.fillMaxWidth().height(238.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEFE7D6)),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier.width(frameWidthDp.dp).height(frameHeightDp.dp).clip(RoundedCornerShape(8.dp))
            .background(runCatching { Color(android.graphics.Color.parseColor(backgroundColor)) }.getOrDefault(Color(0xFFFFF1D1))),
          contentAlignment = Alignment.Center,
        ) {
          if (!effectiveSetting?.imageUrl.isNullOrBlank()) {
            AsyncImage(
              model = effectiveSetting?.imageUrl,
              contentDescription = "معاينة إطار $selectedTargetLabel",
              contentScale = ContentScale.FillBounds,
              modifier = Modifier.fillMaxWidth().height(frameHeightDp.dp),
            )
          } else {
            Image(
              painter = painterResource(id = R.drawable.category_frame),
              contentDescription = "الإطار الافتراضي",
              contentScale = ContentScale.FillBounds,
              modifier = Modifier.fillMaxWidth().height(frameHeightDp.dp),
            )
          }
          Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              text = selectedTargetLabel,
              color = runCatching { Color(android.graphics.Color.parseColor(textColor)) }.getOrDefault(DarkTextOnGold),
              fontSize = textSizeSp.sp,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              maxLines = 2,
            )
          }
        }
      }
      Text("العرض الأفقي: ${frameWidthDp.toInt()} dp", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Slider(value = frameWidthDp, onValueChange = { frameWidthDp = it }, valueRange = 100f..260f, enabled = !isSaving)
      Text("الارتفاع: ${frameHeightDp.toInt()} dp", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Slider(value = frameHeightDp, onValueChange = { frameHeightDp = it }, valueRange = 80f..220f, enabled = !isSaving)
      VisualColorPickerField(
        label = "لون خلفية الإطار",
        selectedHex = backgroundColor,
        onColorSelected = { backgroundColor = it },
        enabled = !isSaving,
        quickPresets = listOf("#FFF1D1", "#FFFFFF", "#FCE4EC", "#E3F2FD", "#E8F5E9", "#D7CCC8", "#263238", "#212121"),
      )
      VisualColorPickerField(
        label = "لون خط اسم القسم",
        selectedHex = textColor,
        onColorSelected = { textColor = it },
        enabled = !isSaving,
        quickPresets = listOf("#2E3A45", "#1B4D46", "#0B6E4F", "#C2185B", "#7B1FA2", "#1565C0", "#E65100", "#000000"),
      )
      Text("حجم خط اسم القسم: ${textSizeSp.toInt()} sp", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Slider(value = textSizeSp, onValueChange = { textSizeSp = it }, valueRange = 10f..24f, enabled = !isSaving)
      Button(
        onClick = { imagePicker.launch("image/*") },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
      ) {
        Text(
          if (isGlobalTarget) "رفع صورة الإطار العام الافتراضي" else "رفع صورة إطار قسم $selectedTargetLabel",
          color = WhiteText,
        )
      }
      OutlinedButton(
        onClick = {
          onSave(selectedCategoryKey, null, backgroundColor, frameWidthDp.toInt(), frameHeightDp.toInt(), textColor, textSizeSp.toInt())
        },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("حفظ أبعاد وألوان وحجم خط الإطار")
      }
      OutlinedButton(
        onClick = { showResetConfirmation = true },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          if (isGlobalTarget) "إعادة الإطار العام إلى الوضع الافتراضي"
          else "إزالة تخصيص هذا القسم والعودة للإطار العام",
        )
      }
      if (showResetConfirmation) AlertDialog(
        onDismissRequest = { showResetConfirmation = false },
        title = {
          Text(if (isGlobalTarget) "تأكيد إعادة الإطار العام" else "إزالة تخصيص القسم")
        },
        text = {
          Text(
            if (isGlobalTarget) "سيعود الإطار العام والأبعاد ولون الخلفية إلى الوضع الافتراضي."
            else "سيعود قسم $selectedTargetLabel لاستخدام الإطار العام الافتراضي (GLOBAL)."
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showResetConfirmation = false
              localFeedback = "جارٍ إعادة الإطار..."
              onReset(selectedCategoryKey)
            },
            enabled = !isSaving,
            colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
          ) {
            Text("تأكيد الإعادة", color = WhiteText)
          }
        },
        dismissButton = { OutlinedButton(onClick = { showResetConfirmation = false }) { Text("إلغاء") } },
      )
      if (isSaving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      (localFeedback ?: feedback)?.let { Text(it, color = DarkPetrolGreen, fontSize = 12.sp) }
    }
  }
}

private fun normalizeFrameImage(context: Context, uri: Uri): ByteArray {
  val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    ?: throw IllegalArgumentException("تعذر قراءة الصورة المحددة")
  require(raw.isNotEmpty() && raw.size <= 12 * 1024 * 1024) {
    "اختر صورة لا يتجاوز حجمها 12 ميغابايت"
  }

  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
  require(bounds.outWidth > 0 && bounds.outHeight > 0) { "ملف الصورة غير صالح" }

  var sampleSize = 1
  while (bounds.outWidth / sampleSize > 1800 || bounds.outHeight / sampleSize > 1800) {
    sampleSize *= 2
  }
  val options = BitmapFactory.Options().apply {
    inSampleSize = sampleSize
    inPreferredConfig = Bitmap.Config.ARGB_8888
  }
  val source = BitmapFactory.decodeByteArray(raw, 0, raw.size, options)
    ?: throw IllegalArgumentException("تعذر فك ترميز الصورة")

  val targetWidth = 900
  val targetHeight = 704
  val scale = min(targetWidth.toFloat() / source.width, targetHeight.toFloat() / source.height)
  val drawWidth = (source.width * scale).toInt().coerceAtLeast(1)
  val drawHeight = (source.height * scale).toInt().coerceAtLeast(1)
  val left = (targetWidth - drawWidth) / 2
  val top = (targetHeight - drawHeight) / 2
  val normalized = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
  Canvas(normalized).drawBitmap(
    source,
    null,
    Rect(left, top, left + drawWidth, top + drawHeight),
    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
  )
  val output = ByteArrayOutputStream()
  normalized.compress(Bitmap.CompressFormat.PNG, 100, output)
  source.recycle()
  normalized.recycle()
  val bytes = output.toByteArray()
  require(bytes.size <= 8 * 1024 * 1024) {
    "الصورة الناتجة كبيرة جداً؛ اختر إطاراً أبسط أو أصغر"
  }
  return bytes
}
