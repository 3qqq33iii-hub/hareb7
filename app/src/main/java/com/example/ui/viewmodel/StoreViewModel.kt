package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppDisplaySettings
import com.example.data.model.AdModel
import com.example.data.model.BannerModel
import com.example.data.model.ChatMessage
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.StaffPermissionKey
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.StoreCategory
import com.example.data.model.StoreStatusModel
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportMessageModel
import com.example.data.model.UserProfile
import com.example.data.repository.StoreRepository
import com.example.data.remote.AppStaffMember
import com.example.data.remote.RegisteredUserProfile
import com.example.data.remote.UserModerationStatus
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StoreUiState(
  val ads: List<AdModel> = emptyList(),
  val userAds: List<AdModel> = emptyList(),
  val selectedSellerAds: List<AdModel> = emptyList(),
  val isLoadingSellerAds: Boolean = false,
  val sellerAdsError: String? = null,
  val banners: List<BannerModel> = emptyList(),
  val categoryFrameSettings: List<CategoryFrameSetting> = emptyList(),
  val categoryIcons: List<com.example.data.model.CategoryIconModel> = emptyList(),
  val appDisplaySettings: AppDisplaySettings = AppDisplaySettings(),
  val isSavingDisplaySettings: Boolean = false,
  val displaySettingsFeedback: String? = null,
  val isSavingCategoryFrame: Boolean = false,
  val categoryFrameFeedback: String? = null,
  val selectedCategory: StoreCategory = StoreCategory.ALL,
  val isLoadingAds: Boolean = false,
  val isLoadingAuth: Boolean = false,
  val isResendingVerification: Boolean = false,
  val isCheckingVerification: Boolean = false,
  val isPublishingAd: Boolean = false,
  val isSendingMessage: Boolean = false,
  val currentUserId: String? = null,
  val currentUser: UserProfile? = null,
  val currentUserEmail: String? = null,
  val appRole: String? = null,
  val staffRoleError: String? = null,
  val isCheckingStaffRole: Boolean = false,
  val staffMembers: List<AppStaffMember> = emptyList(),
  val isLoadingStaff: Boolean = false,
  val staffPermissions: StaffPermissionsConfig = StaffPermissionsConfig(),
  val isSavingStaffPermissions: Boolean = false,
  val staffPermissionsFeedback: String? = null,
  val registeredUsers: List<RegisteredUserProfile> = emptyList(),
  val isLoadingRegisteredUsers: Boolean = false,
  val registeredUsersError: String? = null,
  val isManagingUser: Boolean = false,
  val userManagementFeedback: String? = null,
  val adsErrorMessage: String? = null,
  val categoryIconsError: String? = null,
  val isDeletedAccount: Boolean = false,
  val moderationVerificationError: String? = null,
  val isRestricted: Boolean = false,
  val restrictPosting: Boolean = false,
  val restrictMessaging: Boolean = false,
  val isAuthenticated: Boolean = false,
  val isEmailVerified: Boolean = false,
  val needsProfileCompletion: Boolean = false,
  val authMessage: String? = null,
  val authIsError: Boolean = false,
  val actionFeedback: String? = null,
  val adPublishSuccess: Boolean = false,
  val contactSendSuccess: Boolean = false,
  val chatMessages: List<ChatMessage> = emptyList(),
  val unreadChatCounts: Map<String, Int> = emptyMap(),
  val isSendingChat: Boolean = false,
  val statuses: List<StoreStatusModel> = emptyList(),
  val isLoadingStatuses: Boolean = false,
  val isPublishingStatus: Boolean = false,
  val statusError: String? = null,
  val supportMessages: List<SupportMessageModel> = emptyList(),
  val isLoadingSupportMessages: Boolean = false,
  val supportMessagesError: String? = null,
) {
  val unreadSupportCount: Int
    get() = supportMessages.count { !it.isRead }

  val currentProfileId: String?
    get() = currentUser?.profileId?.trim()?.takeIf { it.isNotBlank() && it != "null" }

  val verifiedUserIds: Set<String>
    get() = registeredUsers.filter { it.verifiedBadge }.flatMap { listOf(it.id, it.firebaseUid) }.filter { it.isNotBlank() }.toSet()

  val isAdmin: Boolean
    get() = isAuthenticated && !isDeletedAccount && appRole == "admin"

  val isStaffMember: Boolean
    get() = isAuthenticated && !isDeletedAccount && appRole in setOf("admin", "supervisor", "monitor", "assistant")

  fun hasStaffPermission(key: StaffPermissionKey): Boolean =
    isStaffMember && staffPermissions.hasRolePermission(appRole, key)

  val canViewRegisteredUsers: Boolean
    get() = hasStaffPermission(StaffPermissionKey.VIEW_USERS)

  val canDeleteAnyAd: Boolean
    get() = hasStaffPermission(StaffPermissionKey.DELETE_ADS)

  val canDeleteAnyStatus: Boolean
    get() = hasStaffPermission(StaffPermissionKey.DELETE_STATUSES)

  val canManageUserRestrictions: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_RESTRICTIONS)

  val canManageUserVerifiedBadge: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_VERIFIED_BADGE)

  val canManageSupportInbox: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_SUPPORT)

  val canManageUserRoles: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_ROLES)

  val canDeleteUsers: Boolean
    get() = hasStaffPermission(StaffPermissionKey.DELETE_USERS)

  val canManageAppAppearance: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_APPEARANCE)

  val canAccessAdminDashboard: Boolean
    get() = isStaffMember

  fun isAdOwner(ad: AdModel): Boolean =
    isAuthenticated &&
      !isDeletedAccount &&
      ad.isOwnedBy(currentUserId ?: currentUser?.resolvedUid, currentProfileId)

  fun canDeleteAd(ad: AdModel): Boolean =
    isAdOwner(ad) || canDeleteAnyAd
}

class StoreViewModel(private val repository: StoreRepository) : ViewModel() {

  private var signupRequestInFlight = false

  private val _uiState = MutableStateFlow(StoreUiState())
  val uiState: StateFlow<StoreUiState> = _uiState.asStateFlow()

  init {
    refreshHome()
    observeAuthSession()
    viewModelScope.launch {
      while (true) {
        delay(10_000)
        loadUnreadChatCounts()
        loadSupportMessages(silent = true)
      }
    }
  }

  fun refreshHome() {
    loadBanners()
    loadCategoryFrameSettings()
    loadCategoryIcons()
    loadAppDisplaySettings()
    loadStaffPermissionsConfig()
    loadStatuses()
    loadAds(_uiState.value.selectedCategory)
  }

