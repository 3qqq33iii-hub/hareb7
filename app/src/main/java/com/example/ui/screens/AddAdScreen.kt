package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AdModel
import com.example.data.model.StoreCategory
import com.example.ui.theme.*
import com.example.ui.viewmodel.StoreUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAdScreen(
  uiState: StoreUiState,
  onBack: () -> Unit,
  onPublishAd: (String, String, StoreCategory, String, List<Pair<ByteArray, String>>, String?, String?, String, String) -> Unit,
  onPublishSuccessConsumed: () -> Unit,
  editingAd: AdModel? = null,
  onUpdateAd: (
    String,
    String,
    String,
    StoreCategory,
    String,
    List<String>,
    List<Pair<ByteArray, String>>,
    String?,
    String?,
    String,
    String,
  ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val isEditMode = editingAd != null

  var title by remember(editingAd?.id) { mutableStateOf(editingAd?.title.orEmpty()) }
  var priceText by remember(editingAd?.id) {
    mutableStateOf(
      editingAd?.price?.let { p ->
        if (p % 1.0 == 0.0) p.toLong().toString() else p.toString()
      }.orEmpty()
    )
  }
  var selectedCategory by remember(editingAd?.id) {
    mutableStateOf(
      StoreCategory.publishableCategories.firstOrNull { it.title == editingAd?.category }
        ?: StoreCategory.ELECTRONICS
    )
  }
  var categoryExpanded by remember { mutableStateOf(false) }
  var contactMethod by remember(editingAd?.id) {
    mutableStateOf(
      editingAd?.contactMethod?.takeIf { it == "chat" || it == "whatsapp" } ?: "whatsapp"
    )
  }
  var whatsappNumber by remember(editingAd?.id, uiState.currentUser?.phone) {
    mutableStateOf(
      editingAd?.whatsappNumber?.takeIf { it.isNotBlank() }
        ?: uiState.currentUser?.phone.orEmpty()
    )
  }
  var size by remember(editingAd?.id) { mutableStateOf(editingAd?.size.orEmpty()) }
  var color by remember(editingAd?.id) { mutableStateOf(editingAd?.color.orEmpty()) }
  var description by remember(editingAd?.id) { mutableStateOf(editingAd?.description.orEmpty()) }
  var existingImageUrls by remember(editingAd?.id) {
    mutableStateOf(editingAd?.gallery.orEmpty().take(4))
  }
  var newSelectedUris by remember(editingAd?.id) { mutableStateOf<List<Uri>>(emptyList()) }

  val totalImagesCount = existingImageUrls.size + newSelectedUris.size

  val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
    if (uris.isNotEmpty()) {
      val remaining = (4 - existingImageUrls.size).coerceAtLeast(0)
      newSelectedUris = (newSelectedUris + uris).distinct().take(remaining)
    }
  }

  LaunchedEffect(uiState.adPublishSuccess) {
    if (uiState.adPublishSuccess) {
      onPublishSuccessConsumed()
      onBack()
    }
  }

  val fieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DarkPetrolGreen,
    unfocusedBorderColor = DarkPetrolGreen.copy(alpha = 0.45f),
    focusedContainerColor = PureWhite,
    unfocusedContainerColor = PureWhite,
    focusedLabelColor = DarkPetrolGreen,
  )

  Column(modifier = modifier.fillMaxSize().background(SandGoldBackground).testTag("add_ad_screen")) {
    Row(
      modifier = Modifier.fillMaxWidth().background(DarkPetrolGreen).statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = WhiteText)
      }
      Text(
        text = if (isEditMode) "تعديل الإعلان" else "إنشاء إعلان جديد",
        color = WhiteText,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
      )
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
      Surface(shape = RoundedCornerShape(16.dp), color = CreamGoldSelected, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("صور الصنف (حتى 4 صور)", color = DarkTextOnGold, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            existingImageUrls.forEachIndexed { index, url ->
              Box(Modifier.size(104.dp).clip(RoundedCornerShape(12.dp)).background(PureWhite)) {
                AsyncImage(
                  model = url,
                  contentDescription = "صورة الإعلان الحالية ${index + 1}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
                if (index == 0) {
                  Text(
                    "الصورة الرئيسية",
                    color = WhiteText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(DarkPetrolGreen.copy(alpha = 0.82f)).padding(4.dp),
                  )
                }
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .clickable {
                      existingImageUrls = existingImageUrls.filterIndexed { i, _ -> i != index }
                    }
                    .padding(4.dp),
                  contentAlignment = Alignment.TopEnd,
                ) {
                  Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.68f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(Icons.Filled.Close, contentDescription = "حذف الصورة", tint = WhiteText, modifier = Modifier.size(15.dp))
                  }
                }
              }
            }

            newSelectedUris.forEachIndexed { index, uri ->
              val overallIndex = existingImageUrls.size + index
              Box(Modifier.size(104.dp).clip(RoundedCornerShape(12.dp)).background(PureWhite)) {
                AsyncImage(
                  model = uri,
                  contentDescription = "صورة الصنف ${overallIndex + 1}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
                if (overallIndex == 0) {
                  Text(
                    "الصورة الرئيسية",
                    color = WhiteText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(DarkPetrolGreen.copy(alpha = 0.82f)).padding(4.dp),
                  )
                }
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .clickable {
                      newSelectedUris = newSelectedUris.filterIndexed { i, _ -> i != index }
                    }
                    .padding(4.dp),
                  contentAlignment = Alignment.TopEnd,
                ) {
                  Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.68f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(Icons.Filled.Close, contentDescription = "حذف الصورة", tint = WhiteText, modifier = Modifier.size(15.dp))
                  }
                }
              }
            }

            if (totalImagesCount < 4) {
              Surface(
                shape = RoundedCornerShape(12.dp), color = PureWhite,
                border = BorderStroke(1.5.dp, DarkPetrolGreen.copy(alpha = 0.45f)),
                modifier = Modifier.size(104.dp).clickable {
                  picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.testTag("pick_ad_images"),
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                  Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(32.dp))
                  Text("إضافة صور", color = DarkTextOnGold, fontSize = 11.sp)
                  Text("$totalImagesCount/4", color = DarkPetrolGreen, fontSize = 10.sp)
                }
              }
            }
          }
          if (totalImagesCount == 0) {
            Spacer(Modifier.height(6.dp))
            Text(
              text = "يجب أن يحتوي الإعلان على صورة واحدة على الأقل",
              color = SoftErrorRed,
              fontSize = 12.sp,
            )
          }
          Spacer(Modifier.height(14.dp))
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم الصنف") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("ad_title_input"))
          Spacer(Modifier.height(10.dp))
          OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("السعر بالريال") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("ad_price_input"))
          Spacer(Modifier.height(10.dp))
          ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { categoryExpanded = !categoryExpanded }) {
            OutlinedTextField(value = selectedCategory.title, onValueChange = {}, readOnly = true, label = { Text("القسم") },
              trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
              colors = fieldColors, modifier = Modifier.menuAnchor().fillMaxWidth().testTag("ad_category_dropdown"))
            ExposedDropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
              StoreCategory.publishableCategories.forEach { category ->
                DropdownMenuItem(text = { Text(category.title) }, onClick = { selectedCategory = category; categoryExpanded = false })
              }
            }
          }
          Spacer(Modifier.height(14.dp))
          Text("طريقة التواصل", color = DarkTextOnGold, fontWeight = FontWeight.Bold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(selected = contactMethod == "whatsapp", onClick = { contactMethod = "whatsapp" }, label = { Text("واتساب") })
            FilterChip(selected = contactMethod == "chat", onClick = { contactMethod = "chat" }, label = { Text("دردشة خاصة") })
          }
          if (contactMethod == "whatsapp") {
            OutlinedTextField(value = whatsappNumber, onValueChange = { whatsappNumber = it }, label = { Text("رقم الواتساب (9677XXXXXXXX)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("ad_whatsapp_input"))
          }
          Spacer(Modifier.height(10.dp))
          OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("المقاس (اختياري)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
          Spacer(Modifier.height(10.dp))
          OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("اللون (اختياري)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
          Spacer(Modifier.height(10.dp))
          OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("الوصف (اختياري)") }, minLines = 3, maxLines = 5, colors = fieldColors, modifier = Modifier.fillMaxWidth().testTag("ad_description_input"))
          Spacer(Modifier.height(12.dp))
          Text("اسم المعلن: ${uiState.currentUser?.fullName ?: "يظهر بعد تسجيل الدخول"}", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(18.dp))
          if (uiState.isRestricted || uiState.restrictPosting) {
            Text(
              text = if (isEditMode) {
                "تم تقييد حسابك ومنعك من تعديل الإعلانات من قبل الإدارة."
              } else {
                "تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة."
              },
              color = SoftErrorRed,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
            )
            Spacer(Modifier.height(10.dp))
          }
          Button(
            onClick = {
              if (editingAd != null && newSelectedUris.isEmpty()) {
                if (existingImageUrls.size in 1..4) {
                  onUpdateAd(
                    editingAd.id,
                    title,
                    priceText,
                    selectedCategory,
                    whatsappNumber,
                    existingImageUrls,
                    emptyList(),
                    size,
                    color,
                    contactMethod,
                    description,
                  )
                }
              } else {
                scope.launch(Dispatchers.IO) {
                  var invalidImage = false
                  val files = newSelectedUris.mapNotNull { uri ->
                    val res = readUriBytes(context, uri)
                    if (res == null) {
                      invalidImage = true
                      null
                    } else {
                      res
                    }
                  }
                  withContext(Dispatchers.Main) {
                    if (invalidImage) {
                      Toast.makeText(context, "تعذر قراءة بعض الصور أو تجاوزت الحد الأقصى للحجم (10 ميجابايت)", Toast.LENGTH_LONG).show()
                    }
                    if (editingAd != null) {
                      if (existingImageUrls.size + files.size in 1..4) {
                        onUpdateAd(
                          editingAd.id,
                          title,
                          priceText,
                          selectedCategory,
                          whatsappNumber,
                          existingImageUrls,
                          files,
                          size,
                          color,
                          contactMethod,
                          description,
                        )
                      }
                    } else if (files.isNotEmpty()) {
                      onPublishAd(title, priceText, selectedCategory, whatsappNumber, files, size, color, contactMethod, description)
                    }
                  }
                }
              }
            },
            enabled = !uiState.isPublishingAd && totalImagesCount in 1..4 && !uiState.isRestricted && !uiState.restrictPosting,
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("publish_ad_button"),
          ) {
            if (uiState.isPublishingAd) {
              CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } else {
              Text(
                text = if (isEditMode) "حفظ التعديلات" else "نشر الإعلان",
                color = WhiteText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }
}

private fun readUriBytes(context: Context, uri: Uri): Pair<ByteArray, String>? {
  val mime = context.contentResolver.getType(uri)
  val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
  return runCatching {
    context.contentResolver.openInputStream(uri)?.use { stream ->
      val maxBytes = 10 * 1024 * 1024
      val buffer = ByteArray(8192)
      val out = java.io.ByteArrayOutputStream()
      var total = 0
      var read: Int
      while (stream.read(buffer).also { read = it } != -1) {
        total += read
        if (total > maxBytes) return@use null
        out.write(buffer, 0, read)
      }
      out.toByteArray() to ext
    }
  }.getOrNull()
}
