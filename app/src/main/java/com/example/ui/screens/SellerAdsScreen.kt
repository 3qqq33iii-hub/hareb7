package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AdModel
import com.example.data.model.AppDisplaySettings
import com.example.ui.theme.*

@Composable
fun SellerAdsScreen(
  sellerName: String,
  ads: List<AdModel>,
  isLoading: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  displaySettings: AppDisplaySettings = AppDisplaySettings(),
  isAuthenticated: Boolean = true,
  currentUserId: String? = null,
  currentProfileId: String? = null,
  isAdmin: Boolean = false,
  onEditAd: (AdModel) -> Unit = {},
  onDeleteAd: (String) -> Unit = {},
) {
  val cardBgColor = parseDisplayColor(displaySettings.adCardBackgroundColor, CreamGoldSelected)
  val outerBorderColor = parseDisplayColor(displaySettings.adCardBorderColor, Color(0xFF39FF14))
  val innerBorderColor = parseDisplayColor(displaySettings.adCardInnerBorderColor, Color(0xFF00E5FF))
  val outerBorderWidth = if (displaySettings.adCardBorderEnabled) displaySettings.adCardBorderWidth.coerceIn(0f, 12f) else 0f
  val innerBorderWidth = if (displaySettings.adCardDoubleBorderEnabled) displaySettings.adCardInnerBorderWidth.coerceIn(0f, 12f) else 0f
  val isLightCard = cardBgColor.luminance() > 0.55f
  val titleColor = if (isLightCard) DarkPetrolGreen else WhiteText
  val bodyColor = if (isLightCard) DarkTextOnGold else WhiteText.copy(alpha = 0.85f)
  val priceColor = if (isLightCard) Color(0xFF0B6E4F) else WhatsAppGreen
  val outerShape = RoundedCornerShape(16.dp)
  val innerShape = RoundedCornerShape(13.dp)
  var pendingDeleteAd by remember { mutableStateOf<AdModel?>(null) }

  Column(Modifier.fillMaxSize().background(SandGoldBackground)) {
    Row(
      Modifier.fillMaxWidth().background(DarkPetrolGreen).statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = WhiteText)
      }
      Column(Modifier.weight(1f)) {
        Text("إعلانات المعلن", color = WhiteText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(sellerName, color = WhiteText.copy(alpha = 0.85f), fontSize = 13.sp)
      }
      IconButton(onClick = onRefresh) {
        Icon(Icons.Filled.Refresh, contentDescription = "تحديث", tint = WhiteText)
      }
    }
    when {
      isLoading && ads.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = DarkPetrolGreen)
      }
      errorMessage != null && ads.isEmpty() -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(errorMessage, color = DarkTextOnGold)
          TextButton(onClick = onRefresh) { Text("إعادة المحاولة", color = DarkPetrolGreen) }
        }
      }
      ads.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("لا توجد إعلانات لهذا المعلن حالياً", color = DarkTextOnGold)
      }
      else -> LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item {
          Text("جميع إعلانات $sellerName (" + ads.size + ")", color = DarkPetrolGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        }
        items(ads, key = { it.id }) { ad ->
          val isOwner = isAuthenticated && ad.isOwnedBy(currentUserId, currentProfileId)
          val canDelete = isOwner || (isAuthenticated && isAdmin)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(3.dp, outerShape)
              .clip(outerShape)
              .background(cardBgColor)
              .then(
                if (outerBorderWidth > 0f) {
                  Modifier.border(outerBorderWidth.dp, outerBorderColor, outerShape)
                    .padding(outerBorderWidth.dp)
                } else {
                  Modifier
                }
              )
              .then(
                if (innerBorderWidth > 0f) {
                  Modifier.padding(3.dp)
                    .clip(innerShape)
                    .border(innerBorderWidth.dp, innerBorderColor, innerShape)
                    .padding((innerBorderWidth + 8f).dp)
                } else {
                  Modifier.padding(10.dp)
                }
              ),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(112.dp).clip(RoundedCornerShape(10.dp)).background(PureWhite), contentAlignment = Alignment.Center) {
                  if (ad.gallery.isNotEmpty()) {
                    AsyncImage(model = ad.gallery.first(), contentDescription = ad.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                  } else {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = DarkPetrolGreen)
                  }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                  Text(ad.title, color = titleColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  Text(ad.formattedPrice, color = priceColor, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
                  Text(ad.category, color = bodyColor, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                  if (!ad.description.isNullOrBlank()) {
                    Text(ad.description, color = bodyColor, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                  }
                }
              }
              if (isOwner || canDelete) {
                Spacer(Modifier.height(10.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (isOwner) {
                    OutlinedButton(
                      onClick = { onEditAd(ad) },
                      border = BorderStroke(1.dp, HeroGoldTitle.copy(alpha = 0.85f)),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("seller_edit_ad_${ad.id}"),
                    ) {
                      Icon(Icons.Filled.Edit, contentDescription = null, tint = HeroGoldTitle, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("تعديل", color = titleColor, fontWeight = FontWeight.Bold)
                    }
                  }
                  if (canDelete) {
                    OutlinedButton(
                      onClick = { pendingDeleteAd = ad },
                      border = BorderStroke(1.dp, Color(0xFFFF8A80)),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("seller_delete_ad_${ad.id}"),
                    ) {
                      Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFFF8A80), modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(6.dp))
                      Text(
                        text = if (isOwner) "حذف" else "حذف (إدارة)",
                        color = Color(0xFFFF8A80),
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  pendingDeleteAd?.let { ad ->
    val isOwnAd = isAuthenticated && ad.isOwnedBy(currentUserId, currentProfileId)
    val confirmMessage = if (!isOwnAd && isAdmin) {
      "هل أنت متأكد من حذف إعلان \"${ad.title}\" للمعلن \"${ad.sellerName}\" بصلاحية الإدارة؟"
    } else {
      "هل أنت متأكد من رغبتك في حذف إعلان \"${ad.title}\"؟"
    }
    AlertDialog(
      onDismissRequest = { pendingDeleteAd = null },
      containerColor = CreamGoldSelected,
      title = { Text("حذف الإعلان", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = confirmMessage,
          color = DarkTextOnGold,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteAd(ad.id)
            pendingDeleteAd = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
        ) {
          Text("حذف", color = WhiteText)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteAd = null }) {
          Text("إلغاء", color = DarkPetrolGreen)
        }
      },
    )
  }
}
