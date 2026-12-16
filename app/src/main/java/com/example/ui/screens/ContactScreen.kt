package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ManagedUserTarget
import com.example.data.model.SupportChatBubbleItem
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportContactChannel
import com.example.data.model.SupportMessageModel
import com.example.data.model.SupportUserConversation
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private const val SUPPORT_PREFS_NAME = "matjar_support_contact_prefs"

@Composable
fun ContactScreen(
  uiState: StoreUiState,
  onSendMessage: (String, String, String) -> Unit,
  onContactSuccessConsumed: () -> Unit,
  onRefreshSupportMessages: () -> Unit = {},
  onAutoRefreshSupportMessages: () -> Unit = onRefreshSupportMessages,
  onMarkSupportMessageRead: (String) -> Unit = {},
  onMarkSupportMessagesRead: (List<String>) -> Unit = { ids -> ids.forEach(onMarkSupportMessageRead) },
  onMarkAllSupportMessagesRead: () -> Unit = {},
  onReplySupportMessage: (String, String) -> Unit = { _, _ -> },
  onReplySupportThread: (List<SupportMessageModel>, String) -> Unit = { msgs, reply ->
    val target = msgs.lastOrNull { it.adminReply.isNullOrBlank() } ?: msgs.lastOrNull()
    if (target != null) onReplySupportMessage(target.id, reply)
  },
  onDeleteSupportMessage: (String) -> Unit = {},
  onRefreshRegisteredUsers: () -> Unit = {},
  onOpenUserInUsersList: (ManagedUserTarget) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val isAdmin = uiState.canManageSupportInbox
  var adminTab by rememberSaveable { mutableIntStateOf(0) } // 0 = User Bubbles Inbox, 1 = Personal Contact View
  var selectedThreadKey by rememberSaveable { mutableStateOf<String?>(null) }

  LaunchedEffect(isAdmin, uiState.canViewRegisteredUsers) {
    if (isAdmin && uiState.canViewRegisteredUsers && uiState.registeredUsers.isEmpty()) {
      onRefreshRegisteredUsers()
    }
  }

  LaunchedEffect(uiState.isAuthenticated, isAdmin) {
    if (uiState.isAuthenticated) {
      while (true) {
        delay(5000)
        onAutoRefreshSupportMessages()
      }
    }
  }

  val conversations = remember(uiState.supportMessages, uiState.registeredUsers) {
    SupportChatCodec.groupSupportConversations(uiState.supportMessages, uiState.registeredUsers)
  }
  val activeAdminConversation = remember(conversations, selectedThreadKey) {
    selectedThreadKey?.let { key -> conversations.firstOrNull { it.threadKey == key } }
  }

  LaunchedEffect(selectedThreadKey, conversations) {
    if (selectedThreadKey != null && activeAdminConversation == null) {
      selectedThreadKey = null
    }
  }

  if (isAdmin && adminTab == 0 && activeAdminConversation != null) {
    BackHandler {
      selectedThreadKey = null
    }
    Column(
      modifier = modifier.fillMaxSize().background(SandGoldBackground).testTag("contact_screen")
    ) {
      AdminSupportChatWindow(
        conversation = activeAdminConversation,
        isSending = uiState.isSendingMessage,
        canOpenUserProfile = uiState.canViewRegisteredUsers,
        onBack = { selectedThreadKey = null },
        onRefresh = onRefreshSupportMessages,
        onMarkThreadRead = { ids -> onMarkSupportMessagesRead(ids) },
        onSendReply = { text -> onReplySupportThread(activeAdminConversation.sourceMessages, text) },
        onDeleteMessage = onDeleteSupportMessage,
        onOpenUserInUsersList = onOpenUserInUsersList,
      )
    }
    return
  }

  Column(
    modifier = modifier.fillMaxSize().background(SandGoldBackground).testTag("contact_screen")
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(DarkPetrolGreen)
          .statusBarsPadding()
          .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isAdmin) "الدعم والمساعدة — محادثات المستخدمين" else "الدعم والمساعدة",
            color = WhiteText,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = if (isAdmin) {
              if (uiState.unreadSupportCount > 0) {
                "تنبيه: ${uiState.unreadSupportCount} رسالة غير مقروءة عبر ${conversations.count { it.unreadCount > 0 }} مستخدم"
              } else {
                "اضغط على فقاعة أي مستخدم لفتح الدردشة الفورية"
              }
            } else {
              "تواصل مع إدارة متجر حريب عبر الدردشة المباشرة أو واتساب"
            },
            color = if (isAdmin && uiState.unreadSupportCount > 0) Color(0xFFFFD54F) else WhiteText.copy(alpha = 0.85f),
            fontSize = 12.sp,
            fontWeight = if (isAdmin && uiState.unreadSupportCount > 0) FontWeight.Bold else FontWeight.Normal,
          )
        }
        if (isAdmin || uiState.isAuthenticated) {
          IconButton(
            onClick = {
              onRefreshSupportMessages()
              if (isAdmin && uiState.canViewRegisteredUsers) onRefreshRegisteredUsers()
            },
            modifier = Modifier.size(48.dp).testTag("refresh_support_messages_button"),
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = "تحديث رسائل الدعم", tint = WhiteText)
          }
        }
      }

      if (isAdmin) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AdminSupportSegmentChip(
            label = if (uiState.unreadSupportCount > 0) {
              "فقاعات المستخدمين (${uiState.unreadSupportCount} جديد)"
            } else {
              "فقاعات المستخدمين (${conversations.size})"
            },
            selected = adminTab == 0,
            onClick = { adminTab = 0 },
            testTag = "admin_support_tab_bubbles",
            modifier = Modifier.weight(1f),
          )
          AdminSupportSegmentChip(
            label = "واجهة التواصل",
            selected = adminTab == 1,
            onClick = { adminTab = 1 },
            testTag = "admin_support_tab_user_view",
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    if (isAdmin && adminTab == 0) {
      AdminSupportBubblesGridContent(
        conversations = conversations,
        unreadSupportCount = uiState.unreadSupportCount,
        isLoading = uiState.isLoadingSupportMessages,
        errorMessage = uiState.supportMessagesError,
        onRefresh = {
          onRefreshSupportMessages()
          if (uiState.canViewRegisteredUsers) onRefreshRegisteredUsers()
        },
        onMarkAllRead = onMarkAllSupportMessagesRead,
        onOpenConversation = { convo ->
          selectedThreadKey = convo.threadKey
          if (convo.unreadMessageIds.isNotEmpty()) {
            onMarkSupportMessagesRead(convo.unreadMessageIds)
          }
        },
      )
    } else {
      UserSupportContactContent(
        uiState = uiState,
        onSendMessage = onSendMessage,
        onContactSuccessConsumed = onContactSuccessConsumed,
        onRefreshSupportMessages = onRefreshSupportMessages,
      )
    }
  }
}

