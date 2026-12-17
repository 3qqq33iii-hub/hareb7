package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp

enum class StoreCategory(val title: String) {
  ALL("الكل"),
  FOOD("مواد غذائية"),
  CLOTHING("ملابس"),
  BEAUTY("عطور وتجميل"),
  ACCESSORIES("إكسسوارات"),
  PHONES("جوالات"),
  HOMEWARE("أواني منزلية"),
  FURNISHINGS("مفروشات"),
  HOME_APPLIANCES("أجهزة منزلية"),
  ELECTRONICS("إلكترونيات"),
  BOOKS("مكتبة"),
  TOYS("ألعاب"),
  RESTAURANTS("مطاعم"),
  LIVESTOCK("المواشي"),
  MEAT("اللحوم"),
  VEGETABLES("الخضروات"),
  ELECTRICAL_PLUMBING("كهرباء وسباكة"),
  CRAFTS("حرف وصناعة"),
  CARS_EQUIPMENT("سيارات ومعدات"),
  OTHER("أخرى");

  companion object {
    val publishableCategories: List<StoreCategory>
      get() = entries.filterNot { it == ALL }
  }
}

data class AppDisplaySettings(
  val marqueeText: String = "مرحباً بكم في متجر حريب",
  val marqueeFontSize: Float = 14f,
  val marqueeTextColor: String = "#FFFFFF",
  val marqueeBackgroundColor: String = "#1B4D46",
  val marqueeBorderColor: String = "#D4AF37",
  val marqueeBorderWidth: Float = 0f,
  val marqueeSpeed: Float = 60f,
  val headerBackgroundColor: String = "#F7F1E3",
  val headerBackgroundImageUrl: String? = null,
  val adCardBackgroundColor: String = "#1B4D46",
  val adCardBorderEnabled: Boolean = false,
  val adCardBorderColor: String = "#39FF14",
  val adCardBorderWidth: Float = 2.5f,
  val adCardDoubleBorderEnabled: Boolean = false,
  val adCardInnerBorderColor: String = "#00E5FF",
  val adCardInnerBorderWidth: Float = 2f,
)

data class CategoryFrameSetting(
  val categoryKey: String,
  val imageUrl: String?,
  val backgroundColor: String = "#FFF1D1",
  val frameWidthDp: Int = 174,
  val frameHeightDp: Int = 136,
  val textColor: String = "#2E3A45",
  val textSizeSp: Int = 14,
)

fun resolveCategoryFrameSetting(
  category: StoreCategory,
  frameSettings: List<CategoryFrameSetting>,
): CategoryFrameSetting? {
  val globalSetting = frameSettings.firstOrNull { it.categoryKey == "GLOBAL" }
  if (category == StoreCategory.ALL) {
    return globalSetting
  }
  return frameSettings.firstOrNull { it.categoryKey == category.name } ?: globalSetting
}

data class CategoryIconModel(
  val categoryKey: String = "",
  val imageUrl: String = "",
)

@Keep
data class AdModel(
  val id: String = "",
  val userId: String = "",
  val profileId: String = "",
  val title: String = "",
  val price: Double = 0.0,
  val category: String = "",
  val sellerName: String = "",
  val whatsappNumber: String = "",
  val imageUrl: String = "",
  val imageUrls: List<String> = emptyList(),
  val size: String? = null,
  val color: String? = null,
  val description: String? = null,
  val contactMethod: String = "whatsapp",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  val gallery: List<String>
    get() = imageUrls.ifEmpty { listOf(imageUrl).filter { it.isNotBlank() } }

  val formattedPrice: String
    get() {
      val cleanPrice =
        if (price % 1.0 == 0.0) price.toLong().toString() else price.toString()
      return "$cleanPrice ريال"
    }

  fun isOwnedBy(currentUserId: String?, currentProfileId: String? = null): Boolean {
    val normalizedUid = currentUserId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    val normalizedPid = currentProfileId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    val adUid = userId.trim().takeIf { it.isNotBlank() && it != "null" }
    val adPid = profileId.trim().takeIf { it.isNotBlank() && it != "null" }
    if (normalizedUid != null && (adUid == normalizedUid || adPid == normalizedUid)) return true
    if (normalizedPid != null && (adPid == normalizedPid || adUid == normalizedPid)) return true
    return false
  }
}

@Keep
data class ChatMessage(
  val id: String = "",
  val adId: String = "",
  val senderId: String = "",
  val recipientId: String = "",
  val participants: List<String> = emptyList(),
  val body: String = "",
  val senderName: String = "مستخدم",
  val read: Boolean = false,
  val createdAt: Timestamp? = null,
  val readAt: Timestamp? = null,
)

@Keep
data class BannerModel(
  val id: String = "",
  val imageUrl: String = "",
  val title: String? = null,
  val sortOrder: Long = 0L,
  val isActive: Boolean = true,
)

data class StoreStatusModel(
  val id: String = "",
  val userId: String = "",
  val authorName: String = "معلن",
  val caption: String = "",
  val imageUrl: String? = null,
  val backgroundColor: String = "#1B4D46",
  val createdAt: String = "",
  val expiresAt: String = "",
  val viewsCount: Int = 0,
  val isSeen: Boolean = false,
)

data class SupportMessageModel(
  val id: String = "",
  val senderName: String = "",
  val phoneOrEmail: String = "",
  val message: String = "",
  val userId: String? = null,
  val isRead: Boolean = false,
  val adminReply: String? = null,
  val createdAt: String = "",
  val repliedAt: String? = null,
)


