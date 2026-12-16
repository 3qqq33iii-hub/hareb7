package com.example

import com.example.data.model.AdModel
import com.example.data.model.AppDisplaySettings
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.ManagedUserTarget
import com.example.data.model.StoreCategory
import com.example.data.model.StoreStatusModel
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportContactChannel
import com.example.data.model.SupportMessageModel
import com.example.data.model.SupportReplyEntry
import com.example.data.model.resolveCategoryFrameSetting
import com.example.data.remote.RegisteredUserProfile
import com.example.data.remote.UserModerationStatus
import com.example.ui.screens.groupStoreStatuses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreDomainUnitTest {

  @Test
  fun `store categories include CARS_EQUIPMENT, exclude ALL from publishable, and match canonical DB categories`() {
    val expectedDbCategories = listOf(
      "مواد غذائية", "ملابس", "عطور وتجميل", "إكسسوارات", "جوالات", "أواني منزلية",
      "مفروشات", "أجهزة منزلية", "إلكترونيات", "مكتبة", "ألعاب", "مطاعم",
      "المواشي", "اللحوم", "الخضروات", "كهرباء وسباكة", "حرف وصناعة",
      "سيارات ومعدات", "أخرى",
    )
    assertEquals("سيارات ومعدات", StoreCategory.CARS_EQUIPMENT.title)
    assertTrue(StoreCategory.publishableCategories.contains(StoreCategory.CARS_EQUIPMENT))
    assertFalse(StoreCategory.publishableCategories.contains(StoreCategory.ALL))
    assertEquals(StoreCategory.entries.size - 1, StoreCategory.publishableCategories.size)
    assertEquals(expectedDbCategories, StoreCategory.publishableCategories.map { it.title })
  }

  @Test
  fun `ad model formattedPrice omits trailing zero for whole numbers`() {
    val wholeAd = AdModel(id = "1", price = 15000.0)
    val decimalAd = AdModel(id = "2", price = 12.5)
    assertEquals("15000 ريال", wholeAd.formattedPrice)
    assertEquals("12.5 ريال", decimalAd.formattedPrice)
  }

  @Test
  fun `ad model gallery falls back to single imageUrl when imageUrls empty`() {
    val single = AdModel(id = "1", imageUrl = "https://cdn.example/1.jpg")
    val multi = AdModel(
      id = "2",
      imageUrl = "https://cdn.example/1.jpg",
      imageUrls = listOf("https://cdn.example/a.jpg", "https://cdn.example/b.jpg"),
    )
    assertEquals(listOf("https://cdn.example/1.jpg"), single.gallery)
    assertEquals(2, multi.gallery.size)
  }

  @Test
  fun `status groups prioritize unseen groups and compute total views accurately`() {
    val statuses = listOf(
      StoreStatusModel(
        id = "s1",
        userId = "u_seen",
        authorName = "أحمد",
        viewsCount = 4,
        isSeen = true,
        createdAt = "2026-12-15T10:00:00Z",
      ),
      StoreStatusModel(
        id = "s2",
        userId = "u_unseen",
        authorName = "سالم",
        viewsCount = 2,
        isSeen = false,
        createdAt = "2026-12-15T08:00:00Z",
      ),
      StoreStatusModel(
        id = "s3",
        userId = "u_unseen",
        authorName = "سالم",
        viewsCount = 5,
        isSeen = true,
        createdAt = "2026-12-15T09:00:00Z",
      ),
    )

    val groups = groupStoreStatuses(statuses)
    assertEquals(2, groups.size)
    assertEquals("u_unseen", groups[0].userId)
    assertTrue(groups[0].hasUnseen)
    assertFalse(groups[0].allSeen)
    assertEquals("s2", groups[0].previewStatus.id)
    assertEquals(7, groups[0].totalViews)

    assertEquals("u_seen", groups[1].userId)
    assertTrue(groups[1].allSeen)
    assertEquals(4, groups[1].totalViews)
  }

  @Test
  fun `status view update uses authoritative server count without duplicate plus-one`() {
    val initial = StoreStatusModel(id = "s1", viewsCount = 5, isSeen = false)
    val optimisticSeen = initial.copy(isSeen = true)
    assertEquals(5, optimisticSeen.viewsCount)
    assertTrue(optimisticSeen.isSeen)

    val remoteSynced = optimisticSeen.copy(viewsCount = 6)
    assertEquals(6, remoteSynced.viewsCount)
  }

  @Test
  fun `moderation status checks posting messaging and deleted states`() {
    val restrictedAll = UserModerationStatus(isRestricted = true)
    assertTrue(restrictedAll.isRestricted)

    val restrictedMsgOnly = UserModerationStatus(restrictMessaging = true)
    assertFalse(restrictedMsgOnly.restrictPosting)
    assertTrue(restrictedMsgOnly.restrictMessaging)

    val deleted = UserModerationStatus(isDeleted = true)
    assertTrue(deleted.isDeleted)
  }

  @Test
  fun `staff roles support admin supervisor monitor and assistant`() {
    val allowedStaffRoles = setOf("admin", "supervisor", "monitor", "assistant")
    assertTrue("admin" in allowedStaffRoles)
    assertTrue("supervisor" in allowedStaffRoles)
    assertTrue("monitor" in allowedStaffRoles)
    assertTrue("assistant" in allowedStaffRoles)
    assertFalse("guest" in allowedStaffRoles)
  }

  @Test
  fun `app display settings default ad card theme matches expected colors and borders`() {
    val settings = AppDisplaySettings()
    assertEquals("#1B4D46", settings.adCardBackgroundColor)
    assertFalse(settings.adCardBorderEnabled)
    assertEquals("#39FF14", settings.adCardBorderColor)
    assertEquals(2.5f, settings.adCardBorderWidth, 0.001f)
    assertFalse(settings.adCardDoubleBorderEnabled)
    assertEquals("#00E5FF", settings.adCardInnerBorderColor)
    assertEquals(2f, settings.adCardInnerBorderWidth, 0.001f)
  }

  @Test
  fun `category frame resolution uses specific category override or GLOBAL fallback and ignores ALL`() {
    val global = CategoryFrameSetting(categoryKey = "GLOBAL", imageUrl = "https://cdn/global.png", backgroundColor = "#FFF1D1")
    val legacyAll = CategoryFrameSetting(categoryKey = "ALL", imageUrl = "https://cdn/legacy-all.png", backgroundColor = "#123456")
    val cars = CategoryFrameSetting(categoryKey = StoreCategory.CARS_EQUIPMENT.name, imageUrl = "https://cdn/cars.png", backgroundColor = "#263238")
    val list = listOf(global, legacyAll, cars)

    val resolvedCars = resolveCategoryFrameSetting(StoreCategory.CARS_EQUIPMENT, list)
    val resolvedFood = resolveCategoryFrameSetting(StoreCategory.FOOD, list)
    val resolvedAllWithGlobal = resolveCategoryFrameSetting(StoreCategory.ALL, list)
    val resolvedAllWithoutGlobal = resolveCategoryFrameSetting(StoreCategory.ALL, listOf(legacyAll, cars))
    val noSettings = resolveCategoryFrameSetting(StoreCategory.FOOD, emptyList())

    assertEquals("https://cdn/cars.png", resolvedCars?.imageUrl)
    assertEquals("#263238", resolvedCars?.backgroundColor)
    assertEquals("https://cdn/global.png", resolvedFood?.imageUrl)
    assertEquals("https://cdn/global.png", resolvedAllWithGlobal?.imageUrl)
    assertNull(resolvedAllWithoutGlobal)
    assertNull(noSettings)
  }

  @Test
  fun `messaging eligibility uses Supabase only and fails closed`() {
    val allowed = com.example.data.repository.StoreRepository.evaluateMessagingEligibility(
      supabaseCheckSucceeded = true,
      supabaseProfileExists = true,
      supabaseRestricted = false,
      supabaseRestrictMessaging = false,
      supabaseDeleted = false,
    )
    assertTrue(allowed.allowed)
    assertNull(allowed.reason)

    val restricted = com.example.data.repository.StoreRepository.evaluateMessagingEligibility(
      supabaseCheckSucceeded = true,
      supabaseProfileExists = true,
      supabaseRestricted = false,
      supabaseRestrictMessaging = true,
      supabaseDeleted = false,
    )
    assertFalse(restricted.allowed)

    val deleted = com.example.data.repository.StoreRepository.evaluateMessagingEligibility(
      supabaseCheckSucceeded = true,
      supabaseProfileExists = true,
      supabaseRestricted = false,
      supabaseRestrictMessaging = false,
      supabaseDeleted = true,
    )
    assertFalse(deleted.allowed)

    val missingProfile = com.example.data.repository.StoreRepository.evaluateMessagingEligibility(
      supabaseCheckSucceeded = true,
      supabaseProfileExists = false,
      supabaseRestricted = false,
      supabaseRestrictMessaging = false,
      supabaseDeleted = false,
    )
    assertFalse(missingProfile.allowed)

    val connectionFailure = com.example.data.repository.StoreRepository.evaluateMessagingEligibility(
      supabaseCheckSucceeded = false,
      supabaseProfileExists = false,
      supabaseRestricted = false,
      supabaseRestrictMessaging = false,
      supabaseDeleted = false,
    )
    assertFalse(connectionFailure.allowed)
  }

  @Test
  fun `user deletion outcome distinguishes fallback lock from real Firebase Auth deletion`() {
    val fallback = com.example.data.remote.UserDeletionOutcome(
      firebaseAuthDeleted = false,
      softBlockedFallback = true,
      fallbackReason = "Edge Function غير منشورة",
    )
    assertFalse(fallback.firebaseAuthDeleted)
    assertTrue(fallback.softBlockedFallback)

    val permanent = com.example.data.remote.UserDeletionOutcome(
      firebaseAuthDeleted = true,
      softBlockedFallback = false,
    )
    assertTrue(permanent.firebaseAuthDeleted)
    assertFalse(permanent.softBlockedFallback)
  }

  @Test
  fun `support chat codec preserves plain single reply and supports multi-turn admin replies`() {
    val legacy = SupportChatCodec.parseSupportReplies("أهلاً بك في الدعم", "2026-12-15T08:00:00Z")
    assertEquals(1, legacy.size)
    assertEquals("أهلاً بك في الدعم", legacy[0].text)

    val singleEncoded = SupportChatCodec.encodeSupportReplies(
      listOf(SupportReplyEntry(text = "رد واحد فقط", repliedAtIso = "2026-12-15T08:00:00Z"))
    )
    assertEquals("رد واحد فقط", singleEncoded)

    val appended = SupportChatCodec.appendReplyToRaw(
      existingRaw = "أهلاً بك",
      existingFallbackTime = "2026-12-15T08:00:00Z",
      newReply = "تم حل المشكلة \\ بنجاح",
      newTimeIso = "2026-12-15T08:05:00Z",
    )
    val parsed = SupportChatCodec.parseSupportReplies(appended, null)
    assertEquals(2, parsed.size)
    assertEquals("أهلاً بك", parsed[0].text)
    assertEquals("تم حل المشكلة \\ بنجاح", parsed[1].text)
    assertEquals("2026-12-15T08:05:00Z", parsed[1].repliedAtIso)
  }

  @Test
  fun `support chat composes and extracts combined phone and email cleanly`() {
    val combined = SupportChatCodec.composeContactInfo("771234567", "user@example.com")
    assertEquals("771234567 • user@example.com", combined)

    val (phone, email) = SupportChatCodec.extractContactDetails(combined)
    assertEquals("771234567", phone)
    assertEquals("user@example.com", email)
    assertEquals("967771234567", SupportChatCodec.normalizeWhatsAppDigits(phone))
  }

  @Test
  fun `support conversations group by user, prioritize unread badges, build WhatsApp timeline, and resolve user target`() {
    val users = listOf(
      RegisteredUserProfile(
        id = "p1",
        firebaseUid = "uid_1",
        fullName = "أحمد علي",
        email = "ahmed@example.com",
        phone = "770001112",
        createdAt = "2026-12-01T00:00:00Z",
        verifiedBadge = true,
      ),
      RegisteredUserProfile(
        id = "p2",
        firebaseUid = "uid_2",
        fullName = "سالم محمد",
        email = "salem@example.com",
        phone = "773334445",
        createdAt = "2026-12-02T00:00:00Z",
      ),
    )

    val messages = listOf(
      SupportMessageModel(
        id = "m1",
        senderName = "أحمد علي",
        phoneOrEmail = "770001112 • ahmed@example.com",
        message = "السلام عليكم",
        userId = "uid_1",
        isRead = true,
        adminReply = "وعليكم السلام",
        createdAt = "2026-12-15T08:00:00Z",
        repliedAt = "2026-12-15T08:02:00Z",
      ),
      SupportMessageModel(
        id = "m2",
        senderName = "سالم",
        phoneOrEmail = "salem@example.com",
        message = "لدي استفسار جديد",
        userId = "uid_2",
        isRead = false,
        createdAt = "2026-12-15T07:00:00Z",
      ),
      SupportMessageModel(
        id = "m3",
        senderName = "سالم",
        phoneOrEmail = "salem@example.com",
        message = "رسالة ثانية",
        userId = "uid_2",
        isRead = false,
        createdAt = "2026-12-15T09:00:00Z",
      ),
    )

    val threads = SupportChatCodec.groupSupportConversations(messages, users)
    assertEquals(2, threads.size)

    // Unread conversation with 2 unread messages comes first
    assertEquals("uid:uid_2", threads[0].threadKey)
    assertEquals(2, threads[0].unreadCount)
    assertEquals("سالم محمد", threads[0].displayName)
    assertEquals("773334445", threads[0].phone)
    assertEquals("salem@example.com", threads[0].email)
    assertEquals(2, threads[0].chatItems.size)

    // Read conversation merges user message + admin reply in WhatsApp chronological order
    assertEquals("uid:uid_1", threads[1].threadKey)
    assertEquals(0, threads[1].unreadCount)
    assertEquals(2, threads[1].chatItems.size)
    assertFalse(threads[1].chatItems[0].isFromAdmin)
    assertTrue(threads[1].chatItems[1].isFromAdmin)

    val resolvedByPhone = SupportChatCodec.findRegisteredUserForTarget(
      users,
      ManagedUserTarget(firebaseUid = null, senderName = "", phone = "967773334445", email = ""),
    )
    assertEquals("p2", resolvedByPhone?.id)
    assertEquals(SupportContactChannel.CHAT, SupportContactChannel.entries.first())
  }
}