  fun loadStatuses() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingStatuses = true, statusError = null) }
      repository.fetchStatuses()
        .onSuccess { list ->
          _uiState.update { it.copy(statuses = list, isLoadingStatuses = false, statusError = null) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingStatuses = false,
              statusError = mapFirebaseError(err, fallback = "تعذر تحميل الحالات"),
            )
          }
        }
    }
  }

  fun publishStatus(
    caption: String,
    imageBytes: ByteArray?,
    backgroundColor: String,
    onSuccess: () -> Unit = {},
  ) {
    val state = _uiState.value
    if (!state.isAuthenticated) {
      _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً لنشر حالة") }
      return
    }
    if (state.isRestricted || state.restrictPosting) {
      _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من نشر الحالات أو الإعلانات") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isPublishingStatus = true) }
      val authorName = state.currentUser?.fullName?.ifBlank { state.currentUserEmail ?: "معلن" }
        ?: state.currentUserEmail ?: "معلن"
      repository.createStatus(authorName, caption, imageBytes, backgroundColor)
        .onSuccess { created ->
          _uiState.update { current ->
            current.copy(
              isPublishingStatus = false,
              statuses = listOf(created) + current.statuses,
              actionFeedback = "تم نشر الحالة بنجاح",
            )
          }
          onSuccess()
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isPublishingStatus = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر نشر الحالة"),
            )
          }
        }
    }
  }

  fun deleteStatus(statusId: String) {
    viewModelScope.launch {
      repository.deleteStatus(statusId)
        .onSuccess {
          _uiState.update { state ->
            state.copy(
              statuses = state.statuses.filterNot { it.id == statusId },
              actionFeedback = "تم حذف الحالة",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر حذف الحالة"))
          }
        }
    }
  }

  fun markStatusViewed(statusId: String) {
    if (statusId.isBlank()) return
    _uiState.update { state ->
      state.copy(
        statuses = state.statuses.map { status ->
          if (status.id == statusId) status.copy(isSeen = true) else status
        }
      )
    }
    viewModelScope.launch {
      repository.recordStatusView(statusId).onSuccess { remoteCount ->
        if (remoteCount != null) {
          _uiState.update { state ->
            state.copy(
              statuses = state.statuses.map { status ->
                if (status.id == statusId) {
                  status.copy(isSeen = true, viewsCount = remoteCount)
                } else {
                  status
                }
              }
            )
          }
        }
      }
    }
  }

  fun selectCategory(category: StoreCategory) {
    if (_uiState.value.selectedCategory == category && _uiState.value.ads.isNotEmpty()) return
    _uiState.update { it.copy(selectedCategory = category) }
    loadAds(category)
  }

  fun loadSellerAds(userId: String, profileId: String? = null) {
    val cleanUserId = userId.trim().takeIf { it.isNotBlank() && it != "null" }
    val cleanProfileId = profileId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    val lookupKey = cleanUserId ?: cleanProfileId ?: return
    val matchingAd = (_uiState.value.ads + _uiState.value.userAds).firstOrNull {
      it.userId == lookupKey || it.profileId == lookupKey ||
        (cleanProfileId != null && (it.userId == cleanProfileId || it.profileId == cleanProfileId))
    }
    val sellerProfileId = cleanProfileId
      ?: matchingAd?.profileId?.takeIf { it.isNotBlank() && it != "null" }
    val sellerFirebaseUid = cleanUserId
      ?: matchingAd?.userId?.takeIf { it.isNotBlank() && it != "null" }
      ?: lookupKey
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingSellerAds = true, sellerAdsError = null, selectedSellerAds = emptyList()) }
      repository.fetchUserAds(sellerFirebaseUid, sellerProfileId)
        .onSuccess { ads -> _uiState.update { it.copy(selectedSellerAds = ads, isLoadingSellerAds = false) } }
        .onFailure { error -> _uiState.update { it.copy(isLoadingSellerAds = false, sellerAdsError = mapFirebaseError(error, fallback = "تعذر تحميل إعلانات هذا المعلن")) } }
    }
  }

  fun loadStaffPermissionsConfig() {
    viewModelScope.launch {
      repository.fetchStaffPermissionsConfig().onSuccess { config ->
        _uiState.update { it.copy(staffPermissions = config) }
      }
    }
  }

  fun saveStaffPermissionsConfig(config: StaffPermissionsConfig) {
    if (!_uiState.value.isAdmin) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingStaffPermissions = true, staffPermissionsFeedback = null) }
      repository.saveStaffPermissionsConfig(config)
        .onSuccess {
          val saved = repository.fetchStaffPermissionsConfig().getOrDefault(config)
          _uiState.update {
            it.copy(
              staffPermissions = saved,
              isSavingStaffPermissions = false,
              staffPermissionsFeedback = "تم تحديد وتأكيد صلاحيات الإداريين بنجاح",
              actionFeedback = "تم حفظ صلاحيات الإداريين",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSavingStaffPermissions = false,
              staffPermissionsFeedback = err.message ?: "تعذر حفظ صلاحيات الإداريين",
            )
          }
        }
    }
  }

  fun loadAppDisplaySettings() {
    viewModelScope.launch {
      repository.fetchAppDisplaySettings().onSuccess { settings ->
        _uiState.update { it.copy(appDisplaySettings = settings) }
      }
    }
  }

  fun saveAppDisplaySettings(settings: AppDisplaySettings) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingDisplaySettings = true, displaySettingsFeedback = null) }
      repository.saveAppDisplaySettings(settings)
        .onSuccess {
          repository.fetchAppDisplaySettings().onSuccess { saved ->
            _uiState.update { it.copy(appDisplaySettings = saved, isSavingDisplaySettings = false, displaySettingsFeedback = "تم حفظ إعدادات الشريط والترويسة") }
          }.onFailure { err ->
            _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تم الحفظ لكن تعذر تحديث العرض") }
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تعذر حفظ الإعدادات") }
        }
    }
  }

  fun saveHeaderBackground(imageBytes: ByteArray?, headerBackgroundColor: String, removeImage: Boolean = false) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingDisplaySettings = true, displaySettingsFeedback = null) }
      repository.saveHeaderBackground(imageBytes, headerBackgroundColor, removeImage)
        .onSuccess {
          repository.fetchAppDisplaySettings().onSuccess { saved ->
            val msg = when {
              imageBytes != null -> "تم رفع وتنسيق صورة الترويسة وحفظها بنجاح"
              removeImage -> "تمت إزالة صورة الترويسة والاعتماد على اللون"
              else -> "تم حفظ خلفية الترويسة بنجاح"
            }
            _uiState.update { it.copy(appDisplaySettings = saved, isSavingDisplaySettings = false, displaySettingsFeedback = msg) }
          }.onFailure { err ->
            _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تم الحفظ لكن تعذر تحديث العرض") }
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تعذر حفظ خلفية الترويسة") }
        }
    }
  }

  fun loadCategoryIcons() {
    viewModelScope.launch {
      repository.fetchCategoryIcons()
        .onSuccess { icons ->
          _uiState.update { it.copy(categoryIcons = icons, categoryIconsError = null) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(categoryIconsError = mapFirebaseError(err, fallback = "تعذر تحميل أيقونات الأقسام"))
          }
        }
    }
  }

  fun saveCategoryIcon(categoryKey: String, imageBytes: ByteArray) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.saveCategoryIcon(categoryKey, imageBytes)
        .onSuccess {
          repository.fetchCategoryIcons()
            .onSuccess { icons ->
              _uiState.update {
                it.copy(
                  categoryIcons = icons,
                  categoryIconsError = null,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = "تم رفع وحفظ أيقونة القسم بنجاح",
                )
              }
            }
            .onFailure { err ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = err.message ?: "تم حفظ الأيقونة لكن تعذر تحديث القائمة",
                )
              }
            }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingCategoryFrame = false, categoryFrameFeedback = err.message ?: "تعذر رفع أيقونة القسم") }
        }
    }
  }

  fun removeCategoryIcon(categoryKey: String) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.removeCategoryIcon(categoryKey)
        .onSuccess {
          repository.fetchCategoryIcons()
            .onSuccess { icons ->
              _uiState.update {
                it.copy(
                  categoryIcons = icons,
                  categoryIconsError = null,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = "تمت إزالة أيقونة القسم",
                )
              }
            }
            .onFailure { err ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = err.message ?: "تمت الإزالة لكن تعذر تحديث القائمة",
                )
              }
            }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingCategoryFrame = false, categoryFrameFeedback = err.message ?: "تعذر إزالة الأيقونة") }
        }
    }
  }

  fun saveCategoryFrame(categoryKey: String, imageBytes: ByteArray?, backgroundColor: String, frameWidthDp: Int, frameHeightDp: Int, textColor: String, textSizeSp: Int) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.saveCategoryFrameSetting(categoryKey, imageBytes, backgroundColor, frameWidthDp, frameHeightDp, textColor, textSizeSp)
        .onSuccess { textStylingSaved ->
          repository.fetchCategoryFrameSettings()
            .onSuccess { settings ->
              _uiState.update {
                it.copy(
                  categoryFrameSettings = settings,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = if (textStylingSaved) {
                    "تم حفظ إطار وخلفية ونص القسم بنجاح"
                  } else {
                    "تم حفظ صورة الإطار والخلفية والأبعاد. لم يُحفظ لون/حجم النص لأن ترحيل قاعدة البيانات الاختياري لم يُطبّق بعد."
                  },
                )
              }
            }
            .onFailure { error ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = error.message ?: "تم الحفظ لكن تعذر تحديث العرض",
                )
              }
            }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isSavingCategoryFrame = false,
              categoryFrameFeedback = error.message ?: "تعذر حفظ إعدادات الإطار",
            )
          }
        }
    }
  }

  fun resetCategoryFrame(categoryKey: String) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.resetCategoryFrameSetting(categoryKey)
        .onSuccess {
          repository.fetchCategoryFrameSettings()
            .onSuccess { settings ->
              _uiState.update {
                it.copy(
                  categoryFrameSettings = settings,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = "تمت إعادة إطار القسم المحدد إلى الوضع الافتراضي",
                )
              }
            }
            .onFailure { error ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = error.message ?: "تمت الإعادة لكن تعذر تحديث العرض",
                )
              }
            }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isSavingCategoryFrame = false,
              categoryFrameFeedback = error.message ?: "تعذر إرجاع الإطار للوضع الافتراضي",
            )
          }
        }
    }
  }

  private fun loadCategoryFrameSettings() {
    viewModelScope.launch {
      repository.fetchCategoryFrameSettings().onSuccess { settings ->
        _uiState.update { it.copy(categoryFrameSettings = settings) }
      }
    }
  }

  private fun loadBanners() {
    viewModelScope.launch {
      repository.fetchBanners().onSuccess { banners ->
        _uiState.update { it.copy(banners = banners) }
      }
    }
  }

  fun loadAds(category: StoreCategory = _uiState.value.selectedCategory) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAds = true, adsErrorMessage = null) }
      repository
        .fetchAds(category)
        .onSuccess { list ->
          _uiState.update {
            it.copy(ads = list, isLoadingAds = false, adsErrorMessage = null)
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAds = false,
              adsErrorMessage = mapFirebaseError(error, fallback = "تعذر تحميل الإعلانات من الخادم"),
            )
          }
        }
    }
  }

  private data class StaffDashboardBundle(
    val appRole: String? = null,
    val staffPermissions: StaffPermissionsConfig = StaffPermissionsConfig(),
    val staffMembers: List<AppStaffMember> = emptyList(),
    val registeredUsers: List<RegisteredUserProfile> = emptyList(),
    val staffRoleError: String? = null,
    val registeredUsersError: String? = null,
  )

  private suspend fun loadStaffDashboardBundle(
    isEmailVerified: Boolean,
    forceRefreshToken: Boolean = false,
  ): StaffDashboardBundle {
    val staffPermissions = repository.fetchStaffPermissionsConfig().getOrDefault(_uiState.value.staffPermissions)
    if (!isEmailVerified) return StaffDashboardBundle(staffPermissions = staffPermissions)
    var roleResult = repository.fetchCurrentStaffRole(forceRefreshToken)
    if (roleResult.isFailure && !forceRefreshToken) {
      roleResult = repository.fetchCurrentStaffRole(forceRefreshToken = true)
    }
    if (roleResult.isFailure) {
      val msg = mapFirebaseError(
        roleResult.exceptionOrNull(),
        fallback = "تعذر التحقق من صلاحيات الإدارة. تحقق من الإنترنت وأعد المحاولة.",
      )
      return StaffDashboardBundle(staffPermissions = staffPermissions, staffRoleError = msg)
    }
    val role = roleResult.getOrNull()
    var staffError: String? = null
    val staffMembers =
      if (role == "admin" || staffPermissions.hasRolePermission(role, StaffPermissionKey.MANAGE_ROLES)) {
        repository.fetchStaffMembers().getOrElse { err ->
          if (role == "admin") {
            staffError = mapFirebaseError(err, fallback = "تعذر مزامنة قائمة طاقم الإدارة")
          }
          emptyList()
        }
      } else {
        emptyList()
      }
    var usersError: String? = null
    val registeredUsers =
      if (role in setOf("admin", "supervisor", "monitor", "assistant") &&
        staffPermissions.hasRolePermission(role, StaffPermissionKey.VIEW_USERS)
      ) {
        repository.fetchRegisteredUsers().getOrElse { err ->
          usersError = mapFirebaseError(err, fallback = "تعذر تحميل قائمة المستخدمين المسجلين")
          emptyList()
        }
      } else {
        emptyList()
      }
    return StaffDashboardBundle(
      appRole = role,
      staffPermissions = staffPermissions,
      staffMembers = staffMembers,
      registeredUsers = registeredUsers,
      staffRoleError = staffError,
      registeredUsersError = usersError,
    )
  }

  private fun observeAuthSession() {
    viewModelScope.launch {
      repository.authStateFlow.collect { firebaseUser ->
        if (firebaseUser != null) {
          if (repository.currentUserId() != firebaseUser.uid) return@collect
          val ensureOutcome = runCatching { repository.ensureUserProfile(firebaseUser) }
          if (repository.currentUserId() != firebaseUser.uid) return@collect
          val restrictionsResult = repository.fetchCurrentUserRestrictions()
          val restrictions = restrictionsResult.getOrNull()
          val verificationErr = restrictionsResult.exceptionOrNull()?.let {
            mapFirebaseError(it, fallback = "تعذر التحقق من صلاحية الحساب للمراسلة والنشر")
          }
          val deletedMessage =
            if (restrictions?.isDeleted == true ||
              ensureOutcome.exceptionOrNull()?.message?.contains("حذف هذا الحساب") == true
            ) {
              ensureOutcome.exceptionOrNull()?.message
                ?: "تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن تسجيل الدخول به."
            } else null
          if (deletedMessage != null) {
            withContext(NonCancellable) { repository.signOut() }
            _uiState.update {
              it.copy(
                isAuthenticated = false,
                currentUserId = null,
                currentUser = null,
                currentUserEmail = null,
                appRole = null,
                isDeletedAccount = true,
                moderationVerificationError = null,
                isRestricted = true,
                userAds = emptyList(),
                authMessage = deletedMessage,
                authIsError = true,
                actionFeedback = deletedMessage,
              )
            }
            return@collect
          }
          val profile =
            ensureOutcome.getOrNull()
              ?: repository.fetchProfile(firebaseUser.uid).getOrNull()
          var adsSyncError: String? = null
          val userAds = repository.fetchUserAds(firebaseUser.uid, profile?.profileId).getOrElse { err ->
            adsSyncError = mapFirebaseError(err, fallback = "تعذر جلب إعلاناتك الحالية")
            emptyList()
          }
          val bundle = loadStaffDashboardBundle(isEmailVerified = firebaseUser.isEmailVerified)
          if (repository.currentUserId() != firebaseUser.uid) return@collect
          _uiState.update {
            it.copy(
              isAuthenticated = true,
              currentUserId = firebaseUser.uid,
              currentUser = profile,
              currentUserEmail = firebaseUser.email ?: profile?.email,
              isEmailVerified = firebaseUser.isEmailVerified,
              isDeletedAccount = false,
              moderationVerificationError = verificationErr,
              isRestricted = restrictions?.isRestricted == true,
              restrictPosting = restrictions?.restrictPosting == true,
              restrictMessaging = restrictions?.restrictMessaging == true,
              userAds = userAds,
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              needsProfileCompletion = profileNeedsCompletion(profile),
              actionFeedback = adsSyncError ?: it.actionFeedback,
            )
          }
          loadUnreadChatCounts()
          loadSupportMessages(silent = true)
        } else {
          _uiState.update {
            it.copy(
              isAuthenticated = false,
              currentUserId = null,
              currentUser = null,
              currentUserEmail = null,
              appRole = null,
              staffRoleError = null,
              isCheckingStaffRole = false,
              staffMembers = emptyList(),
              isLoadingStaff = false,
              isSavingStaffPermissions = false,
              staffPermissionsFeedback = null,
              registeredUsers = emptyList(),
              isLoadingRegisteredUsers = false,
              registeredUsersError = null,
              isManagingUser = false,
              userManagementFeedback = null,
              isDeletedAccount = false,
              moderationVerificationError = null,
              isRestricted = false,
              restrictPosting = false,
              restrictMessaging = false,
              isEmailVerified = false,
              userAds = emptyList(),
              unreadChatCounts = emptyMap(),
              chatMessages = emptyList(),
              supportMessages = emptyList(),
              isLoadingSupportMessages = false,
              supportMessagesError = null,
              needsProfileCompletion = false,
            )
          }
        }
      }
    }
  }

  fun signIn(email: String, password: String) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || password.isBlank()) {
      _uiState.update {
        it.copy(authMessage = "يرجى إدخال البريد الإلكتروني وكلمة المرور", authIsError = true)
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
      repository
        .signIn(cleanEmail, password)
        .onSuccess { profile ->
          val uid = repository.currentUserId().orEmpty()
          var userAdsError: String? = null
          val userAds =
            if (uid.isNotBlank()) repository.fetchUserAds(uid, profile?.profileId).getOrElse { err ->
              userAdsError = mapFirebaseError(err, fallback = "تعذر جلب إعلاناتك الحالية")
              emptyList()
            }
            else emptyList()
          val verified = repository.isEmailVerified()
          val restrictionsResult = repository.fetchCurrentUserRestrictions()
          val restrictions = restrictionsResult.getOrNull()
          val verificationErr = restrictionsResult.exceptionOrNull()?.let {
            mapFirebaseError(it, fallback = "تعذر التحقق من صلاحية الحساب للمراسلة والنشر")
          }
          if (restrictions?.isDeleted == true) {
            withContext(NonCancellable) { repository.signOut() }
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                isAuthenticated = false,
                isDeletedAccount = true,
                authMessage = "تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن تسجيل الدخول به.",
                authIsError = true,
              )
            }
            return@onSuccess
          }
          val bundle = loadStaffDashboardBundle(isEmailVerified = verified)
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              isAuthenticated = true,
              currentUserId = uid.ifBlank { profile?.resolvedUid },
              currentUser = profile,
              currentUserEmail = repository.currentUserEmail() ?: cleanEmail,
              isEmailVerified = verified,
              isDeletedAccount = false,
              moderationVerificationError = verificationErr,
              isRestricted = restrictions?.isRestricted == true,
              restrictPosting = restrictions?.restrictPosting == true,
              restrictMessaging = restrictions?.restrictMessaging == true,
              userAds = userAds,
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              needsProfileCompletion = profileNeedsCompletion(profile),
              authMessage = if (verified) {
                "تم تسجيل الدخول بنجاح"
              } else {
                "تم تسجيل الدخول. يرجى تأكيد بريدك الإلكتروني عبر الرابط المرسل إليك."
              },
              authIsError = false,
              actionFeedback = userAdsError ?: it.actionFeedback,
            )
          }
          loadUnreadChatCounts()
          loadSupportMessages(silent = true)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = mapFirebaseError(err, fallback = "تعذر تسجيل الدخول"),
              authIsError = true,
            )
          }
        }
    }
  }

  fun signUp(email: String, password: String) {
    if (signupRequestInFlight) return
    val cleanEmail = email.trim()
    when {
      cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
        _uiState.update { it.copy(authMessage = "يرجى إدخال بريد إلكتروني صحيح", authIsError = true) }
        return
      }
      password.length < 6 -> {
        _uiState.update { it.copy(authMessage = "يجب ألا تقل كلمة المرور عن 6 أحرف", authIsError = true) }
        return
      }
    }
    signupRequestInFlight = true
    viewModelScope.launch {
      try {
        _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
        repository
          .signUp(cleanEmail, password)
          .onSuccess { outcome ->
            val msg =
              if (outcome.verificationEmailSent) {
                "تم إنشاء الحساب وإرسال رسالة التحقق إلى $cleanEmail. افتح بريدك واضغط رابط التفعيل."
              } else {
                val warn = mapFirebaseError(outcome.verificationError, fallback = "تعذر إرسال رسالة التحقق حالياً")
                "تم إنشاء الحساب، ولكن $warn. يمكنك إعادة المحاولة من صفحة حسابك."
              }
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                isAuthenticated = true,
                currentUserId = outcome.profile.resolvedUid,
                currentUser = outcome.profile,
                currentUserEmail = cleanEmail,
                userAds = emptyList(),
                isEmailVerified = false,
                needsProfileCompletion = profileNeedsCompletion(outcome.profile),
                authMessage = msg,
                authIsError = !outcome.verificationEmailSent,
                actionFeedback = if (outcome.verificationEmailSent) {
                  "تم إرسال رسالة التحقق إلى بريدك الإلكتروني"
                } else {
                  null
                },
              )
            }
          }
          .onFailure { err ->
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                authMessage = mapFirebaseError(err, fallback = "تعذر إنشاء الحساب"),
                authIsError = true,
              )
            }
          }
      } finally {
        signupRequestInFlight = false
      }
    }
  }

  fun resendEmailVerification() {
    if (_uiState.value.isResendingVerification) return
    viewModelScope.launch {
      _uiState.update { it.copy(isResendingVerification = true) }
      repository
        .resendEmailVerification()
        .onSuccess {
          val email = _uiState.value.currentUserEmail.orEmpty()
          _uiState.update {
            it.copy(
              isResendingVerification = false,
              actionFeedback = if (email.isNotBlank()) {
                "أعدنا إرسال رسالة التحقق إلى $email"
              } else {
                "أعدنا إرسال رسالة التحقق إلى بريدك الإلكتروني"
              },
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isResendingVerification = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر إعادة إرسال رسالة التحقق"),
            )
          }
        }
    }
  }

  fun refreshVerificationStatus() {
    if (_uiState.value.isCheckingVerification) return
    viewModelScope.launch {
      _uiState.update { it.copy(isCheckingVerification = true) }
      repository
        .reloadCurrentUserAndSyncVerification()
        .onSuccess { verified ->
          val bundle = if (verified) {
            loadStaffDashboardBundle(isEmailVerified = true, forceRefreshToken = true)
          } else {
            StaffDashboardBundle()
          }
          _uiState.update { state ->
            state.copy(
              isCheckingVerification = false,
              isEmailVerified = verified,
              currentUser = state.currentUser?.copy(emailVerified = verified),
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              actionFeedback = if (verified) {
                "تم تأكيد بريدك الإلكتروني بنجاح!"
              } else {
                "لم يتم تأكيد البريد الإلكتروني بعد؛ افتح رابط التفعيل في بريدك ثم حاول مجدداً."
              },
            )
          }
          if (bundle.staffPermissions.hasRolePermission(bundle.appRole, StaffPermissionKey.MANAGE_SUPPORT)) {
            loadSupportMessages(silent = true)
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isCheckingVerification = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر تحديث حالة التحقق"),
            )
          }
        }
    }
  }

  fun refreshAdminAccess() {
    if (!_uiState.value.isAuthenticated || _uiState.value.isCheckingStaffRole) return
    viewModelScope.launch {
      _uiState.update { it.copy(isCheckingStaffRole = true, staffRoleError = null) }
      val verified = repository.reloadCurrentUserAndSyncVerification().getOrDefault(_uiState.value.isEmailVerified)
      val bundle = loadStaffDashboardBundle(isEmailVerified = verified, forceRefreshToken = true)
      _uiState.update { state ->
        state.copy(
          isCheckingStaffRole = false,
          isEmailVerified = verified,
          currentUser = state.currentUser?.copy(emailVerified = verified),
          appRole = bundle.appRole,
          staffPermissions = bundle.staffPermissions,
          staffRoleError = bundle.staffRoleError,
          staffMembers = bundle.staffMembers,
          registeredUsers = bundle.registeredUsers,
          registeredUsersError = bundle.registeredUsersError,
        )
      }
      if (bundle.staffPermissions.hasRolePermission(bundle.appRole, StaffPermissionKey.MANAGE_SUPPORT)) {
        loadSupportMessages(silent = true)
      }
    }
  }

  fun onGoogleIdTokenReceived(idToken: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
      repository
        .signInWithGoogleIdToken(idToken)
        .onSuccess { profile ->
          val uid = repository.currentUserId().orEmpty()
          var userAdsError: String? = null
          val userAds =
            if (uid.isNotBlank()) repository.fetchUserAds(uid, profile?.profileId).getOrElse { err ->
              userAdsError = mapFirebaseError(err, fallback = "تعذر جلب إعلاناتك الحالية")
              emptyList()
            }
            else emptyList()
          val verified = repository.isEmailVerified()
          val restrictionsResult = repository.fetchCurrentUserRestrictions()
          val restrictions = restrictionsResult.getOrNull()
          val verificationErr = restrictionsResult.exceptionOrNull()?.let {
            mapFirebaseError(it, fallback = "تعذر التحقق من صلاحية الحساب للمراسلة والنشر")
          }
          if (restrictions?.isDeleted == true) {
            withContext(NonCancellable) { repository.signOut() }
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                isAuthenticated = false,
                isDeletedAccount = true,
                authMessage = "تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن تسجيل الدخول به.",
                authIsError = true,
              )
            }
            return@onSuccess
          }
          val bundle = loadStaffDashboardBundle(isEmailVerified = verified)
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              isAuthenticated = true,
              currentUserId = uid.ifBlank { profile?.resolvedUid },
              currentUser = profile,
              currentUserEmail = repository.currentUserEmail() ?: profile?.email,
              isEmailVerified = verified,
              isDeletedAccount = false,
              moderationVerificationError = verificationErr,
              isRestricted = restrictions?.isRestricted == true,
              restrictPosting = restrictions?.restrictPosting == true,
              restrictMessaging = restrictions?.restrictMessaging == true,
              userAds = userAds,
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              needsProfileCompletion = profileNeedsCompletion(profile),
              authMessage = "تم تسجيل الدخول عبر Google بنجاح",
              authIsError = false,
              actionFeedback = userAdsError ?: it.actionFeedback,
            )
          }
          loadUnreadChatCounts()
          loadSupportMessages(silent = true)
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = mapFirebaseError(error, fallback = "تعذر تسجيل الدخول عبر Google"),
              authIsError = true,
            )
          }
        }
    }
  }

  fun reportGoogleSignInError(message: String) {
    _uiState.update {
      it.copy(
        isLoadingAuth = false,
        authMessage = message,
        authIsError = true,
      )
    }
  }

  fun sendPasswordReset(email: String) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
      _uiState.update {
        it.copy(authMessage = "أدخل بريدك الإلكتروني أولاً لاستعادة كلمة المرور", authIsError = true)
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
      repository
        .sendPasswordReset(cleanEmail)
        .onSuccess {
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = "أرسلنا رابط إعادة تعيين كلمة المرور إلى $cleanEmail. افتح بريدك واتبع التعليمات.",
              authIsError = false,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = mapFirebaseError(error, fallback = "تعذر إرسال رابط استعادة كلمة المرور"),
              authIsError = true,
            )
          }
        }
    }
  }

  fun updatePassword(newPassword: String, onSuccess: () -> Unit) {
    if (newPassword.length < 6) {
      _uiState.update { it.copy(actionFeedback = "يجب ألا تقل كلمة المرور عن 6 أحرف") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true) }
      repository
        .updatePassword(newPassword)
        .onSuccess {
          _uiState.update {
            it.copy(isLoadingAuth = false, actionFeedback = "تم تحديث كلمة المرور بنجاح")
          }
          onSuccess()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر تحديث كلمة المرور"),
            )
          }
        }
    }
  }

  fun saveProfile(fullName: String, phone: String, onSuccess: () -> Unit = {}) {
    val phoneDigits = phone.filter { it.isDigit() }
    if (fullName.trim().length < 2) {
      _uiState.update { it.copy(actionFeedback = "اكتب اسماً صحيحاً من حرفين على الأقل") }
      return
    }
    if (phoneDigits.length !in 7..15) {
      _uiState.update { it.copy(actionFeedback = "أدخل رقم جوال صحيحاً من 7 إلى 15 رقماً") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true) }
      repository
        .saveProfile(fullName, phone)
        .onSuccess { profile ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              currentUser = profile,
              needsProfileCompletion = false,
              actionFeedback = "تم حفظ بيانات الحساب",
            )
          }
          if (_uiState.value.canViewRegisteredUsers) {
            loadRegisteredUsers()
          }
          onSuccess()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر حفظ بيانات الحساب"),
            )
          }
        }
    }
  }

  fun loadRegisteredUsers() {
    if (!_uiState.value.canViewRegisteredUsers) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingRegisteredUsers = true, registeredUsersError = null) }
      repository.fetchRegisteredUsers()
        .onSuccess { users ->
          _uiState.update {
            it.copy(
              registeredUsers = users,
              isLoadingRegisteredUsers = false,
              registeredUsersError = null,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingRegisteredUsers = false,
              registeredUsersError = error.message ?: "تعذر تحميل قائمة المستخدمين",
            )
          }
        }
    }
  }

  fun clearUserManagementFeedback() {
    _uiState.update { it.copy(userManagementFeedback = null) }
  }

  fun assignUserRole(email: String, role: String?) {
    if (!_uiState.value.canManageUserRoles) return
    if (!role.isNullOrBlank() && role !in setOf("supervisor", "monitor", "assistant")) return
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank() || cleanEmail == "harib1store@gmail.com") return
    viewModelScope.launch {
      _uiState.update { it.copy(isManagingUser = true, userManagementFeedback = null) }
      val result =
        if (role.isNullOrBlank()) repository.removeStaffMember(cleanEmail)
        else repository.saveStaffMember(cleanEmail, role)
      result
        .onSuccess {
          val usersResult = repository.fetchRegisteredUsers()
          val membersResult = repository.fetchStaffMembers()
          val users = usersResult.getOrElse { _uiState.value.registeredUsers }
          val members = membersResult.getOrElse { _uiState.value.staffMembers }
          val syncErr = usersResult.exceptionOrNull()?.message ?: membersResult.exceptionOrNull()?.message
          val roleLabel = when (role) {
            "supervisor" -> "مشرف"
            "monitor" -> "مراقب"
            "assistant" -> "مساعد"
            else -> "مستخدم عادي"
          }
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = users,
              staffMembers = members,
              registeredUsersError = syncErr,
              userManagementFeedback = syncErr ?: "تم تحديث الصلاحية إلى: $roleLabel",
              actionFeedback = syncErr ?: "تم تحديث صلاحية المستخدم إلى $roleLabel",
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر تحديث صلاحية المستخدم",
            )
          }
        }
    }
  }

  fun setUserVerifiedBadge(profileId: String, verified: Boolean) {
    if (!_uiState.value.canManageUserVerifiedBadge) return
    viewModelScope.launch {
      _uiState.update { state ->
        val updated = state.registeredUsers.map { u ->
          if (u.id == profileId || u.firebaseUid == profileId) {
            u.copy(verifiedBadge = verified)
          } else u
        }
        state.copy(
          isManagingUser = true,
          userManagementFeedback = null,
          registeredUsers = updated,
        )
      }
      repository.setUserVerifiedBadge(profileId, verified)
        .onSuccess {
          val usersResult = repository.fetchRegisteredUsers()
          val users = usersResult.getOrElse { _uiState.value.registeredUsers }
          val merged = users.map { u ->
            if (u.id == profileId || u.firebaseUid == profileId) {
              u.copy(verifiedBadge = verified)
            } else u
          }
          val syncErr = usersResult.exceptionOrNull()?.message
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = merged,
              registeredUsersError = syncErr,
              userManagementFeedback = syncErr ?: if (verified) "تم منح شارة التوثيق الزرقاء للمستخدم بنجاح" else "تم إزالة شارة التوثيق من المستخدم",
              actionFeedback = syncErr ?: if (verified) "تم توثيق حساب المستخدم بنجاح" else "تم إزالة التوثيق من الحساب",
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر تحديث شارة التوثيق",
            )
          }
        }
    }
  }

  fun updateUserRestrictions(
    firebaseUid: String,
    profileId: String,
    isRestricted: Boolean,
    restrictPosting: Boolean,
    restrictMessaging: Boolean,
  ) {
    if (!_uiState.value.canManageUserRestrictions) return
    viewModelScope.launch {
      _uiState.update { it.copy(isManagingUser = true, userManagementFeedback = null) }
      repository.updateUserRestrictions(
        firebaseUid = firebaseUid,
        profileId = profileId,
        isRestricted = isRestricted,
        restrictPosting = restrictPosting,
        restrictMessaging = restrictMessaging,
      )
        .onSuccess {
          val usersResult = repository.fetchRegisteredUsers()
          val users = usersResult.getOrElse { _uiState.value.registeredUsers }
          val syncErr = usersResult.exceptionOrNull()?.message
          val ownUpdated = firebaseUid.isNotBlank() && firebaseUid == _uiState.value.currentUserId
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = users,
              registeredUsersError = syncErr,
              isRestricted = if (ownUpdated) isRestricted else it.isRestricted,
              restrictPosting = if (ownUpdated) restrictPosting else it.restrictPosting,
              restrictMessaging = if (ownUpdated) restrictMessaging else it.restrictMessaging,
              userManagementFeedback = syncErr ?: "تم حفظ إعدادات التقييد والمنع بنجاح",
              actionFeedback = syncErr ?: "تم تحديث قيود المستخدم",
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر تحديث حالة التقييد",
            )
          }
        }
    }
  }

  fun deleteUserAccount(
    firebaseUid: String,
    profileId: String,
    email: String,
    onDeleted: () -> Unit,
  ) {
    if (!_uiState.value.canDeleteUsers) return
    viewModelScope.launch {
      _uiState.update { it.copy(isManagingUser = true, userManagementFeedback = null) }
      repository.deleteRegisteredUser(firebaseUid = firebaseUid, profileId = profileId, email = email)
        .onSuccess { outcome ->
          val usersResult = repository.fetchRegisteredUsers()
          val users = usersResult.getOrElse {
            _uiState.value.registeredUsers.filterNot {
              (profileId.isNotBlank() && it.id == profileId) ||
                (firebaseUid.isNotBlank() && it.firebaseUid == firebaseUid)
            }
          }
          val msg = if (outcome.firebaseAuthDeleted) {
            "تم حذف حساب الدخول من Firebase وتعطيل الحساب، مع الحفاظ على بياناته وإعلاناته وصوره ورسائله في Supabase."
          } else {
            val reasonSuffix = outcome.fallbackReason?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "تم تقييد الحساب في Supabase مع الحفاظ على بياناته وإعلاناته وصوره ورسائله$reasonSuffix"
          }
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = users,
              registeredUsersError = usersResult.exceptionOrNull()?.message,
              userManagementFeedback = msg,
              actionFeedback = msg,
            )
          }
          loadAds(_uiState.value.selectedCategory)
          onDeleted()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر حذف المستخدم",
            )
          }
        }
    }
  }

  fun refreshStaffMembers() {
    if (!_uiState.value.isAdmin && !_uiState.value.canManageUserRoles) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingStaff = true, actionFeedback = null) }
      repository.fetchStaffMembers()
        .onSuccess { members -> _uiState.update { it.copy(staffMembers = members, isLoadingStaff = false) } }
        .onFailure { error -> _uiState.update { it.copy(isLoadingStaff = false, actionFeedback = error.message ?: "تعذر تحميل قائمة المشرفين") } }
    }
  }

  fun saveStaffMember(email: String, role: String) {
    assignUserRole(email, role)
  }

  fun removeStaffMember(email: String) {
    assignUserRole(email, null)
  }

  private fun profileNeedsCompletion(profile: UserProfile?): Boolean =
    profile == null ||
      profile.fullName.isBlank() ||
      profile.fullName.trim() == "مستخدم" ||
      profile.phone.filter { it.isDigit() }.length !in 7..15

  fun signOut() {
    viewModelScope.launch {
      withContext(NonCancellable) {
        repository.signOut()
      }
      _uiState.update {
        it.copy(
          isAuthenticated = false,
          currentUserId = null,
          currentUser = null,
          currentUserEmail = null,
          appRole = null,
          staffRoleError = null,
          isCheckingStaffRole = false,
          staffMembers = emptyList(),
          isLoadingStaff = false,
          isSavingStaffPermissions = false,
          staffPermissionsFeedback = null,
          registeredUsers = emptyList(),
          isLoadingRegisteredUsers = false,
          registeredUsersError = null,
          isManagingUser = false,
          userManagementFeedback = null,
          isDeletedAccount = false,
          moderationVerificationError = null,
          isRestricted = false,
          restrictPosting = false,
          restrictMessaging = false,
          isEmailVerified = false,
          userAds = emptyList(),
          unreadChatCounts = emptyMap(),
          chatMessages = emptyList(),
          supportMessages = emptyList(),
          isLoadingSupportMessages = false,
          supportMessagesError = null,
          needsProfileCompletion = false,
          authMessage = null,
          actionFeedback = "تم تسجيل الخروج",
        )
      }
    }
  }

  fun publishAd(
    title: String,
    priceText: String,
    category: StoreCategory,
    whatsappNumber: String,
    imageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String,
  ) {
    val parsedPrice = priceText.trim().replace(",", ".").toDoubleOrNull()
    val sellerName = _uiState.value.currentUser?.fullName?.trim().orEmpty()
    when {
      !_uiState.value.isAuthenticated -> {
        _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً") }
        return
      }
      _uiState.value.isRestricted || _uiState.value.restrictPosting -> {
        _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة") }
        return
      }
      sellerName.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "أكمل اسم حسابك أولاً قبل نشر الإعلان") }
        return
      }
      title.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "يرجى كتابة اسم الصنف") }
        return
      }
      parsedPrice == null || parsedPrice < 0 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال سعر صحيح") }
        return
      }
      imageFiles.isEmpty() || imageFiles.size > 4 -> {
        _uiState.update { it.copy(actionFeedback = "اختر من صورة واحدة إلى أربع صور") }
        return
      }
      contactMethod == "whatsapp" && whatsappNumber.filter { it.isDigit() }.length < 8 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال رقم واتساب صحيح") }
        return
      }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isPublishingAd = true, adPublishSuccess = false) }
      repository
        .createAd(
          title = title,
          price = parsedPrice,
          category = category,
          sellerName = sellerName,
          whatsappNumber = whatsappNumber,
          imageFiles = imageFiles,
          size = size,
          color = color,
          contactMethod = contactMethod,
          description = description,
        )
        .onSuccess { newAd ->
          _uiState.update { state ->
            val all =
              if (state.selectedCategory == StoreCategory.ALL ||
                state.selectedCategory.title == newAd.category
              ) {
                listOf(newAd) + state.ads
              } else {
                state.ads
              }
            state.copy(
              isPublishingAd = false,
              adPublishSuccess = true,
              ads = all,
              userAds = listOf(newAd) + state.userAds,
              actionFeedback = "تم نشر إعلانك بنجاح",
            )
          }
          loadAds(_uiState.value.selectedCategory)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isPublishingAd = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر نشر الإعلان"),
            )
          }
        }
    }
  }

  fun updateAd(
    adId: String,
    title: String,
    priceText: String,
    category: StoreCategory,
    whatsappNumber: String,
    keptImageUrls: List<String>,
    newImageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String,
  ) {
    val state = _uiState.value
    val targetAd = (state.userAds + state.ads + state.selectedSellerAds).firstOrNull { it.id == adId }
    val parsedPrice = priceText.trim().replace(",", ".").toDoubleOrNull()
    val sellerName = state.currentUser?.fullName?.trim().orEmpty()
    val totalImages = keptImageUrls.size + newImageFiles.size
    when {
      !state.isAuthenticated -> {
        _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً") }
        return
      }
      state.isDeletedAccount -> {
        _uiState.update { it.copy(actionFeedback = "تم حذف هذا الحساب نهائياً من قبل الإدارة") }
        return
      }
      state.isRestricted || state.restrictPosting -> {
        _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من تعديل الإعلانات من قبل الإدارة") }
        return
      }
      adId.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "معرف الإعلان غير صالح") }
        return
      }
      targetAd != null && !state.isAdOwner(targetAd) -> {
        _uiState.update { it.copy(actionFeedback = "لا تملك صلاحية تعديل هذا الإعلان") }
        return
      }
      sellerName.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "أكمل اسم حسابك أولاً قبل تعديل الإعلان") }
        return
      }
      title.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "يرجى كتابة اسم الصنف") }
        return
      }
      parsedPrice == null || parsedPrice < 0 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال سعر صحيح") }
        return
      }
      totalImages !in 1..4 -> {
        _uiState.update { it.copy(actionFeedback = "يجب أن يحتوي الإعلان على صورة واحدة إلى أربع صور") }
        return
      }
      contactMethod == "whatsapp" && whatsappNumber.filter { it.isDigit() }.length < 8 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال رقم واتساب صحيح") }
        return
      }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isPublishingAd = true, adPublishSuccess = false) }
      repository
        .updateAd(
          adId = adId,
          title = title,
          price = parsedPrice,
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
        .onSuccess { updatedAd ->
          _uiState.update { current ->
            val matchesSelectedCategory =
              current.selectedCategory == StoreCategory.ALL ||
                current.selectedCategory.title == updatedAd.category
            val updatedHomeAds =
              if (matchesSelectedCategory) {
                if (current.ads.any { it.id == updatedAd.id }) {
                  current.ads.map { if (it.id == updatedAd.id) updatedAd else it }
                } else {
                  listOf(updatedAd) + current.ads
                }
              } else {
                current.ads.filterNot { it.id == updatedAd.id }
              }
            val updatedUserAds =
              if (current.userAds.any { it.id == updatedAd.id }) {
                current.userAds.map { if (it.id == updatedAd.id) updatedAd else it }
              } else {
                listOf(updatedAd) + current.userAds
              }
            current.copy(
              isPublishingAd = false,
              adPublishSuccess = true,
              ads = updatedHomeAds,
              userAds = updatedUserAds,
              selectedSellerAds = current.selectedSellerAds.map { if (it.id == updatedAd.id) updatedAd else it },
              actionFeedback = "تم تحديث الإعلان بنجاح",
            )
          }
          loadAds(_uiState.value.selectedCategory)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isPublishingAd = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر تحديث الإعلان"),
            )
          }
        }
    }
  }

  fun loadUnreadChatCounts() {
    if (!_uiState.value.isAuthenticated) return
    viewModelScope.launch {
      repository.fetchUnreadChatCounts().onSuccess { counts ->
        _uiState.update { it.copy(unreadChatCounts = counts) }
      }
    }
  }

  fun markChatMessagesRead(adId: String, otherUserId: String) {
    viewModelScope.launch {
      repository
        .markChatMessagesRead(adId, otherUserId)
        .onSuccess { loadUnreadChatCounts() }
        .onFailure { err ->
          _uiState.update {
            it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر تحديث حالة القراءة"))
          }
        }
    }
  }

  fun loadChatMessages(adId: String) {
    viewModelScope.launch {
      repository
        .fetchChatMessages(adId)
        .onSuccess { messages ->
          _uiState.update { it.copy(chatMessages = messages) }
          loadUnreadChatCounts()
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر تحميل المحادثة"))
          }
        }
    }
  }

  fun sendChatMessage(adId: String, recipientId: String, body: String) {
    if (body.isBlank()) return
    val state = _uiState.value
    when {
      state.isDeletedAccount -> {
        _uiState.update { it.copy(actionFeedback = "تم حذف هذا الحساب نهائياً من قبل الإدارة") }
        return
      }
      state.isRestricted || state.restrictMessaging -> {
        _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من المراسلة من قبل الإدارة") }
        return
      }
      state.currentUser == null -> {
        _uiState.update { it.copy(actionFeedback = "ملف حسابك غير مكتمل؛ أعد تسجيل الدخول أو أكمل ملفك للمراسلة") }
        return
      }
      !state.moderationVerificationError.isNullOrBlank() -> {
        _uiState.update { it.copy(actionFeedback = state.moderationVerificationError) }
        return
      }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSendingChat = true) }
      val senderName = _uiState.value.currentUser?.fullName.orEmpty()
      repository
        .sendChatMessage(adId, recipientId, body, senderName)
        .onSuccess {
          _uiState.update { it.copy(isSendingChat = false) }
          loadChatMessages(adId)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSendingChat = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر إرسال الرسالة"),
            )
          }
        }
    }
  }

  fun deleteAd(adId: String) {
    val state = _uiState.value
    val targetAd = (state.userAds + state.ads + state.selectedSellerAds).firstOrNull { it.id == adId }
    when {
      !state.isAuthenticated -> {
        _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً") }
        return
      }
      state.isDeletedAccount -> {
        _uiState.update { it.copy(actionFeedback = "تم حذف هذا الحساب نهائياً من قبل الإدارة") }
        return
      }
      adId.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "معرف الإعلان غير صالح") }
        return
      }
      targetAd != null && !state.canDeleteAd(targetAd) -> {
        _uiState.update { it.copy(actionFeedback = "لا تملك صلاحية حذف هذا الإعلان") }
        return
      }
    }
    viewModelScope.launch {
      repository
        .deleteAd(adId)
        .onSuccess {
          _uiState.update { state ->
            state.copy(
              ads = state.ads.filterNot { it.id == adId },
              userAds = state.userAds.filterNot { it.id == adId },
              selectedSellerAds = state.selectedSellerAds.filterNot { it.id == adId },
              actionFeedback = "تم حذف الإعلان",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر حذف الإعلان"))
          }
        }
    }
  }

  fun sendContactMessage(senderName: String, contactInfo: String, message: String) {
    if (senderName.isBlank() || contactInfo.isBlank() || message.isBlank()) {
      _uiState.update { it.copy(actionFeedback = "يرجى تعبئة جميع الحقول") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSendingMessage = true, contactSendSuccess = false) }
      repository
        .sendContactMessage(senderName, contactInfo, message)
        .onSuccess {
          val wasAuthenticated = _uiState.value.isAuthenticated
          _uiState.update {
            it.copy(
              isSendingMessage = false,
              contactSendSuccess = true,
              actionFeedback = if (wasAuthenticated) null else "تم إرسال رسالتك بنجاح، سنتواصل معك قريباً",
            )
          }
          loadSupportMessages(silent = true)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSendingMessage = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر إرسال الرسالة"),
            )
          }
        }
    }
  }

  fun loadSupportMessages(silent: Boolean = false) {
    if (!_uiState.value.isAuthenticated) return
    val isSupportStaff = _uiState.value.canManageSupportInbox
    viewModelScope.launch {
      if (!silent) {
        _uiState.update { it.copy(isLoadingSupportMessages = true, supportMessagesError = null) }
      }
      repository.fetchSupportMessages(isAdmin = isSupportStaff)
        .onSuccess { msgs ->
          _uiState.update {
            it.copy(
              supportMessages = msgs,
              isLoadingSupportMessages = false,
              supportMessagesError = null,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingSupportMessages = false,
              supportMessagesError = if (silent) it.supportMessagesError else (err.message ?: "تعذر تحميل رسائل الدعم"),
            )
          }
        }
    }
  }

  fun markSupportMessageRead(messageId: String) {
    markSupportMessagesRead(listOf(messageId))
  }

  fun markSupportMessagesRead(messageIds: List<String>) {
    if (!_uiState.value.canManageSupportInbox) return
    val targetIds = messageIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    if (targetIds.isEmpty()) return
    val hasUnread = _uiState.value.supportMessages.any { it.id in targetIds && !it.isRead }
    if (!hasUnread) return
    _uiState.update { state ->
      state.copy(
        supportMessages = state.supportMessages.map {
          if (it.id in targetIds) it.copy(isRead = true) else it
        }
      )
    }
    viewModelScope.launch {
      repository.markSupportMessagesRead(targetIds.toList())
        .onFailure { err ->
          _uiState.update { it.copy(actionFeedback = err.message ?: "تعذر تحديث حالة الرسائل") }
        }
    }
  }

  fun markAllSupportMessagesRead() {
    if (!_uiState.value.canManageSupportInbox) return
    _uiState.update { state ->
      state.copy(supportMessages = state.supportMessages.map { it.copy(isRead = true) })
    }
    viewModelScope.launch {
      repository.markAllSupportMessagesRead()
        .onSuccess {
          _uiState.update { it.copy(actionFeedback = "تم تحديد جميع رسائل الدعم كمقروءة") }
        }
        .onFailure { err ->
          _uiState.update { it.copy(actionFeedback = err.message ?: "تعذر تحديث الرسائل") }
        }
    }
  }

  fun replySupportMessage(messageId: String, reply: String) {
    if (!_uiState.value.canManageSupportInbox || reply.isBlank()) return
    val cleanReply = reply.trim()
    viewModelScope.launch {
      repository.replySupportMessage(messageId, cleanReply)
        .onSuccess {
          _uiState.update { state ->
            state.copy(
              supportMessages = state.supportMessages.map {
                if (it.id == messageId) it.copy(isRead = true, adminReply = cleanReply) else it
              },
              actionFeedback = "تم حفظ الرد وإعلام المستخدم",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(actionFeedback = err.message ?: "تعذر إرسال الرد") }
        }
    }
  }

  fun sendAdminSupportThreadReply(threadMessages: List<SupportMessageModel>, reply: String) {
    if (!_uiState.value.canManageSupportInbox || reply.isBlank() || threadMessages.isEmpty()) return
    val cleanReply = reply.trim()
    val targetMessage =
      threadMessages
        .filter { it.adminReply.isNullOrBlank() }
        .maxByOrNull { SupportChatCodec.parseInstantMillis(it.createdAt) }
        ?: threadMessages.maxByOrNull { SupportChatCodec.parseInstantMillis(it.createdAt) }
        ?: return
    val remainingUnreadIds = threadMessages.filter { !it.isRead && it.id != targetMessage.id }.map { it.id }

    viewModelScope.launch {
      _uiState.update { it.copy(isSendingMessage = true) }
      repository.replySupportThreadMessage(targetMessage, cleanReply)
        .onSuccess { (encodedReply, repliedAtIso) ->
          if (remainingUnreadIds.isNotEmpty()) {
            repository.markSupportMessagesRead(remainingUnreadIds)
          }
          val markedSet = (remainingUnreadIds + targetMessage.id).toSet()
          _uiState.update { state ->
            state.copy(
              isSendingMessage = false,
              supportMessages = state.supportMessages.map { msg ->
                when {
                  msg.id == targetMessage.id -> msg.copy(
                    isRead = true,
                    adminReply = encodedReply,
                    repliedAt = repliedAtIso,
                  )
                  msg.id in markedSet -> msg.copy(isRead = true)
                  else -> msg
                }
              },
            )
          }
          loadSupportMessages(silent = true)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSendingMessage = false,
              actionFeedback = err.message ?: "تعذر إرسال الرد",
            )
          }
        }
    }
  }

  fun deleteSupportMessage(messageId: String) {
    if (!_uiState.value.canManageSupportInbox) return
    viewModelScope.launch {
      repository.deleteSupportMessage(messageId)
        .onSuccess {
          _uiState.update { state ->
            state.copy(
              supportMessages = state.supportMessages.filterNot { it.id == messageId },
              actionFeedback = "تم حذف رسالة الدعم",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(actionFeedback = err.message ?: "تعذر حذف الرسالة") }
        }
    }
  }

  fun consumePublishSuccess() {
    _uiState.update { it.copy(adPublishSuccess = false) }
  }

  fun consumeContactSuccess() {
    _uiState.update { it.copy(contactSendSuccess = false) }
  }

  fun clearActionFeedback() {
    _uiState.update { it.copy(actionFeedback = null) }
  }

  fun clearAuthMessage() {
    _uiState.update { it.copy(authMessage = null) }
  }

  private fun mapFirebaseError(error: Throwable?, fallback: String): String {
    if (error == null) return fallback
    if (error is FirebaseNetworkException) {
      return "تعذر الاتصال بالشبكة. تحقق من اتصال الإنترنت وحاول مجدداً."
    }
    if (error is FirebaseAuthException) {
      return when (error.errorCode) {
        "ERROR_EMAIL_ALREADY_IN_USE" ->
          "هذا البريد الإلكتروني مسجل مسبقاً. يمكنك تسجيل الدخول أو استعادة كلمة المرور."
        "ERROR_INVALID_EMAIL" ->
          "صيغة البريد الإلكتروني غير صحيحة؛ أدخل بريداً صالحاً."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
          "البريد الإلكتروني أو كلمة المرور غير صحيحة."
        "ERROR_USER_NOT_FOUND" ->
          "لا يوجد حساب مسجل بهذا البريد الإلكتروني."
        "ERROR_USER_DISABLED" ->
          "تم تعطيل هذا الحساب؛ يرجى التواصل مع إدارة المتجر."
        "ERROR_WEAK_PASSWORD" ->
          "كلمة المرور ضعيفة جداً؛ استخدم 6 أحرف على الأقل."
        "ERROR_TOO_MANY_REQUESTS" ->
          "تم إرسال طلبات كثيرة خلال وقت قصير. انتظر قليلاً ثم أعد المحاولة."
        "ERROR_REQUIRES_RECENT_LOGIN" ->
          "لأسباب أمنية، يرجى تسجيل الخروج وإعادة تسجيل الدخول ثم تغيير كلمة المرور."
        "ERROR_OPERATION_NOT_ALLOWED" ->
          "طريقة المصادقة هذه غير مفعلة حالياً في Firebase Console للمشروع."
        "ERROR_NETWORK_REQUEST_FAILED" ->
          "انقطع الاتصال بالشبكة؛ تحقق من الإنترنت وحاول مرة أخرى."
        else -> error.localizedMessage ?: fallback
      }
    }
    val raw = error.localizedMessage ?: return fallback
    val lower = raw.lowercase()
    return when {
      "network error" in lower || "unable to resolve host" in lower ->
        "تعذر الاتصال بالشبكة. تحقق من اتصال الإنترنت وحاول مجدداً."
      "too-many-requests" in lower ->
        "تم إرسال طلبات كثيرة خلال وقت قصير. انتظر قليلاً ثم أعد المحاولة."
      else -> raw
    }
  }
}


