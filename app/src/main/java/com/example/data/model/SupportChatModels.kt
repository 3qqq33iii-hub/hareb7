package com.example.data.model

import com.example.data.remote.RegisteredUserProfile
import java.time.Instant

enum class SupportContactChannel {
  CHAT,
  WHATSAPP,
}

data class ManagedUserTarget(
  val firebaseUid: String? = null,
  val senderName: String = "",
  val phone: String = "",
  val email: String = "",
)

data class SupportReplyEntry(
  val text: String,
  val repliedAtIso: String = "",
)

data class SupportChatBubbleItem(
  val id: String,
  val sourceMessageId: String,
  val isFromAdmin: Boolean,
  val text: String,
  val createdAtIso: String,
  val isRead: Boolean,
)

data class SupportUserConversation(
  val threadKey: String,
  val firebaseUid: String?,
  val displayName: String,
  val phone: String,
  val email: String,
  val rawContactInfo: String,
  val unreadCount: Int,
  val unreadMessageIds: List<String>,
  val totalMessagesCount: Int,
  val lastMessagePreview: String,
  val lastActivityAtIso: String,
  val latestMessage: SupportMessageModel,
  val sourceMessages: List<SupportMessageModel>,
  val matchedUser: RegisteredUserProfile?,
  val chatItems: List<SupportChatBubbleItem>,
)

object SupportChatCodec {
  private const val MULTI_REPLY_PREFIX = "[[MH_CHAT_REPLIES]]"

  fun normalizeWhatsAppDigits(rawPhone: String): String {
    val digitsOnly = rawPhone.filter { it.isDigit() }
    return when {
      digitsOnly.startsWith("00") -> digitsOnly.drop(2)
      digitsOnly.startsWith("7") && digitsOnly.length == 9 -> "967$digitsOnly"
      else -> digitsOnly
    }
  }

