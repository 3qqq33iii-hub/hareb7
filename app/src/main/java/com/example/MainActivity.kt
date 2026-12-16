package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AdModel
import com.example.data.model.ManagedUserTarget
import com.example.data.repository.StoreRepository
import com.example.ui.screens.AddAdScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ContactScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PasswordUpdateDialog
import com.example.ui.screens.ProfileCompletionDialog
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SellerAdsScreen
import com.example.ui.screens.StatusesScreen
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreViewModel
import kotlinx.coroutines.launch

private enum class AppTab {
  HOME,
  STATUSES,
  CONTACT,
  PROFILE,
}

private data class SellerAdsTarget(
  val userId: String,
  val sellerName: String,
  val profileId: String? = null,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          MatjarHaribApp()
        }
      }
    }
  }
}

@Composable
private fun MatjarHaribApp(
  viewModel: StoreViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        StoreViewModel(StoreRepository(app))
      }
    }
  ),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
  var isAddingAd by rememberSaveable { mutableStateOf(false) }
  var editingAdId by rememberSaveable { mutableStateOf<String?>(null) }
  var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }
  var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
  var chatAd by remember { mutableStateOf<AdModel?>(null) }
  var selectedSeller by remember { mutableStateOf<SellerAdsTarget?>(null) }
  var pendingManagedUserTarget by remember { mutableStateOf<ManagedUserTarget?>(null) }
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val editingAd = remember(
    editingAdId,
    uiState.isAuthenticated,
    uiState.isDeletedAccount,
    uiState.currentUserId,
    uiState.currentProfileId,
    uiState.userAds,
    uiState.ads,
    uiState.selectedSellerAds,
  ) {
    if (!uiState.isAuthenticated || uiState.isDeletedAccount) {
      null
    } else {
      editingAdId?.let { id ->
        (uiState.userAds + uiState.ads + uiState.selectedSellerAds)
          .firstOrNull { it.id == id && uiState.isAdOwner(it) }
      }
    }
  }
  val isComposerOpen = isAddingAd || editingAd != null

  LaunchedEffect(uiState.isAuthenticated, uiState.isDeletedAccount, editingAdId, editingAd) {
    if (!uiState.isAuthenticated || uiState.isDeletedAccount) {
      isAddingAd = false
      editingAdId = null
    } else if (editingAdId != null && editingAd == null) {
      editingAdId = null
    }
  }

  val startEditingAd: (AdModel) -> Unit = { ad ->
    if (!uiState.isAuthenticated) {
      currentTab = AppTab.PROFILE
      scope.launch {
        snackbarHostState.showSnackbar("سجّل الدخول أولاً لتعديل الإعلان")
      }
    } else if (uiState.isDeletedAccount) {
      scope.launch {
        snackbarHostState.showSnackbar("تم حذف هذا الحساب نهائياً من قبل الإدارة")
      }
    } else if (!uiState.isAdOwner(ad)) {
      scope.launch {
        snackbarHostState.showSnackbar("لا تملك صلاحية تعديل هذا الإعلان")
      }
    } else if (uiState.isRestricted || uiState.restrictPosting) {
      scope.launch {
        snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من تعديل الإعلانات من قبل الإدارة")
      }
    } else {
      editingAdId = ad.id
    }
  }

  LaunchedEffect(uiState.actionFeedback) {
    val msg = uiState.actionFeedback
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearActionFeedback()
    }
  }

  if (!isComposerOpen && chatAd == null && selectedSeller != null) {
    BackHandler { selectedSeller = null }
  } else if (!isComposerOpen && chatAd == null && currentTab != AppTab.HOME) {
    BackHandler { currentTab = AppTab.HOME }
  }

  Scaffold(
    containerColor = SandGoldBackground,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      if (!isComposerOpen && chatAd == null && selectedSeller == null) {
        MatjarBottomNavigationBar(
          currentTab = currentTab,
          isAdmin = uiState.canManageSupportInbox,
          unreadSupportCount = uiState.unreadSupportCount,
          onSelectTab = { tab ->
            currentTab = tab
            if (tab == AppTab.STATUSES) {
              viewModel.loadStatuses()
            } else if (tab == AppTab.CONTACT) {
              viewModel.loadSupportMessages()
              if (uiState.canViewRegisteredUsers) {
                viewModel.loadRegisteredUsers()
              }
            }
          },
        )
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (isComposerOpen) {
        val wasEditing = editingAd != null
        AddAdScreen(
          uiState = uiState,
          editingAd = editingAd,
          onBack = {
            isAddingAd = false
            editingAdId = null
          },
          onPublishAd = viewModel::publishAd,
          onUpdateAd = viewModel::updateAd,
          onPublishSuccessConsumed = {
            viewModel.consumePublishSuccess()
            if (!wasEditing) {
              currentTab = AppTab.HOME
            }
          },
        )
      } else if (selectedSeller != null) {
        val seller = selectedSeller!!
        SellerAdsScreen(
          sellerName = seller.sellerName,
          ads = uiState.selectedSellerAds,
          isLoading = uiState.isLoadingSellerAds,
          errorMessage = uiState.sellerAdsError,
          onBack = { selectedSeller = null },
          onRefresh = { viewModel.loadSellerAds(seller.userId, seller.profileId) },
          displaySettings = uiState.appDisplaySettings,
          isAuthenticated = uiState.isAuthenticated && !uiState.isDeletedAccount,
          currentUserId = uiState.currentUserId ?: uiState.currentUser?.resolvedUid,
          currentProfileId = uiState.currentProfileId,
          isAdmin = uiState.canDeleteAnyAd,
          onEditAd = startEditingAd,
          onDeleteAd = viewModel::deleteAd,
        )
      } else if (chatAd != null) {
        val selectedAd = chatAd!!
        ChatScreen(
          ad = selectedAd,
          uiState = uiState,
          onBack = { chatAd = null },
          onRefresh = { viewModel.loadChatMessages(selectedAd.id) },
          onOpenConversation = { participantId ->
            viewModel.markChatMessagesRead(selectedAd.id, participantId)
          },
          onSend = viewModel::sendChatMessage,
        )
      } else {
        when (currentTab) {
          AppTab.HOME ->
            HomeScreen(
              uiState = uiState,
              onSellerClick = { userId, sellerName ->
                selectedSeller = SellerAdsTarget(userId = userId, sellerName = sellerName)
                viewModel.loadSellerAds(userId)
              },
              onSelectCategory = viewModel::selectCategory,
              onRefresh = viewModel::refreshHome,
              onCreateAdClick = {
                if (!uiState.isAuthenticated) {
                  currentTab = AppTab.PROFILE
                  scope.launch {
                    snackbarHostState.showSnackbar("سجّل الدخول أولاً لإنشاء إعلان")
                  }
                } else if (uiState.isRestricted || uiState.restrictPosting) {
                  scope.launch {
                    snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة")
                  }
                } else {
                  editingAdId = null
                  isAddingAd = true
                }
              },
              onChatClick = { ad ->
                if (!uiState.isAuthenticated) {
                  currentTab = AppTab.PROFILE
                  scope.launch {
                    snackbarHostState.showSnackbar("سجّل الدخول لاستخدام الدردشة الخاصة")
                  }
                } else if (uiState.isDeletedAccount) {
                  scope.launch {
                    snackbarHostState.showSnackbar("تم حذف هذا الحساب نهائياً من قبل الإدارة")
                  }
                } else if (uiState.isRestricted || uiState.restrictMessaging) {
                  scope.launch {
                    snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من المراسلة من قبل الإدارة")
                  }
                } else if (!uiState.moderationVerificationError.isNullOrBlank()) {
                  scope.launch {
                    snackbarHostState.showSnackbar(uiState.moderationVerificationError!!)
                  }
                } else {
                  chatAd = ad
                  viewModel.loadChatMessages(ad.id)
                }
              },
              unreadChatCounts = uiState.unreadChatCounts,
              isAuthenticated = uiState.isAuthenticated,
              onLoginClick = { currentTab = AppTab.PROFILE },
              onEditAd = startEditingAd,
              onDeleteAd = viewModel::deleteAd,
            )
          AppTab.STATUSES ->
            StatusesScreen(
              uiState = uiState,
              onRefresh = viewModel::loadStatuses,
              onPublishStatus = viewModel::publishStatus,
              onDeleteStatus = viewModel::deleteStatus,
              onViewStatus = viewModel::markStatusViewed,
              onRequireLogin = {
                currentTab = AppTab.PROFILE
                scope.launch {
                  snackbarHostState.showSnackbar("سجّل الدخول أولاً لنشر حالة")
                }
              },
            )
          AppTab.CONTACT ->
            ContactScreen(
              uiState = uiState,
              onSendMessage = viewModel::sendContactMessage,
              onContactSuccessConsumed = viewModel::consumeContactSuccess,
              onRefreshSupportMessages = { viewModel.loadSupportMessages(silent = false) },
              onAutoRefreshSupportMessages = { viewModel.loadSupportMessages(silent = true) },
              onMarkSupportMessageRead = viewModel::markSupportMessageRead,
              onMarkSupportMessagesRead = viewModel::markSupportMessagesRead,
              onMarkAllSupportMessagesRead = viewModel::markAllSupportMessagesRead,
              onReplySupportMessage = viewModel::replySupportMessage,
              onReplySupportThread = viewModel::sendAdminSupportThreadReply,
              onDeleteSupportMessage = viewModel::deleteSupportMessage,
              onRefreshRegisteredUsers = viewModel::loadRegisteredUsers,
              onOpenUserInUsersList = { target ->
                if (uiState.canViewRegisteredUsers) {
                  viewModel.loadRegisteredUsers()
                  pendingManagedUserTarget = target
                  currentTab = AppTab.PROFILE
                } else {
                  scope.launch {
                    snackbarHostState.showSnackbar("لا تملك صلاحية عرض قائمة المستخدمين")
                  }
                }
              },
            )
          AppTab.PROFILE ->
            ProfileScreen(
              uiState = uiState,
              onSignIn = viewModel::signIn,
              onSignUp = viewModel::signUp,
              onForgotPassword = viewModel::sendPasswordReset,
              onGoogleIdTokenReceived = viewModel::onGoogleIdTokenReceived,
              onGoogleAuthError = viewModel::reportGoogleSignInError,
              onResendVerification = viewModel::resendEmailVerification,
              onRefreshVerification = viewModel::refreshVerificationStatus,
              onEditProfileClick = { showEditProfileDialog = true },
              onChangePasswordClick = { showPasswordDialog = true },
              onSignOut = viewModel::signOut,
              onAddAdClick = {
                if (uiState.isRestricted || uiState.restrictPosting) {
                  scope.launch {
                    snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة")
                  }
                } else {
                  editingAdId = null
                  isAddingAd = true
                }
              },
              onEditAd = startEditingAd,
              onDeleteAd = viewModel::deleteAd,
              onClearAuthMessage = viewModel::clearAuthMessage,
              onSaveStaffMember = viewModel::saveStaffMember,
              onRemoveStaffMember = viewModel::removeStaffMember,
              onRefreshStaffMembers = viewModel::refreshStaffMembers,
              registeredUsers = uiState.registeredUsers,
              isLoadingRegisteredUsers = uiState.isLoadingRegisteredUsers,
              registeredUsersError = uiState.registeredUsersError,
              onRefreshRegisteredUsers = viewModel::loadRegisteredUsers,
              onAssignUserRole = viewModel::assignUserRole,
              onUpdateUserRestrictions = viewModel::updateUserRestrictions,
              onDeleteUser = viewModel::deleteUserAccount,
              onClearUserManagementFeedback = viewModel::clearUserManagementFeedback,
              onSetUserVerifiedBadge = viewModel::setUserVerifiedBadge,
              categoryFrameSettings = uiState.categoryFrameSettings,
              isSavingCategoryFrame = uiState.isSavingCategoryFrame,
              categoryFrameFeedback = uiState.categoryFrameFeedback,
              onSaveCategoryFrame = viewModel::saveCategoryFrame,
              onResetCategoryFrame = viewModel::resetCategoryFrame,
              displaySettings = uiState.appDisplaySettings,
              isSavingDisplaySettings = uiState.isSavingDisplaySettings,
              displaySettingsFeedback = uiState.displaySettingsFeedback,
              onSaveDisplaySettings = viewModel::saveAppDisplaySettings,
              onSaveHeaderBackground = viewModel::saveHeaderBackground,
              onSaveStaffPermissions = viewModel::saveStaffPermissionsConfig,
              onRefreshAdminAccess = viewModel::refreshAdminAccess,
              pendingManagedUserTarget = pendingManagedUserTarget,
              onConsumePendingManagedUser = { pendingManagedUserTarget = null },
              onNotifyMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
              },
              onOpenUserAds = { firebaseUid, profileId, displayName ->
                val resolvedUserId = firebaseUid.ifBlank { profileId }
                val cleanProfileId = profileId.ifBlank { null }
                if (resolvedUserId.isNotBlank()) {
                  selectedSeller = SellerAdsTarget(
                    userId = resolvedUserId,
                    sellerName = displayName,
                    profileId = cleanProfileId,
                  )
                  viewModel.loadSellerAds(resolvedUserId, cleanProfileId)
                }
              },
            )
        }
      }

      if (uiState.isAuthenticated && (uiState.needsProfileCompletion || showEditProfileDialog)) {
        val isMandatory = uiState.needsProfileCompletion
        ProfileCompletionDialog(
          isLoading = uiState.isLoadingAuth,
          initialFullName = uiState.currentUser?.fullName.orEmpty(),
          initialPhone = uiState.currentUser?.phone.orEmpty(),
          isDismissible = !isMandatory,
          onDismiss = { showEditProfileDialog = false },
          onSave = { name, phone ->
            viewModel.saveProfile(name, phone) {
              showEditProfileDialog = false
            }
          },
        )
      }

      if (uiState.isAuthenticated && showPasswordDialog) {
        PasswordUpdateDialog(
          isLoading = uiState.isLoadingAuth,
          isDismissible = true,
          onDismiss = { showPasswordDialog = false },
          onSave = { newPassword ->
            viewModel.updatePassword(newPassword) {
              showPasswordDialog = false
            }
          },
        )
      }
    }
  }
}