@Composable
private fun AdminSupportSegmentChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (selected) SandGoldBackground else Color.White.copy(alpha = 0.14f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .testTag(testTag),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
      Text(
        text = label,
        color = if (selected) DarkPetrolGreen else WhiteText,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminSupportBubblesGridContent(
  conversations: List<SupportUserConversation>,
  unreadSupportCount: Int,
  isLoading: Boolean,
  errorMessage: String?,
  onRefresh: () -> Unit,
  onMarkAllRead: () -> Unit,
  onOpenConversation: (SupportUserConversation) -> Unit,
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  val cleanQuery = searchQuery.trim()
  val filteredConversations = remember(conversations, cleanQuery) {
    if (cleanQuery.isBlank()) {
      conversations
    } else {
      conversations.filter { convo ->
        convo.displayName.contains(cleanQuery, ignoreCase = true) ||
          convo.phone.contains(cleanQuery, ignoreCase = true) ||
          convo.email.contains(cleanQuery, ignoreCase = true) ||
          convo.lastMessagePreview.contains(cleanQuery, ignoreCase = true)
      }
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp)
      .testTag("admin_support_bubbles_view"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (unreadSupportCount > 0) {
      Surface(
        color = DarkPetrolGreen,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Color(0xFFD4AF37)),
        modifier = Modifier.fillMaxWidth().testTag("admin_unread_support_banner"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = "تنبيه رسائل جديدة",
            tint = Color(0xFFFFD54F),
            modifier = Modifier.size(24.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "رسائل دعم جديدة ($unreadSupportCount)",
              color = WhiteText,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "اضغط على فقاعة المستخدم لفتح نافذة المحادثة والرد",
              color = WhiteText.copy(alpha = 0.85f),
              fontSize = 12.sp,
            )
          }
          TextButton(
            onClick = onMarkAllRead,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("mark_all_support_read_button"),
          ) {
            Icon(Icons.Filled.DoneAll, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("قراءة الكل", color = Color(0xFFFFD54F), fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }
    }

    if (conversations.size > 4) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("بحث في محادثات الدعم") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DarkPetrolGreen) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = DarkPetrolGreen,
          unfocusedBorderColor = DarkPetrolGreen.copy(alpha = 0.4f),
          focusedContainerColor = PureWhite,
          unfocusedContainerColor = PureWhite,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("admin_support_search_input"),
      )
    }

    when {
      isLoading && conversations.isEmpty() -> {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = DarkPetrolGreen)
        }
      }
      !errorMessage.isNullOrBlank() && conversations.isEmpty() -> {
        StatusNoticeCard(
          message = errorMessage,
          actionLabel = "إعادة المحاولة",
          onAction = onRefresh,
        )
      }
      filteredConversations.isEmpty() -> {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = CreamGoldSelected,
          border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(42.dp))
            Text(
              text = if (cleanQuery.isBlank()) "لا توجد محادثات دعم حالياً" else "لا توجد محادثات مطابقة للبحث",
              color = DarkPetrolGreen,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "عند تواصل أي مستخدم مع الدعم سيظهر هنا كفقاعة دائرية عليها إشعار بعدد الرسائل.",
              color = DarkTextOnGold,
              fontSize = 13.sp,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
      else -> {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = CreamGoldSelected,
          border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.18f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "المستخدمون المتواصلون (${filteredConversations.size})",
                color = DarkPetrolGreen,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "اضغط على الفقاعة للدردشة",
                color = DarkTextOnGold.copy(alpha = 0.72f),
                fontSize = 11.sp,
              )
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalArrangement = Arrangement.spacedBy(18.dp),
              maxItemsInEachRow = 4,
            ) {
              filteredConversations.forEach { conversation ->
                AdminSupportUserBubbleItem(
                  conversation = conversation,
                  onClick = { onOpenConversation(conversation) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminSupportUserBubbleItem(
  conversation: SupportUserConversation,
  onClick: () -> Unit,
) {
  val hasUnread = conversation.unreadCount > 0
  val badgeCount = if (hasUnread) conversation.unreadCount else conversation.totalMessagesCount
  val avatarColors = listOf(
    Color(0xFF1B4D46),
    Color(0xFF2E5C4F),
    Color(0xFF00695C),
    Color(0xFF37474F),
    Color(0xFF4E342E),
    Color(0xFF283593),
  )
  val bgColor = avatarColors[kotlin.math.abs(conversation.threadKey.hashCode()) % avatarColors.size]
  val initial = conversation.displayName.trim().firstOrNull()?.toString() ?: "م"

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .width(86.dp)
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 4.dp, horizontal = 2.dp)
      .testTag("support_user_bubble_${conversation.threadKey}"),
  ) {
    Box(
      modifier = Modifier.size(74.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .size(66.dp)
          .clip(CircleShape)
          .background(bgColor)
          .border(
            width = if (hasUnread) 3.dp else 1.5.dp,
            color = if (hasUnread) Color(0xFFD4AF37) else DarkPetrolGreen.copy(alpha = 0.45f),
            shape = CircleShape,
          ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = initial,
          color = WhiteText,
          fontSize = 24.sp,
          fontWeight = FontWeight.ExtraBold,
        )
      }

      // Notification count badge on circular bubble
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
          .clip(CircleShape)
          .background(if (hasUnread) SoftErrorRed else DarkPetrolGreen)
          .border(1.5.dp, PureWhite, CircleShape)
          .padding(horizontal = 5.dp)
          .testTag("support_user_bubble_badge_${conversation.threadKey}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (badgeCount > 99) "99+" else "$badgeCount",
          color = WhiteText,
          fontSize = 11.sp,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
        )
      }

      if (conversation.matchedUser?.verifiedBadge == true) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .size(22.dp)
            .clip(CircleShape)
            .background(PureWhite)
            .padding(2.dp),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = "حساب موثق",
            tint = Color(0xFF1E88E5),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = conversation.displayName,
      color = DarkPetrolGreen,
      fontSize = 12.sp,
      fontWeight = if (hasUnread) FontWeight.ExtraBold else FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
    Text(
      text = if (hasUnread) "${conversation.unreadCount} جديد" else conversation.lastMessagePreview,
      color = if (hasUnread) SoftErrorRed else DarkTextOnGold.copy(alpha = 0.72f),
      fontSize = 10.sp,
      fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminSupportChatWindow(
  conversation: SupportUserConversation,
  isSending: Boolean,
  canOpenUserProfile: Boolean,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onMarkThreadRead: (List<String>) -> Unit,
  onSendReply: (String) -> Unit,
  onDeleteMessage: (String) -> Unit,
  onOpenUserInUsersList: (ManagedUserTarget) -> Unit,
) {
  val context = LocalContext.current
  val listState = rememberLazyListState()
  var replyText by rememberSaveable(conversation.threadKey) { mutableStateOf("") }
  var pendingDeleteTicketId by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(conversation.unreadMessageIds) {
    if (conversation.unreadMessageIds.isNotEmpty()) {
      onMarkThreadRead(conversation.unreadMessageIds)
    }
  }

  LaunchedEffect(conversation.chatItems.size) {
    if (conversation.chatItems.isNotEmpty()) {
      listState.animateScrollToItem(conversation.chatItems.lastIndex)
    }
  }

  val waDigits = SupportChatCodec.normalizeWhatsAppDigits(conversation.phone)
  val canOpenWhatsApp = waDigits.length >= 8

  val userTarget = ManagedUserTarget(
    firebaseUid = conversation.firebaseUid,
    senderName = conversation.displayName,
    phone = conversation.phone,
    email = conversation.email,
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFFF3ECE0))
      .imePadding()
      .testTag("admin_support_chat_window"),
  ) {
    // WhatsApp-style Top Header with clickable user name -> Users List & Permissions
    Surface(
      color = DarkPetrolGreen,
      shadowElevation = 4.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.size(48.dp).testTag("support_chat_back_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "العودة لفقاعات الدعم", tint = WhiteText)
        }

        // Clickable User Avatar + Name to open user inside Registered Users List & apply permissions
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .let { base -> if (canOpenUserProfile) base.clickable { onOpenUserInUsersList(userTarget) } else base }
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("support_chat_open_user_profile"),
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(SandGoldBackground),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = conversation.displayName.trim().firstOrNull()?.toString() ?: "م",
              color = DarkPetrolGreen,
              fontSize = 17.sp,
              fontWeight = FontWeight.ExtraBold,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = conversation.displayName,
                color = WhiteText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (conversation.matchedUser?.verifiedBadge == true) {
                Icon(
                  imageVector = Icons.Filled.Verified,
                  contentDescription = "حساب موثق",
                  tint = Color(0xFF64B5F6),
                  modifier = Modifier.size(16.dp),
                )
              }
            }
            if (canOpenUserProfile) {
              Text(
                text = "اضغط على الاسم لإدارة المستخدم والصلاحيات ↗",
                color = Color(0xFFFFD54F),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        if (canOpenWhatsApp) {
          IconButton(
            onClick = {
              val url = "https://wa.me/$waDigits?text=${Uri.encode("مرحباً ${conversation.displayName}، بخصوص تواصلك مع دعم متجر حريب:")}"
              runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.onFailure {
                Toast.makeText(context, "تعذر فتح واتساب", Toast.LENGTH_SHORT).show()
              }
            },
            modifier = Modifier.size(48.dp).testTag("admin_support_whatsapp_shortcut"),
          ) {
            Icon(Icons.Filled.Phone, contentDescription = "التواصل عبر واتساب", tint = Color(0xFF69F0AE))
          }
        }
        IconButton(
          onClick = onRefresh,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(Icons.Filled.Refresh, contentDescription = "تحديث المحادثة", tint = WhiteText)
        }
      }
    }

    // Complete Auto-Saved User Details Strip
    Surface(
      color = CreamGoldSelected,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
      modifier = Modifier.fillMaxWidth().testTag("admin_support_user_details_card"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "بيانات المرسل المحفوظة:",
            color = DarkPetrolGreen,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
          )
          if (canOpenUserProfile) {
            Surface(
              color = DarkPetrolGreen,
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onOpenUserInUsersList(userTarget) }
                .testTag("support_open_users_chip"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Filled.ManageAccounts, contentDescription = null, tint = WhiteText, modifier = Modifier.size(14.dp))
                Text("عرض في قائمة المستخدمين", color = WhiteText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "الاسم: ${conversation.displayName}",
            color = DarkTextOnGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
          if (conversation.phone.isNotBlank()) {
            Text(
              text = "الجوال/واتساب: ${conversation.phone}",
              color = DarkPetrolGreen,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
          if (conversation.email.isNotBlank()) {
            Text(
              text = "البريد: ${conversation.email}",
              color = DarkTextOnGold,
              fontSize = 12.sp,
            )
          }
          if (conversation.phone.isBlank() && conversation.email.isBlank() && conversation.rawContactInfo.isNotBlank()) {
            Text(
              text = "التواصل: ${conversation.rawContactInfo}",
              color = DarkTextOnGold,
              fontSize = 12.sp,
            )
          }
        }

        val matched = conversation.matchedUser
        if (matched != null) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            DetailStatusTag(label = "حساب مسجل ✓", bg = DarkPetrolGreen.copy(alpha = 0.14f), fg = DarkPetrolGreen)
            if (matched.verifiedBadge) {
              DetailStatusTag(label = "موثّق", bg = Color(0xFF1E88E5), fg = WhiteText)
            }
            matched.staffRole?.takeIf { it.isNotBlank() }?.let { r ->
              val roleLabel = when (r) {
                "admin" -> "أدمن عام"
                "supervisor" -> "مشرف"
                "monitor" -> "مراقب"
                "assistant" -> "مساعد"
                else -> r
              }
              DetailStatusTag(label = roleLabel, bg = DarkPetrolGreen, fg = WhiteText)
            }
            if (matched.isRestricted) {
              DetailStatusTag(label = "حساب مقيّد", bg = SoftErrorRed, fg = WhiteText)
            }
            if (matched.restrictPosting) {
              DetailStatusTag(label = "ممنوع من النشر", bg = Color(0xFFE65100), fg = WhiteText)
            }
            if (matched.restrictMessaging) {
              DetailStatusTag(label = "ممنوع من المراسلة", bg = Color(0xFF6A1B9A), fg = WhiteText)
            }
          }
        } else {
          DetailStatusTag(
            label = "مرسل غير مسجل (زائر)",
            bg = DarkTextOnGold.copy(alpha = 0.12f),
            fg = DarkTextOnGold,
          )
        }
      }
    }

    // WhatsApp-style chronological chat bubbles
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(conversation.chatItems, key = { it.id }) { bubble ->
        WhatsAppSupportBubbleRow(
          bubble = bubble,
          viewerIsAdmin = true,
          onDeleteUserMessage = if (!bubble.isFromAdmin) {
            { pendingDeleteTicketId = bubble.sourceMessageId }
          } else null,
        )
      }
    }

    // WhatsApp-style reply composer
    Surface(
      color = PureWhite,
      shadowElevation = 6.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = replyText,
          onValueChange = { replyText = it },
          placeholder = { Text("اكتب ردك للمستخدم...") },
          maxLines = 4,
          shape = RoundedCornerShape(24.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = DarkPetrolGreen,
            unfocusedBorderColor = DarkPetrolGreen.copy(alpha = 0.35f),
            focusedContainerColor = Color(0xFFFDFBF7),
            unfocusedContainerColor = Color(0xFFFDFBF7),
          ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(
            onSend = {
              if (replyText.isNotBlank() && !isSending) {
                val msgToSend = replyText.trim()
                replyText = ""
                onSendReply(msgToSend)
              }
            }
          ),
          modifier = Modifier.weight(1f).testTag("admin_support_reply_input"),
        )
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (replyText.isNotBlank() && !isSending) WhatsAppGreen else DarkPetrolGreen.copy(alpha = 0.35f))
            .clickable(enabled = replyText.isNotBlank() && !isSending) {
              val msgToSend = replyText.trim()
              replyText = ""
              onSendReply(msgToSend)
            }
            .testTag("admin_support_send_button"),
          contentAlignment = Alignment.Center,
        ) {
          if (isSending) {
            CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
          } else {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال الرد", tint = WhiteText, modifier = Modifier.size(22.dp))
          }
        }
      }
    }
  }

  pendingDeleteTicketId?.let { ticketId ->
    AlertDialog(
      onDismissRequest = { pendingDeleteTicketId = null },
      containerColor = CreamGoldSelected,
      title = { Text("حذف الرسالة", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) },
      text = { Text("هل تريد حذف رسالة المستخدم وما يرتبط بها من رد؟", color = DarkTextOnGold) },
      confirmButton = {
        Button(
          onClick = {
            onDeleteMessage(ticketId)
            pendingDeleteTicketId = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
        ) {
          Text("حذف", color = WhiteText)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteTicketId = null }) {
          Text("إلغاء", color = DarkPetrolGreen)
        }
      },
    )
  }
}

@Composable
private fun DetailStatusTag(label: String, bg: Color, fg: Color) {
  Surface(color = bg, shape = RoundedCornerShape(50)) {
    Text(
      text = label,
      color = fg,
      fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun UserSupportContactContent(
  uiState: StoreUiState,
  onSendMessage: (String, String, String) -> Unit,
  onContactSuccessConsumed: () -> Unit,
  onRefreshSupportMessages: () -> Unit,
) {
  val context = LocalContext.current
  val prefs = remember(context) { context.getSharedPreferences(SUPPORT_PREFS_NAME, Context.MODE_PRIVATE) }
  val prefsScopeKey = remember(uiState.currentUserId) { uiState.currentUserId?.ifBlank { "guest" } ?: "guest" }

  val savedPrefName = remember(prefsScopeKey) { prefs.getString("name_$prefsScopeKey", "").orEmpty() }
  val savedPrefPhone = remember(prefsScopeKey) { prefs.getString("phone_$prefsScopeKey", "").orEmpty() }

  val profileName = uiState.currentUser?.fullName?.trim().orEmpty()
  val profilePhone = uiState.currentUser?.phone?.trim().orEmpty()
  val profileEmail = uiState.currentUserEmail?.trim().orEmpty()

  var senderName by remember(prefsScopeKey, profileName, profileEmail) {
    mutableStateOf(
      profileName
        .ifBlank { savedPrefName }
        .ifBlank { profileEmail.substringBefore("@").trim() }
    )
  }
  var phoneInput by remember(prefsScopeKey, profilePhone) {
    mutableStateOf(profilePhone.ifBlank { savedPrefPhone })
  }

  // Default contact channel is ALWAYS normal WhatsApp-style Chat
  var selectedChannel by rememberSaveable { mutableStateOf(SupportContactChannel.CHAT) }
  var isEditingSavedDetails by rememberSaveable { mutableStateOf(false) }
  var message by rememberSaveable { mutableStateOf("") }
  var guestLocalMessages by remember(prefsScopeKey) { mutableStateOf<List<SupportMessageModel>>(emptyList()) }

  val composedContactInfo = SupportChatCodec.composeContactInfo(phoneInput, profileEmail)
  val hasCompleteSavedDetails = senderName.trim().isNotEmpty() && composedContactInfo.isNotEmpty()
  val showDetailsEditor = isEditingSavedDetails || !hasCompleteSavedDetails

  // Keep prefs synced automatically whenever details are valid
  LaunchedEffect(senderName, phoneInput, prefsScopeKey) {
    if (senderName.isNotBlank() || phoneInput.isNotBlank()) {
      prefs.edit()
        .putString("name_$prefsScopeKey", senderName.trim())
        .putString("phone_$prefsScopeKey", phoneInput.trim())
        .apply()
    }
  }

  LaunchedEffect(uiState.contactSendSuccess) {
    if (uiState.contactSendSuccess) {
      message = ""
      onContactSuccessConsumed()
      onRefreshSupportMessages()
    }
  }

  val allUserChatMessages = remember(uiState.supportMessages, guestLocalMessages, uiState.isAuthenticated) {
    if (uiState.isAuthenticated) uiState.supportMessages else guestLocalMessages
  }
  val chatItems = remember(allUserChatMessages) {
    SupportChatCodec.buildSupportChatItems(allUserChatMessages)
  }
  val chatListState = rememberLazyListState()
  LaunchedEffect(chatItems.size, selectedChannel) {
    if (selectedChannel == SupportContactChannel.CHAT && chatItems.isNotEmpty()) {
      chatListState.animateScrollToItem(chatItems.lastIndex)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
  ) {
    // Channel Selector: Chat (Default) vs WhatsApp
    Surface(
      color = CreamGoldSelected,
      shadowElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SupportChannelPill(
            label = "دردشة عادية (افتراضي)",
            icon = Icons.AutoMirrored.Filled.Chat,
            selected = selectedChannel == SupportContactChannel.CHAT,
            activeColor = DarkPetrolGreen,
            onClick = { selectedChannel = SupportContactChannel.CHAT },
            testTag = "support_channel_chat_button",
            modifier = Modifier.weight(1f),
          )
          SupportChannelPill(
            label = "واتساب",
            icon = Icons.Filled.SupportAgent,
            selected = selectedChannel == SupportContactChannel.WHATSAPP,
            activeColor = WhatsAppGreen,
            onClick = { selectedChannel = SupportContactChannel.WHATSAPP },
            testTag = "support_channel_whatsapp_button",
            modifier = Modifier.weight(1f),
          )
        }

        // Auto-saved User Info Bar
        Surface(
          color = PureWhite,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.2f)),
          modifier = Modifier.fillMaxWidth().testTag("user_saved_support_details_card"),
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Badge,
                  contentDescription = "بياناتك المحفوظة",
                  tint = DarkPetrolGreen,
                  modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = if (hasCompleteSavedDetails) {
                      "بياناتك المحفوظة للإدارة: ${senderName.trim()}"
                    } else {
                      "أكمل اسمك ورقمك ليظهر للإدارة تلقائياً"
                    },
                    color = DarkPetrolGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (composedContactInfo.isNotBlank()) {
                    Text(
                      text = composedContactInfo,
                      color = DarkTextOnGold.copy(alpha = 0.8f),
                      fontSize = 11.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              TextButton(
                onClick = { isEditingSavedDetails = !isEditingSavedDetails },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("toggle_edit_support_details_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Edit,
                  contentDescription = null,
                  tint = DarkPetrolGreen,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = if (showDetailsEditor) "حفظ" else "تعديل",
                  color = DarkPetrolGreen,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }

            if (showDetailsEditor) {
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedTextField(
                  value = senderName,
                  onValueChange = { senderName = it },
                  label = { Text("الاسم", fontSize = 12.sp) },
                  leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  singleLine = true,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.weight(1f).testTag("contact_name_input"),
                )
                OutlinedTextField(
                  value = phoneInput,
                  onValueChange = { phoneInput = it },
                  label = { Text("رقم الجوال (اختياري)", fontSize = 12.sp) },
                  leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                  singleLine = true,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.weight(1f).testTag("contact_info_input"),
                )
              }
            }
          }
        }
      }
    }

    if (selectedChannel == SupportContactChannel.CHAT) {
      // Single WhatsApp-style Chat Window for the user
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .background(Color(0xFFF3ECE0)),
      ) {
        if (chatItems.isEmpty()) {
          Column(
            modifier = Modifier
              .align(Alignment.Center)
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(DarkPetrolGreen.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(32.dp))
            }
            Text(
              text = "محادثة الدعم المباشرة",
              color = DarkPetrolGreen,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "اكتب استفسارك بالأسفل وسيتابع معك فريق الإدارة في هذه النافذة مباشرة مع إرسال بياناتك المحفوظة تلقائياً.",
              color = DarkTextOnGold.copy(alpha = 0.8f),
              fontSize = 13.sp,
              textAlign = TextAlign.Center,
            )
            if (!uiState.isAuthenticated) {
              Text(
                text = "ملاحظة: سجّل الدخول لحفظ سجل المحادثة واستلام ردود الإدارة داخل التطبيق.",
                color = DarkPetrolGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
              )
            }
          }
        } else {
          LazyColumn(
            state = chatListState,
            modifier = Modifier.fillMaxSize().testTag("user_support_chat_list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (!uiState.isAuthenticated) {
              item(key = "guest_hint") {
                Surface(
                  color = CreamGoldSelected,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "تم إرسال رسائلك للإدارة. سجّل الدخول لمشاهدة الردود داخل نفس المحادثة.",
                    color = DarkPetrolGreen,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(8.dp),
                  )
                }
              }
            }
            items(chatItems, key = { it.id }) { bubble ->
              WhatsAppSupportBubbleRow(
                bubble = bubble,
                viewerIsAdmin = false,
                onDeleteUserMessage = null,
              )
            }
          }
        }
      }

      // Bottom WhatsApp-style Message Composer
      Surface(
        color = PureWhite,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        val sendChatAction = {
          val cleanMsg = message.trim()
          val cleanName = senderName.trim()
          val finalContact = composedContactInfo.ifBlank { cleanName }
          if (cleanName.isBlank() || finalContact.isBlank()) {
            isEditingSavedDetails = true
            Toast.makeText(context, "يرجى كتابة الاسم ووسيلة التواصل أولاً", Toast.LENGTH_SHORT).show()
          } else if (cleanMsg.isNotEmpty() && !uiState.isSendingMessage) {
            if (!uiState.isAuthenticated) {
              guestLocalMessages = guestLocalMessages + SupportMessageModel(
                id = "local_${System.currentTimeMillis()}",
                senderName = cleanName,
                phoneOrEmail = finalContact,
                message = cleanMsg,
                createdAt = Instant.now().toString(),
              )
            }
            isEditingSavedDetails = false
            onSendMessage(cleanName, finalContact, cleanMsg)
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = message,
            onValueChange = { message = it },
            placeholder = { Text("اكتب رسالتك للدعم...") },
            maxLines = 4,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = DarkPetrolGreen,
              unfocusedBorderColor = DarkPetrolGreen.copy(alpha = 0.35f),
              focusedContainerColor = Color(0xFFFDFBF7),
              unfocusedContainerColor = Color(0xFFFDFBF7),
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { sendChatAction() }),
            modifier = Modifier.weight(1f).testTag("contact_message_input"),
          )

          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(if (message.isNotBlank() && !uiState.isSendingMessage) DarkPetrolGreen else DarkPetrolGreen.copy(alpha = 0.35f))
              .clickable(enabled = message.isNotBlank() && !uiState.isSendingMessage) { sendChatAction() }
              .testTag("contact_send_button"),
            contentAlignment = Alignment.Center,
          ) {
            if (uiState.isSendingMessage) {
              CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال الرسالة", tint = WhiteText, modifier = Modifier.size(22.dp))
            }
          }
        }
      }
    } else {
      // WhatsApp Contact Channel
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = DarkPetrolGreen,
          shadowElevation = 4.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "التواصل الفوري عبر واتساب",
              color = WhiteText,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "سيتم فتح واتساب وتضمين اسمك وبياناتك المحفوظة تلقائياً في الرسالة لإدارة متجر حريب.",
              color = WhiteText.copy(alpha = 0.85f),
              fontSize = 13.sp,
            )
            OutlinedTextField(
              value = message,
              onValueChange = { message = it },
              label = { Text("نص الرسالة (اختياري)") },
              minLines = 3,
              maxLines = 5,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFFD4AF37),
                unfocusedBorderColor = WhiteText.copy(alpha = 0.45f),
                focusedContainerColor = PureWhite,
                unfocusedContainerColor = PureWhite,
                focusedLabelColor = DarkPetrolGreen,
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("whatsapp_prefill_message_input"),
            )
            Button(
              onClick = {
                val summary = buildString {
                  append("مرحباً إدارة متجر حريب")
                  if (senderName.isNotBlank()) append("\nالاسم: ${senderName.trim()}")
                  if (phoneInput.isNotBlank()) append("\nالجوال: ${phoneInput.trim()}")
                  if (profileEmail.isNotBlank()) append("\nالبريد: $profileEmail")
                  if (message.isNotBlank()) append("\nالرسالة: ${message.trim()}")
                }
                val intent = Intent(
                  Intent.ACTION_VIEW,
                  Uri.parse("https://wa.me/?text=${Uri.encode(summary)}"),
                )
                runCatching { context.startActivity(intent) }.onFailure {
                  Toast.makeText(context, "تعذر فتح تطبيق واتساب", Toast.LENGTH_SHORT).show()
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
              shape = RoundedCornerShape(50),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("contact_whatsapp_button"),
            ) {
              Icon(imageVector = Icons.Filled.SupportAgent, contentDescription = null, tint = WhiteText)
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "فتح محادثة واتساب مع الإدارة",
                color = WhiteText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SupportChannelPill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (selected) activeColor else PureWhite,
    shape = RoundedCornerShape(50),
    border = BorderStroke(1.2.dp, if (selected) activeColor else DarkPetrolGreen.copy(alpha = 0.25f)),
    shadowElevation = if (selected) 3.dp else 0.dp,
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(50))
      .clickable(onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) WhiteText else DarkPetrolGreen,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        color = if (selected) WhiteText else DarkPetrolGreen,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun WhatsAppSupportBubbleRow(
  bubble: SupportChatBubbleItem,
  viewerIsAdmin: Boolean,
  onDeleteUserMessage: (() -> Unit)?,
) {
  val isOutgoing = if (viewerIsAdmin) bubble.isFromAdmin else !bubble.isFromAdmin
  val bubbleBg = if (isOutgoing) Color(0xFFDCF8C6) else PureWhite
  val bubbleShape = RoundedCornerShape(
    topStart = 16.dp,
    topEnd = 16.dp,
    bottomStart = if (isOutgoing) 4.dp else 16.dp,
    bottomEnd = if (isOutgoing) 16.dp else 4.dp,
  )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isOutgoing) Arrangement.Start else Arrangement.End,
  ) {
    Surface(
      color = bubbleBg,
      shape = bubbleShape,
      shadowElevation = 1.dp,
      border = BorderStroke(
        width = 0.6.dp,
        color = if (isOutgoing) WhatsAppGreen.copy(alpha = 0.25f) else DarkPetrolGreen.copy(alpha = 0.14f),
      ),
      modifier = Modifier.widthIn(min = 90.dp, max = 300.dp),
    ) {
      Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (!isOutgoing) {
          Text(
            text = if (bubble.isFromAdmin) "الإدارة • الدعم الفني" else "رسالة المستخدم",
            color = DarkPetrolGreen,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(2.dp))
        }
        Text(
          text = bubble.text,
          color = DarkTextOnGold,
          fontSize = 14.sp,
          lineHeight = 20.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.align(Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (onDeleteUserMessage != null) {
            Icon(
              imageVector = Icons.Filled.Delete,
              contentDescription = "حذف الرسالة",
              tint = SoftErrorRed.copy(alpha = 0.75f),
              modifier = Modifier
                .size(16.dp)
                .clickable(onClick = onDeleteUserMessage),
            )
            Spacer(modifier = Modifier.width(4.dp))
          }
          Text(
            text = formatSupportDate(bubble.createdAtIso),
            color = DarkTextOnGold.copy(alpha = 0.58f),
            fontSize = 10.sp,
          )
          if (isOutgoing) {
            Icon(
              imageVector = if (bubble.isRead) Icons.Filled.DoneAll else Icons.Filled.Done,
              contentDescription = if (bubble.isRead) "مقروءة" else "مرسلة",
              tint = if (bubble.isRead) Color(0xFF1E88E5) else DarkTextOnGold.copy(alpha = 0.5f),
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }
    }
  }
}

private fun formatSupportDate(iso: String): String {
  if (iso.isBlank()) return "الآن"
  return runCatching {
    DateTimeFormatter.ofPattern("MM/dd HH:mm")
      .withZone(ZoneId.systemDefault())
      .format(Instant.parse(iso))
  }.getOrDefault(iso.take(16))
}
