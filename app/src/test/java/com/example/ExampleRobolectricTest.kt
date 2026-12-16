package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AdModel
import com.example.data.model.StoreCategory
import com.example.ui.screens.AdDetailsDialog
import com.example.ui.screens.AddAdScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import org.junit.Assert.assertEquals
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
}
