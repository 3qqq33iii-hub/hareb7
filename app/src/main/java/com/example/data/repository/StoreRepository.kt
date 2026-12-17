package com.example.data.repository

import android.content.Context
import com.example.data.model.AppDisplaySettings
import com.example.data.model.AdModel
import com.example.data.model.BannerModel
import com.example.data.model.ChatMessage
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.CategoryIconModel
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.StoreCategory
import com.example.data.model.StoreStatusModel
import com.example.data.model.SupportMessageModel
import com.example.data.model.UserProfile
import com.example.data.remote.FirebaseClientProvider
import com.example.data.remote.RegisteredUserProfile
import com.example.data.remote.SupabaseAdsClient
import com.example.data.remote.UserDeletionOutcome
import com.example.data.remote.UserModerationStatus
import com.example.data.remote.authStateFlow
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

data class SignUpOutcome(
  val profile: UserProfile,
  val verificationEmailSent: Boolean,
  val verificationError: Throwable? = null,
)

class StoreRepository(
  private val auth: FirebaseAuth = FirebaseClientProvider.auth,
  private val appContext: Context? = null,
) {
  constructor(context: Context) : this(
    auth = FirebaseClientProvider.auth,
    appContext = context.applicationContext,
  )

  val isConfigured: Boolean = true

  val authStateFlow: Flow<FirebaseUser?>
    get() = auth.authStateFlow()

  fun currentUser(): FirebaseUser? = auth.currentUser

  fun currentUserId(): String? = auth.currentUser?.uid

  fun currentUserEmail(): String? = auth.currentUser?.email

  fun isEmailVerified(): Boolean = auth.currentUser?.isEmailVerified == true

  suspend fun fetchCurrentStaffRole(forceRefreshToken: Boolean = false): Result<String?> =
    try {
      Result.success(SupabaseAdsClient.fetchCurrentStaffRole(auth.currentUser, forceRefreshToken))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchStaffMembers(): Result<List<com.example.data.remote.AppStaffMember>> =
    try {
      Result.success(SupabaseAdsClient.fetchStaffMembers(auth.currentUser))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun saveStaffMember(email: String, role: String): Result<Unit> =
    try {
      SupabaseAdsClient.saveStaffMember(auth.currentUser, email, role)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun removeStaffMember(email: String): Result<Unit> =
    try {
      SupabaseAdsClient.removeStaffMember(auth.currentUser, email)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchRegisteredUsers(): Result<List<RegisteredUserProfile>> =
    try {
      Result.success(SupabaseAdsClient.fetchRegisteredUsers(auth.currentUser))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  internal data class MessagingEligibility(
    val allowed: Boolean,
    val reason: String? = null,
  )

  internal companion object {
    fun evaluateMessagingEligibility(
      supabaseCheckSucceeded: Boolean,
      supabaseProfileExists: Boolean,
      supabaseRestricted: Boolean,
      supabaseRestrictMessaging: Boolean,
      supabaseDeleted: Boolean,
    ): MessagingEligibility {
      if (!supabaseCheckSucceeded) {
        return MessagingEligibility(false, "تعذر التحقق من صلاحية المراسلة؛ حاول مرة أخرى")
      }
      if (supabaseDeleted) {
        return MessagingEligibility(false, "تم حذف هذا الحساب نهائياً من قبل الإدارة")
      }
      if (!supabaseProfileExists) {
        return MessagingEligibility(false, "ملف حسابك غير مكتمل أو غير موجود؛ أكمل ملفك أو أعد تسجيل الدخول للمراسلة")
      }
      if (supabaseRestricted || supabaseRestrictMessaging) {
        return MessagingEligibility(false, "تم تقييد حسابك ومنعك من المراسلة من قبل الإدارة")
      }
      return MessagingEligibility(true)
    }
  }

  suspend fun fetchCurrentUserRestrictions(): Result<UserModerationStatus> {
    val currentUser = auth.currentUser ?: return Result.success(UserModerationStatus(profileExists = false))
    return try {
      Result.success(SupabaseAdsClient.fetchCurrentUserRestrictions(currentUser))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun updateUserRestrictions(
    firebaseUid: String,
    profileId: String,
    isRestricted: Boolean,
    restrictPosting: Boolean,
    restrictMessaging: Boolean,
  ): Result<Unit> =
    try {
      SupabaseAdsClient.updateUserRestrictions(
        user = auth.currentUser,
        firebaseUid = firebaseUid,
        profileId = profileId,
        isRestricted = isRestricted,
        restrictPosting = restrictPosting,
        restrictMessaging = restrictMessaging,
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun setUserVerifiedBadge(profileId: String, verified: Boolean): Result<Unit> =
    try {
      SupabaseAdsClient.setUserVerifiedBadge(auth.currentUser, profileId, verified)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun deleteRegisteredUser(
    firebaseUid: String,
    profileId: String,
    email: String,
  ): Result<UserDeletionOutcome> =
    try {
      Result.success(
        SupabaseAdsClient.deleteRegisteredUser(
          user = auth.currentUser,
          firebaseUid = firebaseUid,
          profileId = profileId,
          email = email,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchStaffPermissionsConfig(): Result<StaffPermissionsConfig> =
    try { Result.success(SupabaseAdsClient.fetchStaffPermissionsConfig(auth.currentUser)) }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { Result.failure(e) }

  suspend fun saveStaffPermissionsConfig(config: StaffPermissionsConfig): Result<Unit> =
    try { SupabaseAdsClient.saveStaffPermissionsConfig(auth.currentUser, config); Result.success(Unit) }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { Result.failure(e) }

  suspend fun fetchAppDisplaySettings(): Result<AppDisplaySettings> =
    try { Result.success(SupabaseAdsClient.fetchAppDisplaySettings(auth.currentUser)) }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { Result.failure(e) }

  suspend fun saveAppDisplaySettings(settings: AppDisplaySettings): Result<Unit> =
    try { SupabaseAdsClient.saveAppDisplaySettings(auth.currentUser, settings); Result.success(Unit) }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { Result.failure(e) }

  suspend fun saveHeaderBackground(
    imageBytes: ByteArray?,
    headerBackgroundColor: String,
    removeImage: Boolean = false,
  ): Result<Unit> =
    try {
      SupabaseAdsClient.saveHeaderBackground(
        user = auth.currentUser,
        imageBytes = imageBytes,
        headerBackgroundColor = headerBackgroundColor,
        removeImage = removeImage,
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchCategoryFrameSettings(): Result<List<CategoryFrameSetting>> =
    try {
      Result.success(SupabaseAdsClient.fetchCategoryFrameSettings(auth.currentUser))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun saveCategoryFrameSetting(
    categoryKey: String,
    imageBytes: ByteArray?,
    backgroundColor: String,
    frameWidthDp: Int,
    frameHeightDp: Int,
    textColor: String,
    textSizeSp: Int,
  ): Result<Unit> =
    try {
      SupabaseAdsClient.saveCategoryFrameSetting(auth.currentUser, categoryKey, imageBytes, backgroundColor, frameWidthDp, frameHeightDp, textColor, textSizeSp)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun resetCategoryFrameSetting(categoryKey: String): Result<Unit> =
    try {
      SupabaseAdsClient.resetCategoryFrameSetting(auth.currentUser, categoryKey)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchCategoryIcons(): Result<List<CategoryIconModel>> =
    try {
      Result.success(SupabaseAdsClient.fetchCategoryIcons(auth.currentUser))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun saveCategoryIcon(categoryKey: String, imageBytes: ByteArray): Result<Unit> =
    try {
      SupabaseAdsClient.saveCategoryIcon(auth.currentUser, categoryKey, imageBytes)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun removeCategoryIcon(categoryKey: String): Result<Unit> =
    try {
      SupabaseAdsClient.removeCategoryIcon(auth.currentUser, categoryKey)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchAds(category: StoreCategory = StoreCategory.ALL): Result<List<AdModel>> =
    try {
      Result.success(SupabaseAdsClient.fetchAds(auth.currentUser, category))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchUserAds(userId: String, profileId: String? = null): Result<List<AdModel>> =
    try {
      Result.success(SupabaseAdsClient.fetchUserAds(auth.currentUser, userId, profileId))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  private fun statusPrefs() =
    appContext?.getSharedPreferences("matjar_status_views", Context.MODE_PRIVATE)

  private fun seenPrefsKey(): String =
    "seen_${auth.currentUser?.uid ?: "guest"}"

  private fun getOrCreateDeviceKey(): String {
    val prefs = statusPrefs() ?: return "ephemeral"
    val existing = prefs.getString("device_viewer_key", null)
    if (!existing.isNullOrBlank()) return existing
    val created = java.util.UUID.randomUUID().toString()
    prefs.edit().putString("device_viewer_key", created).apply()
    return created
  }

  private fun localSeenStatusIds(): Set<String> =
    statusPrefs()?.getStringSet(seenPrefsKey(), emptySet())?.toSet() ?: emptySet()

  private fun saveSeenStatusLocally(statusId: String) {
    val prefs = statusPrefs() ?: return
    val key = seenPrefsKey()
    val updated = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
    if (updated.add(statusId)) {
      prefs.edit().putStringSet(key, updated).apply()
    }
  }

  suspend fun fetchStatuses(): Result<List<StoreStatusModel>> =
    try {
      Result.success(SupabaseAdsClient.fetchStatuses(auth.currentUser, localSeenStatusIds()))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun recordStatusView(statusId: String): Result<Int?> =
    try {
      saveSeenStatusLocally(statusId)
      val count = SupabaseAdsClient.recordStatusView(
        user = auth.currentUser,
        statusId = statusId,
        deviceKey = getOrCreateDeviceKey(),
      )
      Result.success(count)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun createStatus(
    authorName: String,
    caption: String,
    imageBytes: ByteArray?,
    backgroundColor: String,
  ): Result<StoreStatusModel> =
    try {
      Result.success(
        SupabaseAdsClient.createStatus(
          user = auth.currentUser,
          authorName = authorName,
          caption = caption,
          imageBytes = imageBytes,
          backgroundColor = backgroundColor,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun deleteStatus(statusId: String): Result<Unit> =
    try {
      SupabaseAdsClient.deleteStatus(auth.currentUser, statusId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchBanners(): Result<List<BannerModel>> =
    try {
      Result.success(SupabaseAdsClient.fetchBanners(auth.currentUser))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchProfile(userId: String): Result<UserProfile?> =
    try {
      Result.success(SupabaseAdsClient.fetchProfile(auth.currentUser, userId))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun signIn(emailInput: String, passwordInput: String): Result<UserProfile?> =
    try {
      val result = auth.signInWithEmailAndPassword(emailInput.trim(), passwordInput).await()
      val user = result.user ?: throw IllegalStateException("تعذر تسجيل الدخول")
      val profile = ensureUserProfile(user)
      Result.success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun signUp(emailInput: String, passwordInput: String): Result<SignUpOutcome> =
    try {
      val cleanEmail = emailInput.trim()
      val result = auth.createUserWithEmailAndPassword(cleanEmail, passwordInput).await()
      val user = result.user ?: throw IllegalStateException("تعذر إنشاء الحساب")

      val profile = ensureUserProfile(user)
      var verificationSent = false
      var verificationError: Throwable? = null
      try {
        user.sendEmailVerification().await()
        verificationSent = true
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        verificationError = e
      }

      Result.success(
        SignUpOutcome(
          profile = profile,
          verificationEmailSent = verificationSent,
          verificationError = verificationError,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun resendEmailVerification(): Result<Unit> =
    try {
      val user = auth.currentUser ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
      user.sendEmailVerification().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun reloadCurrentUserAndSyncVerification(): Result<Boolean> =
    try {
      val user = auth.currentUser ?: throw IllegalStateException("لا توجد جلسة نشطة")
      user.reload().await()
      val refreshedUser = auth.currentUser ?: user
      val verified = refreshedUser.isEmailVerified
      if (verified) {
        runCatching { refreshedUser.getIdToken(true).await() }
      }
      Result.success(verified)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile?> =
    try {
      val credential = GoogleAuthProvider.getCredential(idToken, null)
      val result = auth.signInWithCredential(credential).await()
      val user = result.user ?: throw IllegalStateException("تعذر تسجيل الدخول عبر Google")
      val profile = ensureUserProfile(user)
      Result.success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun sendPasswordReset(emailInput: String): Result<Unit> =
    try {
      auth.sendPasswordResetEmail(emailInput.trim()).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun updatePassword(newPassword: String): Result<Unit> =
    try {
      require(newPassword.length >= 6) { "يجب ألا تقل كلمة المرور عن 6 أحرف" }
      val user = auth.currentUser ?: throw IllegalStateException("انتهت الجلسة؛ سجّل الدخول مجدداً")
      user.updatePassword(newPassword).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun saveProfile(fullName: String, phone: String): Result<UserProfile> {
    val user = auth.currentUser
      ?: return Result.failure(IllegalStateException("انتهت الجلسة؛ سجّل الدخول مجدداً"))
    return try {
      val cleanName = fullName.trim()
      require(cleanName.length in 2..100) { "اكتب اسماً صحيحاً من حرفين إلى 100 حرف" }
      val cleanPhone = normalizePhone(phone).take(30)
      require(cleanPhone.filter { it.isDigit() }.length in 7..15) {
        "أدخل رقم جوال صحيحاً من 7 إلى 15 رقماً"
      }
      SupabaseAdsClient.syncUserProfile(user, cleanName, cleanPhone, user.email.orEmpty())
      val saved = SupabaseAdsClient.fetchProfile(user, user.uid)
        ?: throw IllegalStateException("تم حفظ الملف لكن تعذر قراءته من Supabase")
      Result.success(saved)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun updateProfile(fullName: String, phone: String): Result<UserProfile> =
    saveProfile(fullName, phone)

  suspend fun ensureUserProfile(user: FirebaseUser): UserProfile {
    val restrictions = SupabaseAdsClient.fetchCurrentUserRestrictions(user)
    if (restrictions.isDeleted) {
      auth.signOut()
      throw IllegalStateException("تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن تسجيل الدخول به.")
    }
    SupabaseAdsClient.syncUserProfile(
      user = user,
      fullName = user.displayName.orEmpty(),
      phone = user.phoneNumber.orEmpty(),
      email = user.email.orEmpty(),
    )
    return SupabaseAdsClient.fetchProfile(user, user.uid)
      ?: throw IllegalStateException("تعذر إنشاء أو تحميل ملف الحساب من Supabase")
  }

  fun signOut() {
    auth.signOut()
  }

  suspend fun createAd(
    title: String,
    price: Double,
    category: StoreCategory,
    sellerName: String,
    whatsappNumber: String,
    imageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String?,
  ): Result<AdModel> =
    try {
      Result.success(
        SupabaseAdsClient.createAd(
          user = auth.currentUser,
          title = title,
          price = price,
          category = category,
          sellerName = sellerName,
          whatsappNumber = whatsappNumber,
          imageFiles = imageFiles,
          size = size,
          color = color,
          contactMethod = contactMethod,
          description = description,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchChatMessages(adId: String): Result<List<ChatMessage>> =
    try {
      Result.success(SupabaseAdsClient.fetchChatMessages(auth.currentUser, adId))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun fetchUnreadChatCounts(): Result<Map<String, Int>> =
    try {
      Result.success(SupabaseAdsClient.fetchUnreadChatCounts(auth.currentUser))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun markChatMessagesRead(adId: String, otherUserId: String): Result<Unit> =
    try {
      SupabaseAdsClient.markChatMessagesRead(auth.currentUser, adId, otherUserId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun sendChatMessage(
    adId: String,
    recipientId: String,
    body: String,
    senderName: String,
  ): Result<Unit> =
    try {
      SupabaseAdsClient.sendChatMessage(auth.currentUser, adId, recipientId, body, senderName)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun updateAd(
    adId: String,
    title: String,
    price: Double,
    category: StoreCategory,
    sellerName: String,
    whatsappNumber: String,
    keptImageUrls: List<String>,
    newImageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String?,
  ): Result<AdModel> =
    try {
      Result.success(
        SupabaseAdsClient.updateAd(
          user = auth.currentUser,
          adId = adId,
          title = title,
          price = price,
          category = category,
          sellerName = sellerName,
          whatsappNumber = whatsappNumber,
          keptImageUrls = keptImageUrls,
          newImageFiles = newImageFiles,
          size = size,
          color = color,
          contactMethod = contactMethod,
          description = description,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun deleteAd(adId: String): Result<Unit> =
    try {
      SupabaseAdsClient.deleteAd(auth.currentUser, adId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun sendContactMessage(
    senderName: String,
    contactInfo: String,
    message: String,
  ): Result<Unit> {
    return try {
      val cleanName = senderName.trim().take(100)
      val cleanContact = contactInfo.trim().take(150)
      val cleanMessage = message.trim().take(2000)
      require(cleanName.isNotEmpty() && cleanContact.isNotEmpty() && cleanMessage.isNotEmpty()) {
        "يرجى تعبئة جميع الحقول"
      }
      SupabaseAdsClient.sendSupportMessage(auth.currentUser, cleanName, cleanContact, cleanMessage)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun fetchSupportMessages(isAdmin: Boolean): Result<List<SupportMessageModel>> =
    try {
      Result.success(SupabaseAdsClient.fetchSupportMessages(auth.currentUser, isAdmin))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun markSupportMessageRead(messageId: String): Result<Unit> =
    try {
      SupabaseAdsClient.markSupportMessageRead(auth.currentUser, messageId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun markSupportMessagesRead(messageIds: List<String>): Result<Unit> =
    try {
      SupabaseAdsClient.markSupportMessagesRead(auth.currentUser, messageIds)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun markAllSupportMessagesRead(): Result<Unit> =
    try {
      SupabaseAdsClient.markAllSupportMessagesRead(auth.currentUser)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun replySupportMessage(messageId: String, reply: String): Result<Unit> =
    try {
      SupabaseAdsClient.replySupportMessage(auth.currentUser, messageId, reply)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun replySupportThreadMessage(
    targetMessage: SupportMessageModel,
    reply: String,
  ): Result<Pair<String, String>> =
    try {
      Result.success(SupabaseAdsClient.replySupportThreadMessage(auth.currentUser, targetMessage, reply))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  suspend fun deleteSupportMessage(messageId: String): Result<Unit> =
    try {
      SupabaseAdsClient.deleteSupportMessage(auth.currentUser, messageId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  private fun normalizePhone(rawPhone: String): String {
    val digitsOnly = rawPhone.filter { it.isDigit() }
    return when {
      digitsOnly.startsWith("00") -> digitsOnly.drop(2)
      digitsOnly.startsWith("7") && digitsOnly.length == 9 -> "967$digitsOnly"
      else -> digitsOnly
    }
  }
}