@Composable
private fun MatjarBottomNavigationBar(
  currentTab: AppTab,
  isAdmin: Boolean,
  unreadSupportCount: Int,
  onSelectTab: (AppTab) -> Unit,
) {
  Surface(
    color = SandGoldBackground,
    shadowElevation = 10.dp,
    modifier = Modifier.fillMaxWidth().testTag("bottom_nav_bar"),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .height(82.dp)
          .padding(horizontal = 4.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BottomNavDrawableIcon(
        drawableRes = R.drawable.ic_home_nav,
        label = stringResource(R.string.nav_home),
        isSelected = currentTab == AppTab.HOME,
        testTag = "nav_home",
        onClick = { onSelectTab(AppTab.HOME) },
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      BottomNavDrawableIcon(
        drawableRes = R.drawable.ic_statuses_nav,
        label = stringResource(R.string.nav_statuses),
        isSelected = currentTab == AppTab.STATUSES,
        testTag = "nav_statuses",
        onClick = { onSelectTab(AppTab.STATUSES) },
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      if (isAdmin) {
        AdminSupportNavIcon(
          unreadCount = unreadSupportCount,
          isSelected = currentTab == AppTab.CONTACT,
          testTag = "nav_contact",
          onClick = { onSelectTab(AppTab.CONTACT) },
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      } else {
        BottomNavDrawableIcon(
          drawableRes = R.drawable.ic_support_nav,
          label = stringResource(R.string.nav_support),
          isSelected = currentTab == AppTab.CONTACT,
          testTag = "nav_contact",
          onClick = { onSelectTab(AppTab.CONTACT) },
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }
      BottomNavDrawableIcon(
        drawableRes = R.drawable.ic_profile_nav,
        label = stringResource(R.string.nav_profile),
        isSelected = currentTab == AppTab.PROFILE,
        testTag = "nav_profile",
        onClick = { onSelectTab(AppTab.PROFILE) },
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
    }
  }
}

@Composable
private fun AdminSupportNavIcon(
  unreadCount: Int,
  isSelected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hasUnread = unreadCount > 0
  val containerColor = when {
    isSelected -> DarkPetrolGreen
    hasUnread -> DarkPetrolGreen.copy(alpha = 0.92f)
    else -> DarkPetrolGreen.copy(alpha = 0.16f)
  }
  val borderColor = if (hasUnread) Color(0xFFD4AF37) else DarkPetrolGreen.copy(alpha = 0.5f)
  val labelColor = if (isSelected || hasUnread) WhiteText else DarkPetrolGreen

  Surface(
    color = containerColor,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(if (hasUnread) 1.5.dp else 1.dp, borderColor),
    shadowElevation = if (hasUnread) 4.dp else 0.dp,
    modifier =
      modifier
        .padding(horizontal = 2.dp, vertical = 2.dp)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_support_nav),
          contentDescription = "بريد الدعم للإدارة",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        Icon(
          imageVector = if (hasUnread) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
          contentDescription = if (hasUnread) "إشعارات دعم جديدة" else "تنبيهات الدعم",
          tint = if (hasUnread) Color(0xFFFFD54F) else DarkPetrolGreen,
          modifier = Modifier
            .align(Alignment.TopStart)
            .size(16.dp)
            .testTag("admin_support_bell"),
        )
        if (hasUnread) {
          Box(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
              .clip(CircleShape)
              .background(SoftErrorRed)
              .border(1.dp, WhiteText, CircleShape)
              .padding(horizontal = 4.dp)
              .testTag("admin_support_unread_badge"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (unreadCount > 99) "99+" else "$unreadCount",
              color = WhiteText,
              fontSize = 9.sp,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 1,
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(1.dp))
      Text(
        text = if (hasUnread) "بريد الدعم ($unreadCount)" else "بريد الدعم",
        color = labelColor,
        fontSize = 10.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun BottomNavDrawableIcon(
  drawableRes: Int,
  label: String,
  isSelected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .padding(horizontal = 4.dp, vertical = 2.dp)
        .testTag(testTag),
  ) {
    Box(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(if (isSelected) Color.White.copy(alpha = 0.25f) else Color.Transparent),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painterResource(id = drawableRes),
        contentDescription = label,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    }
    Spacer(modifier = Modifier.height(1.dp))
    Text(
      text = label,
      color = if (isSelected) DarkPetrolGreen else DarkTextOnGold,
      fontSize = 11.sp,
      fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
      maxLines = 1,
    )
  }
}