  fun extractContactDetails(rawContact: String): Pair<String, String> {
    if (rawContact.isBlank()) return "" to ""
    val tokens =
      rawContact
        .split("•", "|", ",", ";", "\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    var phone = ""
    var email = ""
    for (token in tokens) {
      if (token.contains("@")) {
        if (email.isBlank()) email = token
      } else {
        val digits = token.filter { it.isDigit() }
        if (digits.length >= 6 && phone.isBlank()) {
          phone = token
        }
      }
    }
    if (email.isBlank() && rawContact.contains("@")) {
      email = rawContact.trim()
    }
    if (phone.isBlank() && email.isBlank()) {
      val digits = rawContact.filter { it.isDigit() }
      if (digits.length >= 6) {
        phone = rawContact.trim()
      }
    }
    return phone to email
  }

  fun composeContactInfo(phone: String, email: String): String {
    val cleanPhone = phone.trim()
    val cleanEmail = email.trim()
    return when {
      cleanPhone.isNotEmpty() && cleanEmail.isNotEmpty() &&
        !cleanPhone.equals(cleanEmail, ignoreCase = true) -> "$cleanPhone • $cleanEmail"
      cleanPhone.isNotEmpty() -> cleanPhone
      else -> cleanEmail
    }
  }

  fun parseSupportReplies(rawReply: String?, fallbackTimeIso: String?): List<SupportReplyEntry> {
    val trimmed = rawReply?.trim().orEmpty()
    if (trimmed.isEmpty()) return emptyList()
    if (!trimmed.startsWith(MULTI_REPLY_PREFIX)) {
      return listOf(SupportReplyEntry(text = trimmed, repliedAtIso = fallbackTimeIso.orEmpty()))
    }
    val payload = trimmed.removePrefix(MULTI_REPLY_PREFIX)
    val records = payload.split("\u001E").filter { it.isNotBlank() }
    val parsed =
      records.mapNotNull { record ->
        val parts = record.split("\u001F", limit = 2)
        val ts = if (parts.size == 2) unescapeField(parts[0]) else fallbackTimeIso.orEmpty()
        val text = unescapeField(if (parts.size == 2) parts[1] else parts[0]).trim()
        if (text.isEmpty()) null else SupportReplyEntry(text = text, repliedAtIso = ts)
      }
    return if (parsed.isNotEmpty()) parsed
    else listOf(SupportReplyEntry(text = trimmed, repliedAtIso = fallbackTimeIso.orEmpty()))
  }

  fun encodeSupportReplies(entries: List<SupportReplyEntry>): String {
    val clean = entries.mapNotNull { entry ->
      val text = entry.text.trim()
      if (text.isEmpty()) null else SupportReplyEntry(text = text, repliedAtIso = entry.repliedAtIso.trim())
    }
    if (clean.isEmpty()) return ""
    if (clean.size == 1) return clean.first().text
    val encoded =
      clean.joinToString("\u001E") { entry ->
        "${escapeField(entry.repliedAtIso)}\u001F${escapeField(entry.text)}"
      }
    return MULTI_REPLY_PREFIX + encoded
  }

  fun appendReplyToRaw(existingRaw: String?, existingFallbackTime: String?, newReply: String, newTimeIso: String): String {
    val cleanNew = newReply.trim()
    require(cleanNew.isNotEmpty()) { "أدخل نص الرد" }
    val existing = parseSupportReplies(existingRaw, existingFallbackTime)
    return encodeSupportReplies(existing + SupportReplyEntry(text = cleanNew, repliedAtIso = newTimeIso))
  }

  fun parseInstantMillis(iso: String?): Long {
    if (iso.isNullOrBlank()) return 0L
    return runCatching { Instant.parse(iso.trim()).toEpochMilli() }.getOrDefault(0L)
  }

  fun buildSupportChatItems(messages: List<SupportMessageModel>): List<SupportChatBubbleItem> {
    if (messages.isEmpty()) return emptyList()
    val chronologicalTickets =
      messages.sortedWith(
        compareBy<SupportMessageModel> { parseInstantMillis(it.createdAt) }.thenBy { it.createdAt }.thenBy { it.id }
      )
    val sortable = mutableListOf<Triple<Long, Int, SupportChatBubbleItem>>()
    var seq = 0
    for (ticket in chronologicalTickets) {
      val msgMillis = parseInstantMillis(ticket.createdAt)
      sortable.add(
        Triple(
          msgMillis,
          seq++,
          SupportChatBubbleItem(
            id = "u_${ticket.id}",
            sourceMessageId = ticket.id,
            isFromAdmin = false,
            text = ticket.message,
            createdAtIso = ticket.createdAt,
            isRead = ticket.isRead,
          ),
        )
      )
      val replies = parseSupportReplies(ticket.adminReply, ticket.repliedAt)
      replies.forEachIndexed { idx, reply ->
        val replyIso = reply.repliedAtIso.ifBlank { ticket.repliedAt ?: ticket.createdAt }
        val replyMillis = parseInstantMillis(replyIso).coerceAtLeast(msgMillis)
        sortable.add(
          Triple(
            replyMillis,
            seq++,
            SupportChatBubbleItem(
              id = "a_${ticket.id}_$idx",
              sourceMessageId = ticket.id,
              isFromAdmin = true,
              text = reply.text,
              createdAtIso = replyIso,
              isRead = true,
            ),
          )
        )
      }
    }
    return sortable
      .sortedWith(compareBy<Triple<Long, Int, SupportChatBubbleItem>> { it.first }.thenBy { it.second })
      .map { it.third }
  }

  fun findRegisteredUserForTarget(
    users: List<RegisteredUserProfile>,
    target: ManagedUserTarget,
  ): RegisteredUserProfile? {
    if (users.isEmpty()) return null
    val targetUid = target.firebaseUid?.trim().orEmpty()
    if (targetUid.isNotBlank()) {
      users.firstOrNull { it.firebaseUid == targetUid || it.id == targetUid }?.let { return it }
    }
    val targetEmail = target.email.trim()
    if (targetEmail.isNotBlank()) {
      users.firstOrNull { it.email.trim().equals(targetEmail, ignoreCase = true) }?.let { return it }
    }
    val targetDigits = normalizeWhatsAppDigits(target.phone)
    if (targetDigits.length >= 7) {
      users.firstOrNull {
        val userDigits = normalizeWhatsAppDigits(it.phone)
        userDigits.isNotBlank() && (userDigits == targetDigits || userDigits.endsWith(targetDigits) || targetDigits.endsWith(userDigits))
      }?.let { return it }
    }
    val targetName = target.senderName.trim()
    if (targetName.isNotBlank() && targetName != "مستخدم") {
      users.firstOrNull { it.fullName.trim().equals(targetName, ignoreCase = true) }?.let { return it }
    }
    return null
  }

  fun groupSupportConversations(
    messages: List<SupportMessageModel>,
    registeredUsers: List<RegisteredUserProfile>,
  ): List<SupportUserConversation> {
    if (messages.isEmpty()) return emptyList()

    val grouped =
      messages.groupBy { msg ->
        val uid = msg.userId?.trim().orEmpty()
        if (uid.isNotBlank()) {
          "uid:$uid"
        } else {
          val (phone, email) = extractContactDetails(msg.phoneOrEmail)
          val phoneKey = normalizeWhatsAppDigits(phone)
          val fallbackKey =
            when {
              phoneKey.length >= 6 -> "phone:$phoneKey"
              email.isNotBlank() -> "email:${email.lowercase()}"
              msg.phoneOrEmail.isNotBlank() -> "raw:${msg.phoneOrEmail.trim().lowercase()}"
              else -> "name:${msg.senderName.trim().lowercase()}"
            }
          "guest:$fallbackKey"
        }
      }

    return grouped.map { (threadKey, threadMessages) ->
      val orderedDescending =
        threadMessages.sortedWith(
          compareByDescending<SupportMessageModel> { parseInstantMillis(it.createdAt) }
            .thenByDescending { it.createdAt }
        )
      val latest = orderedDescending.first()
      val uid = orderedDescending.firstNotNullOfOrNull { it.userId?.takeIf { id -> id.isNotBlank() } }

      var parsedPhone = ""
      var parsedEmail = ""
      for (m in orderedDescending) {
        val (p, e) = extractContactDetails(m.phoneOrEmail)
        if (parsedPhone.isBlank() && p.isNotBlank()) parsedPhone = p
        if (parsedEmail.isBlank() && e.isNotBlank()) parsedEmail = e
        if (parsedPhone.isNotBlank() && parsedEmail.isNotBlank()) break
      }
      val fallbackName =
        orderedDescending
          .map { it.senderName.trim() }
          .firstOrNull { it.isNotBlank() && it != "مستخدم" }
          ?: latest.senderName.trim().ifBlank { "مستخدم" }

      val matchedUser =
        findRegisteredUserForTarget(
          registeredUsers,
          ManagedUserTarget(
            firebaseUid = uid,
            senderName = fallbackName,
            phone = parsedPhone,
            email = parsedEmail,
          ),
        )

      val fullName = matchedUser?.fullName?.trim()?.takeIf { it.isNotBlank() } ?: fallbackName
      val finalPhone = parsedPhone.ifBlank { matchedUser?.phone?.trim().orEmpty() }
      val finalEmail = parsedEmail.ifBlank { matchedUser?.email?.trim().orEmpty() }
      val chatItems = buildSupportChatItems(threadMessages)
      val lastBubble = chatItems.lastOrNull()
      val unreadIds = threadMessages.filter { !it.isRead }.map { it.id }

      SupportUserConversation(
        threadKey = threadKey,
        firebaseUid = uid ?: matchedUser?.firebaseUid?.takeIf { it.isNotBlank() },
        displayName = fullName,
        phone = finalPhone,
        email = finalEmail,
        rawContactInfo = latest.phoneOrEmail,
        unreadCount = unreadIds.size,
        unreadMessageIds = unreadIds,
        totalMessagesCount = chatItems.size,
        lastMessagePreview = lastBubble?.text ?: latest.message,
        lastActivityAtIso = lastBubble?.createdAtIso?.ifBlank { latest.createdAt } ?: latest.createdAt,
        latestMessage = latest,
        sourceMessages = threadMessages,
        matchedUser = matchedUser,
        chatItems = chatItems,
      )
    }.sortedWith(
      compareByDescending<SupportUserConversation> { it.unreadCount > 0 }
        .thenByDescending { parseInstantMillis(it.lastActivityAtIso) }
        .thenByDescending { it.unreadCount }
    )
  }

  private fun escapeField(value: String): String =
    value.replace("\\", "\\\\").replace("\u001E", "\\e").replace("\u001F", "\\f")

  private fun unescapeField(value: String): String {
    val sb = StringBuilder(value.length)
    var i = 0
    while (i < value.length) {
      val ch = value[i]
      if (ch == '\\' && i + 1 < value.length) {
        when (value[i + 1]) {
          '\\' -> sb.append('\\')
          'e' -> sb.append('\u001E')
          'f' -> sb.append('\u001F')
          else -> {
            sb.append('\\').append(value[i + 1])
          }
        }
        i += 2
      } else {
        sb.append(ch)
        i += 1
      }
    }
    return sb.toString()
  }
}
