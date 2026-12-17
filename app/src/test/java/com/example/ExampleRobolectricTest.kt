package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AdModel
import com.example.data.model.AppDisplaySettings
import com.example.data.model.StaffPermissionKey
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.StaffRolePermissions
import com.example.data.model.StoreCategory
import com.example.ui.screens.AdDetailsDialog
import com.example.ui.screens.AddAdScreen
import com.example.ui.screens.AdminControlDashboard
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SellerAdsScreen
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("متجر حريب", appName)
  }

  @Test
  fun `home screen keeps header and marquee pinned while scrolling ads`() {
    composeTestRule.mainClock.autoAdvance = false
    val sampleAds = (1..12).map { i ->
      AdModel(
        id = "ad_$i",
        userId = "user_$i",
        title = "منتج تجريبي $i",
        price = 1000.0 * i,
        category = StoreCategory.ELECTRONICS.title,
        sellerName = "بائع $i",
        whatsappNumber = "96777000000$i",
        imageUrl = "https://example.com/$i.jpg",
      )
    }

    composeTestRule.setContent {
      MatjarHaribTheme {
        HomeScreen(
          uiState = StoreUiState(ads = sampleAds),
          onSelectCategory = {},
          onRefresh = {},
          onCreateAdClick = {},
          onChatClick = {},
          onSellerClick = { _, _ -> },
          unreadChatCounts = emptyMap(),
          isAuthenticated = false,
          onLoginClick = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(100)
    composeTestRule.onNodeWithTag("pinned_header_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("top_hero_banner").assertIsDisplayed()

    // Scroll down deep into the ads list
    composeTestRule.onNodeWithTag("home_screen_list").performScrollToIndex(6)
    composeTestRule.mainClock.advanceTimeBy(100)

    // Header and marquee bar must remain pinned and visible
    composeTestRule.onNodeWithTag("pinned_header_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("top_hero_banner").assertIsDisplayed()
  }

  @Test
  fun `ad details dialog shows edit and delete buttons only for ad owner`() {
    val ad = AdModel(
      id = "ad_own",
      userId = "uid_owner",
      title = "جوال للبيع",
      price = 50000.0,
      category = StoreCategory.PHONES.title,
      sellerName = "أحمد",
      whatsappNumber = "967771234567",
      imageUrl = "https://example.com/phone.jpg",
    )
    var isOwnerState by mutableStateOf(false)
    var editClicked = false
    var deleteClicked = false

    composeTestRule.setContent {
      MatjarHaribTheme {
        AdDetailsDialog(
          ad = ad,
          isOwner = isOwnerState,
          onDismiss = {},
          onWhatsAppClick = {},
          onChatClick = {},
          onEditClick = { editClicked = true },
          onDeleteClick = { deleteClicked = true },
        )
      }
    }

    // Non-owner must not see edit/delete buttons
    composeTestRule.onNodeWithTag("ad_details_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_own_ad_button_ad_own").assertDoesNotExist()
    composeTestRule.onNodeWithTag("delete_own_ad_button_ad_own").assertDoesNotExist()

    // Switch to owner -> edit and delete buttons must appear and trigger callbacks
    isOwnerState = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_own_ad_button_ad_own").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("delete_own_ad_button_ad_own").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_own_ad_button_ad_own").performClick()
    composeTestRule.onNodeWithTag("delete_own_ad_button_ad_own").performClick()
    assertTrue(editClicked)
    assertTrue(deleteClicked)
  }

  @Test
  fun `add ad screen supports edit mode with prefilled values and saves kept images`() {
    val existingAd = AdModel(
      id = "ad_edit_1",
      userId = "uid_owner",
      title = "لابتوب نظيف",
      price = 120000.0,
      category = StoreCategory.ELECTRONICS.title,
      sellerName = "أحمد",
      whatsappNumber = "967771234567",
      imageUrl = "https://example.com/laptop.jpg",
      imageUrls = listOf("https://example.com/laptop.jpg"),
      description = "استخدام بسيط",
      contactMethod = "whatsapp",
    )
    var updateCalled = false
    var updatedId = ""
    var keptUrls = emptyList<String>()

    composeTestRule.setContent {
      MatjarHaribTheme {
        AddAdScreen(
          uiState = StoreUiState(isAuthenticated = true, currentUserId = "uid_owner"),
          editingAd = existingAd,
          onBack = {},
          onPublishAd = { _, _, _, _, _, _, _, _, _ -> },
          onUpdateAd = { id, _, _, _, _, kept, _, _, _, _, _ ->
            updateCalled = true
            updatedId = id
            keptUrls = kept
          },
          onPublishSuccessConsumed = {},
        )
      }
    }

    composeTestRule.onNodeWithText("تعديل الإعلان").assertIsDisplayed()
    composeTestRule.onNodeWithText("لابتوب نظيف").assertIsDisplayed()
    composeTestRule.onNodeWithTag("publish_ad_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("حفظ التعديلات").assertIsDisplayed()
    composeTestRule.onNodeWithTag("publish_ad_button").performClick()

    composeTestRule.waitForIdle()
    assertTrue(updateCalled)
    assertEquals("ad_edit_1", updatedId)
    assertEquals(listOf("https://example.com/laptop.jpg"), keptUrls)
  }

  @Test
  fun `seller ads screen displays edit and delete only for authenticated owner across uid and profileId`() {
    val ownLegacyAd = AdModel(
      id = "ad_own_legacy",
      userId = "profile_uuid_1",
      profileId = "profile_uuid_1",
      title = "سلعة المالك",
      price = 5000.0,
      category = StoreCategory.ELECTRONICS.title,
      sellerName = "أحمد",
    )
    val otherAd = AdModel(
      id = "ad_other_user",
      userId = "uid_someone_else",
      profileId = "profile_uuid_9",
      title = "سلعة أخرى",
      price = 7500.0,
      category = StoreCategory.ELECTRONICS.title,
      sellerName = "خالد",
    )
    var isAuthenticatedState by mutableStateOf(true)

    composeTestRule.setContent {
      MatjarHaribTheme {
        SellerAdsScreen(
          sellerName = "أحمد",
          ads = listOf(ownLegacyAd, otherAd),
          isLoading = false,
          errorMessage = null,
          onBack = {},
          onRefresh = {},
          isAuthenticated = isAuthenticatedState,
          currentUserId = "uid_owner",
          currentProfileId = "profile_uuid_1",
        )
      }
    }

    composeTestRule.onNodeWithTag("seller_edit_ad_ad_own_legacy").assertIsDisplayed()
    composeTestRule.onNodeWithTag("seller_delete_ad_ad_own_legacy").assertIsDisplayed()
    composeTestRule.onNodeWithTag("seller_edit_ad_ad_other_user").assertDoesNotExist()
    composeTestRule.onNodeWithTag("seller_delete_ad_ad_other_user").assertDoesNotExist()

    isAuthenticatedState = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("seller_edit_ad_ad_own_legacy").assertDoesNotExist()
    composeTestRule.onNodeWithTag("seller_delete_ad_ad_own_legacy").assertDoesNotExist()
  }

  @Test
  fun `ad details dialog allows admin to delete non-owned ad without showing edit button`() {
    val otherAd = AdModel(
      id = "ad_admin_target",
      userId = "uid_other",
      title = "سلعة أخرى",
      price = 9000.0,
      category = StoreCategory.ELECTRONICS.title,
      sellerName = "خالد",
    )
    var deleteClicked = false

    composeTestRule.setContent {
      MatjarHaribTheme {
        AdDetailsDialog(
          ad = otherAd,
          isOwner = false,
          canDelete = true,
          onDismiss = {},
          onWhatsAppClick = {},
          onChatClick = {},
          onDeleteClick = { deleteClicked = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("edit_own_ad_button_ad_admin_target").assertDoesNotExist()
    composeTestRule.onNodeWithTag("delete_own_ad_button_ad_admin_target").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("حذف الإعلان (إدارة)").assertIsDisplayed()
    composeTestRule.onNodeWithTag("delete_own_ad_button_ad_admin_target").performClick()
    assertTrue(deleteClicked)
  }

  @Test
  fun `seller ads screen allows admin to delete other users ads without showing edit button`() {
    val otherAd = AdModel(
      id = "ad_seller_other",
      userId = "uid_someone_else",
      profileId = "profile_uuid_9",
      title = "جهاز مستعمل",
      price = 12000.0,
      category = StoreCategory.ELECTRONICS.title,
      sellerName = "خالد",
    )
    var deletedAdId = ""

    composeTestRule.setContent {
      MatjarHaribTheme {
        SellerAdsScreen(
          sellerName = "خالد",
          ads = listOf(otherAd),
          isLoading = false,
          errorMessage = null,
          onBack = {},
          onRefresh = {},
          isAuthenticated = true,
          currentUserId = "uid_admin",
          currentProfileId = "profile_admin",
          isAdmin = true,
          onDeleteAd = { deletedAdId = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("seller_edit_ad_ad_seller_other").assertDoesNotExist()
    composeTestRule.onNodeWithTag("seller_delete_ad_ad_seller_other").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithText("هل أنت متأكد من حذف إعلان \"جهاز مستعمل\" للمعلن \"خالد\" بصلاحية الإدارة؟")
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("حذف").performClick()
    assertEquals("ad_seller_other", deletedAdId)
  }

  @Test
  fun `admin control dashboard exposes staff permissions editor only to admin and confirms selections`() {
    var roleState by mutableStateOf("admin")
    var savedConfig: StaffPermissionsConfig? = null

    composeTestRule.setContent {
      MatjarHaribTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          AdminControlDashboard(
            role = roleState,
            currentUserId = "uid_admin",
            registeredUsers = emptyList(),
            isLoadingRegisteredUsers = false,
            registeredUsersError = null,
            isManagingUser = false,
            userManagementFeedback = null,
            onRefreshRegisteredUsers = {},
            onAssignUserRole = { _, _ -> },
            onUpdateUserRestrictions = { _, _, _, _, _ -> },
            onDeleteUser = { _, _, _, _ -> },
            onClearUserManagementFeedback = {},
            categoryFrameSettings = emptyList(),
            isSavingCategoryFrame = false,
            categoryFrameFeedback = null,
            onSaveCategoryFrame = { _, _, _, _, _, _, _ -> },
            onResetCategoryFrame = {},
            displaySettings = AppDisplaySettings(),
            isSavingDisplaySettings = false,
            displaySettingsFeedback = null,
            onSaveDisplaySettings = {},
            staffPermissions = StaffPermissionsConfig(),
            onSaveStaffPermissions = { savedConfig = it },
          )
        }
      }
    }

    // Non-admin roles must never see "تحديد صلاحية الإداريين"
    for (nonAdminRole in listOf("supervisor", "monitor", "assistant")) {
      roleState = nonAdminRole
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_menu_staff_permissions").assertDoesNotExist()
    }

    // Admin opens "تحديد صلاحية الإداريين"
    roleState = "admin"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_menu_staff_permissions").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("staff_permissions_admin_panel").assertIsDisplayed()

    // Select المشرف (supervisor) and grant DELETE_ADS
    composeTestRule.onNodeWithTag("staff_perm_role_supervisor").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("staff_perm_option_supervisor_delete_ads").performScrollTo().performClick()

    // Select المراقب (monitor) and grant DELETE_STATUSES
    composeTestRule.onNodeWithTag("staff_perm_role_monitor").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("staff_perm_option_monitor_delete_statuses").performScrollTo().performClick()

    // Select المساعد (assistant) and grant MANAGE_SUPPORT
    composeTestRule.onNodeWithTag("staff_perm_role_assistant").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("staff_perm_option_assistant_manage_support").performScrollTo().performClick()

    // Open confirmation dialog and confirm
    composeTestRule.onNodeWithTag("confirm_staff_permissions_button").performScrollTo().performClick()
    composeTestRule.onNodeWithText("تأكيد حفظ صلاحيات الإداريين").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_staff_permissions_dialog_ok").performClick()
    composeTestRule.waitForIdle()

    val result = savedConfig
    assertNotNull(result)
    assertTrue(result!!.hasRolePermission("supervisor", StaffPermissionKey.DELETE_ADS))
    assertTrue(result.hasRolePermission("monitor", StaffPermissionKey.DELETE_STATUSES))
    assertTrue(result.hasRolePermission("assistant", StaffPermissionKey.MANAGE_SUPPORT))
    assertFalse(result.hasRolePermission("assistant", StaffPermissionKey.DELETE_USERS))
  }

  @Test
  fun `staff permissions config json serialization round trip preserves all role flags`() {
    val custom = StaffPermissionsConfig(
      supervisor = StaffRolePermissions(viewUsers = true, deleteAds = true, deleteStatuses = true),
      monitor = StaffRolePermissions(viewUsers = true, manageSupport = true),
      assistant = StaffRolePermissions(viewUsers = false, manageAppearance = true),
    )
    val parsed = StaffPermissionsConfig.fromJsonString(custom.toJsonString())
    assertEquals(custom, parsed)
  }

  @Test
  fun `admin control dashboard gates sections for non-admin staff according to delegated permissions`() {
    var permissionsState by mutableStateOf(
      StaffPermissionsConfig(
        supervisor = StaffRolePermissions(
          viewUsers = false,
          manageAppearance = false,
        ),
      )
    )

    composeTestRule.setContent {
      MatjarHaribTheme {
        AdminControlDashboard(
          role = "supervisor",
          currentUserId = "uid_supervisor",
          registeredUsers = emptyList(),
          isLoadingRegisteredUsers = false,
          registeredUsersError = null,
          isManagingUser = false,
          userManagementFeedback = null,
          onRefreshRegisteredUsers = {},
          onAssignUserRole = { _, _ -> },
          onUpdateUserRestrictions = { _, _, _, _, _ -> },
          onDeleteUser = { _, _, _, _ -> },
          onClearUserManagementFeedback = {},
          categoryFrameSettings = emptyList(),
          isSavingCategoryFrame = false,
          categoryFrameFeedback = null,
          onSaveCategoryFrame = { _, _, _, _, _, _, _ -> },
          onResetCategoryFrame = {},
          displaySettings = AppDisplaySettings(),
          isSavingDisplaySettings = false,
          displaySettingsFeedback = null,
          onSaveDisplaySettings = {},
          staffPermissions = permissionsState,
        )
      }
    }

    composeTestRule.onNodeWithTag("admin_menu_staff_permissions").assertDoesNotExist()
    composeTestRule.onNodeWithTag("admin_menu_users").assertDoesNotExist()
    composeTestRule.onNodeWithTag("admin_menu_display").assertDoesNotExist()
    composeTestRule.onNodeWithText(
      "لا توجد أقسام مفعلة لهذه الرتبة حالياً في لوحة التحكم. راجع الأدمن العام لتحديد الصلاحيات المطلوبة."
    ).assertIsDisplayed()

    permissionsState = StaffPermissionsConfig(
      supervisor = StaffRolePermissions(
        viewUsers = true,
        manageAppearance = true,
      ),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_menu_users").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_menu_display").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_menu_staff_permissions").assertDoesNotExist()
  }
}
