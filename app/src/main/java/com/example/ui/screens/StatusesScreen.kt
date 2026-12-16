package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.StoreStatusModel
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.time.Instant
import kotlin.math.max
import kotlin.math.roundToInt

internal data class UserStatusGroup(
  val userId: String,
  val authorName: String,
  val statuses: List<StoreStatusModel>,
) {
  val allSeen: Boolean get() = statuses.all { it.isSeen }
  val hasUnseen: Boolean get() = statuses.any { !it.isSeen }
  val previewStatus: StoreStatusModel get() = statuses.firstOrNull { !it.isSeen } ?: statuses.last()
  val totalViews: Int get() = statuses.sumOf { it.viewsCount }
}

internal fun groupStoreStatuses(statuses: List<StoreStatusModel>): List<UserStatusGroup> =
  statuses
    .groupBy { it.userId.ifBlank { it.id } }
    .entries
    .map { (uid, list) ->
      val chronological = list.sortedBy { it.createdAt }
      UserStatusGroup(
        userId = uid,
        authorName = chronological.lastOrNull()?.authorName?.ifBlank { "معلن" } ?: "معلن",
        statuses = chronological,
      )
    }
    .sortedWith(
      compareByDescending<UserStatusGroup> { it.hasUnseen }
        .thenByDescending { it.statuses.lastOrNull()?.createdAt.orEmpty() }
    )

@Composable
fun StatusesScreen(
  uiState: StoreUiState,
  onRefresh: () -> Unit,
  onPublishStatus: (String, ByteArray?, String, () -> Unit) -> Unit,
  onDeleteStatus: (String) -> Unit,
  onViewStatus: (String) -> Unit,
  onRequireLogin: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showComposeDialog by remember { mutableStateOf(false) }
  var viewingUserId by remember { mutableStateOf<String?>(null) }

  val statusGroups = remember(uiState.statuses) {
    groupStoreStatuses(uiState.statuses)
  }

  val activeViewingGroup = viewingUserId?.let { uid ->
    statusGroups.firstOrNull { it.userId == uid }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SandGoldBackground)
      .testTag("statuses_screen"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(DarkPetrolGreen)
        .statusBarsPadding()
        .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("الحالات", color = WhiteText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
          Text(
            "تحديثات وصور البائعين خلال 24 ساعة",
            color = WhiteText.copy(alpha = 0.85f),
            fontSize = 12.sp,
          )
        }
        IconButton(
          onClick = onRefresh,
          modifier = Modifier.size(48.dp).testTag("refresh_statuses_button"),
        ) {
          Icon(Icons.Filled.Refresh, contentDescription = "تحديث الحالات", tint = WhiteText)
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when {
        uiState.isLoadingStatuses && uiState.statuses.isEmpty() -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = DarkPetrolGreen)
          }
        }
        !uiState.statusError.isNullOrBlank() && uiState.statuses.isEmpty() -> {
          Box(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            StatusNoticeCard(
              message = uiState.statusError,
              actionLabel = "إعادة المحاولة",
              onAction = onRefresh,
            )
          }
        }
        statusGroups.isEmpty() -> {
          Box(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            contentAlignment = Alignment.TopCenter,
          ) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = CreamGoldSelected,
              border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  "لا توجد حالات منشورة حالياً",
                  color = DarkPetrolGreen,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  "شارك عروضك وصور منتجاتك السريعة مع المتابعين لمدة 24 ساعة.",
                  color = DarkTextOnGold,
                  fontSize = 13.sp,
                  textAlign = TextAlign.Center,
                )
                Button(
                  onClick = {
                    if (!uiState.isAuthenticated) onRequireLogin() else showComposeDialog = true
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("empty_add_status_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, tint = WhiteText)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("إضافة أول حالة", color = WhiteText, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
        else -> {
          LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize().testTag("statuses_grid"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            item(span = { GridItemSpan(3) }) {
              val unseenUsersCount = statusGroups.count { it.hasUnseen }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = if (unseenUsersCount > 0) "حالات جديدة ($unseenUsersCount)" else "جميع الحالات (${statusGroups.size})",
                  color = DarkPetrolGreen,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "اضغط على الدائرة لعرض الحالة",
                  color = Color(0xFF64748B),
                  fontSize = 12.sp,
                )
              }
            }

            items(statusGroups, key = { it.userId }) { group ->
              val isOwner = uiState.currentUserId != null && uiState.currentUserId == group.userId
              UserStatusBubbleItem(
                group = group,
                isOwner = isOwner,
                onClick = { viewingUserId = group.userId },
              )
            }
          }
        }
      }

      FloatingActionButton(
        onClick = {
          if (!uiState.isAuthenticated) onRequireLogin() else showComposeDialog = true
        },
        containerColor = DarkPetrolGreen,
        contentColor = WhiteText,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("add_status_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "إضافة حالة جديدة")
      }
    }
  }

  if (showComposeDialog) {
    ComposeStatusDialog(
      isPublishing = uiState.isPublishingStatus,
      onDismiss = { if (!uiState.isPublishingStatus) showComposeDialog = false },
      onPublish = { caption, imageBytes, bgHex ->
        onPublishStatus(caption, imageBytes, bgHex) {
          showComposeDialog = false
        }
      },
    )
  }

  activeViewingGroup?.let { group ->
    val isOwner = uiState.currentUserId != null && uiState.currentUserId == group.userId
    val canDelete = isOwner || uiState.canDeleteAnyStatus
    StatusFullViewerDialog(
      group = group,
      isOwner = isOwner,
      canDelete = canDelete,
      onStatusViewed = onViewStatus,
      onDeleteStatus = { statusId ->
        if (group.statuses.size <= 1) {
          viewingUserId = null
        }
        onDeleteStatus(statusId)
      },
      onDismiss = { viewingUserId = null },
    )
  }
}

@Composable
private fun UserStatusBubbleItem(
  group: UserStatusGroup,
  isOwner: Boolean,
  onClick: () -> Unit,
) {
  val preview = group.previewStatus
  val bgColor = runCatching { Color(android.graphics.Color.parseColor(preview.backgroundColor)) }
    .getOrDefault(DarkPetrolGreen)

  val activeBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF00B4D8), Color(0xFF0077B6), Color(0xFF14B8A6)),
  )
  val seenBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF9E9E9E), Color(0xFFBDBDBD)),
  )

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 4.dp)
      .testTag("status_bubble_${group.userId}"),
  ) {
    Box(
      modifier = Modifier.size(84.dp),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
        val strokeWidth = 3.2.dp.toPx()
        val count = group.statuses.size.coerceAtLeast(1)
        if (count == 1) {
          drawArc(
            brush = if (group.allSeen) seenBrush else activeBrush,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
        } else {
          val gapDeg = 8f
          val sweepPerItem = (360f - gapDeg * count) / count
          group.statuses.forEachIndexed { idx, item ->
            val start = -90f + idx * (sweepPerItem + gapDeg) + gapDeg / 2f
            drawArc(
              brush = if (item.isSeen) seenBrush else activeBrush,
              startAngle = start,
              sweepAngle = sweepPerItem.coerceAtLeast(6f),
              useCenter = false,
              style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(CircleShape)
          .background(SandGoldBackground)
          .padding(2.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (!preview.imageUrl.isNullOrBlank()) {
          AsyncImage(
            model = preview.imageUrl,
            contentDescription = group.authorName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(CircleShape),
          )
        } else {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .clip(CircleShape)
              .background(bgColor)
              .padding(6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = preview.caption.ifBlank { group.authorName },
              color = WhiteText,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      if (group.statuses.size > 1) {
        Surface(
          color = DarkPetrolGreen,
          shape = CircleShape,
          border = BorderStroke(1.5.dp, SandGoldBackground),
          modifier = Modifier.align(Alignment.BottomEnd),
        ) {
          Text(
            text = "${group.statuses.size}",
            color = WhiteText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = if (isOwner) "حالتي" else group.authorName,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold,
      color = Color(0xFF1E293B),
      textAlign = TextAlign.Center,
    )

    if (isOwner) {
      Spacer(modifier = Modifier.height(3.dp))
      Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("owner_bubble_views_${group.userId}"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Visibility,
          contentDescription = "عدد المشاهدات",
          tint = Color(0xFF757575),
          modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "${group.totalViews}",
          fontSize = 11.sp,
          color = Color(0xFF757575),
          fontWeight = FontWeight.Medium,
        )
      }
    }
  }
}

@Composable
private fun ComposeStatusDialog(
  isPublishing: Boolean,
  onDismiss: () -> Unit,
  onPublish: (String, ByteArray?, String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var caption by remember { mutableStateOf("") }
  var selectedImageBytes by remember { mutableStateOf<ByteArray?>(null) }
  var selectedBgColor by remember { mutableStateOf("#1B4D46") }
  var localError by remember { mutableStateOf<String?>(null) }
  var isProcessingImage by remember { mutableStateOf(false) }

  val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isProcessingImage = true
        localError = null
        try {
          selectedImageBytes = withContext(Dispatchers.IO) { compressStatusPhoto(context, uri) }
        } catch (e: Exception) {
          localError = e.message ?: "تعذر معالجة الصورة"
        } finally {
          isProcessingImage = false
        }
      }
    }
  }

  val colorOptions = listOf("#1B4D46", "#6A1B9A", "#1565C0", "#C62828", "#2E7D32", "#4E342E")

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = CreamGoldSelected,
    title = { Text("نشر حالة جديدة (24 ساعة)", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = caption,
          onValueChange = { if (it.length <= 400) caption = it },
          label = { Text("اكتب نص الحالة أو وصف الصورة") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("status_caption_input"),
        )

        if (selectedImageBytes != null) {
          Box(modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp))) {
            AsyncImage(
              model = selectedImageBytes,
              contentDescription = "معاينة صورة الحالة",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            IconButton(
              onClick = { selectedImageBytes = null },
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(36.dp)
                .background(Color.Black.copy(alpha = 0.55f), CircleShape),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "إزالة الصورة", tint = WhiteText, modifier = Modifier.size(18.dp))
            }
          }
        } else {
          Text("لون خلفية الحالة النصية:", color = DarkTextOnGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            colorOptions.forEach { hex ->
              val c = Color(android.graphics.Color.parseColor(hex))
              val selected = selectedBgColor == hex
              Box(
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(c)
                  .border(if (selected) 3.dp else 1.dp, if (selected) DarkTextOnGold else Color.White, CircleShape)
                  .clickable { selectedBgColor = hex },
              )
            }
          }
        }

        OutlinedButton(
          onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
          enabled = !isPublishing && !isProcessingImage,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pick_status_image_button"),
        ) {
          Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = DarkPetrolGreen)
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isProcessingImage) "جارٍ تجهيز الصورة..." else "اختيار صورة من الجهاز", color = DarkPetrolGreen)
        }

        localError?.let { Text(it, color = SoftErrorRed, fontSize = 12.sp) }
      }
    },
    confirmButton = {
      Button(
        onClick = { onPublish(caption, selectedImageBytes, selectedBgColor) },
        enabled = !isPublishing && !isProcessingImage && (caption.isNotBlank() || selectedImageBytes != null),
        colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
        modifier = Modifier.testTag("publish_status_button"),
      ) {
        if (isPublishing) CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        else Text("نشر الحالة", color = WhiteText, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isPublishing) {
        Text("إلغاء", color = DarkPetrolGreen)
      }
    },
  )
}

@Composable
private fun StatusFullViewerDialog(
  group: UserStatusGroup,
  isOwner: Boolean,
  canDelete: Boolean,
  onStatusViewed: (String) -> Unit,
  onDeleteStatus: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val initialIndex = remember(group.userId) {
    val firstUnseen = group.statuses.indexOfFirst { !it.isSeen }
    if (firstUnseen >= 0) firstUnseen else 0
  }
  var currentIndex by remember(group.userId) { mutableIntStateOf(initialIndex) }
  val safeIndex = currentIndex.coerceIn(0, (group.statuses.size - 1).coerceAtLeast(0))
  val status = group.statuses.getOrNull(safeIndex) ?: return

  val progress = remember { Animatable(0f) }

  LaunchedEffect(status.id) {
    onStatusViewed(status.id)
  }

  LaunchedEffect(safeIndex, status.id, group.statuses.size) {
    progress.snapTo(0f)
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 5000, easing = LinearEasing),
    )
    if (safeIndex + 1 < group.statuses.size) {
      currentIndex = safeIndex + 1
    } else {
      onDismiss()
    }
  }

  val bgColor = runCatching { Color(android.graphics.Color.parseColor(status.backgroundColor)) }
    .getOrDefault(DarkPetrolGreen)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(if (status.imageUrl.isNullOrBlank()) bgColor else Color.Black)
        .pointerInput(safeIndex, group.statuses.size) {
          detectTapGestures { offset ->
            // In RTL Arabic: right side goes back to previous status; center/left advances to next.
            val tapRightBackZone = offset.x > size.width * 0.72f
            if (tapRightBackZone && safeIndex > 0) {
              currentIndex = safeIndex - 1
            } else if (safeIndex + 1 < group.statuses.size) {
              currentIndex = safeIndex + 1
            } else {
              onDismiss()
            }
          }
        }
        .testTag("status_story_viewer"),
    ) {
      if (!status.imageUrl.isNullOrBlank()) {
        AsyncImage(
          model = status.imageUrl,
          contentDescription = status.caption.ifBlank { "عرض الحالة" },
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Text(
          text = status.caption,
          color = WhiteText,
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          modifier = Modifier.align(Alignment.Center).padding(28.dp),
        )
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 12.dp, vertical = 10.dp)
          .align(Alignment.TopCenter),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          group.statuses.forEachIndexed { idx, _ ->
            val barFill = when {
              idx < safeIndex -> 1f
              idx == safeIndex -> progress.value
              else -> 0f
            }
            Box(
              modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.32f)),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxHeight()
                  .fillMaxWidth(barFill)
                  .background(Color.White),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(group.authorName, color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
              if (group.statuses.size > 1) {
                Text(
                  text = "${safeIndex + 1}/${group.statuses.size}",
                  color = WhiteText.copy(alpha = 0.75f),
                  fontSize = 12.sp,
                )
              }
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(formatStatusAge(status.createdAt), color = WhiteText.copy(alpha = 0.8f), fontSize = 12.sp)
              if (isOwner) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.testTag("owner_viewer_views_${status.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = "المشاهدات",
                    tint = WhiteText.copy(alpha = 0.9f),
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "${status.viewsCount} مشاهدة",
                    color = WhiteText.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canDelete) {
              IconButton(
                onClick = { onDeleteStatus(status.id) },
                modifier = Modifier
                  .size(48.dp)
                  .background(SoftErrorRed.copy(alpha = 0.85f), CircleShape)
                  .testTag("delete_status_${status.id}"),
              ) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف الحالة", tint = WhiteText)
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = WhiteText)
            }
          }
        }
      }

      if (!status.imageUrl.isNullOrBlank() && status.caption.isNotBlank()) {
        Surface(
          color = Color.Black.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
        ) {
          Text(
            text = status.caption,
            color = WhiteText,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(18.dp),
          )
        }
      }
    }
  }
}

private fun formatStatusAge(createdIso: String): String {
  if (createdIso.isBlank()) return "الآن"
  return runCatching {
    val diff = Duration.between(Instant.parse(createdIso), Instant.now())
    val mins = diff.toMinutes().coerceAtLeast(0)
    when {
      mins < 1 -> "الآن"
      mins < 60 -> "منذ $mins دقيقة"
      else -> "منذ ${diff.toHours()} ساعة"
    }
  }.getOrDefault("حديثاً")
}

private fun compressStatusPhoto(context: Context, uri: Uri): ByteArray {
  val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    ?: throw IllegalArgumentException("تعذر قراءة الصورة")
  require(raw.isNotEmpty() && raw.size <= 12 * 1024 * 1024) { "اختر صورة لا تتجاوز 12 ميغابايت" }
  val orientation = runCatching {
    ExifInterface(ByteArrayInputStream(raw))
      .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
  }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
  require(bounds.outWidth > 0 && bounds.outHeight > 0) { "ملف الصورة غير صالح" }
  var sample = 1
  while (bounds.outWidth / sample > 1440 || bounds.outHeight / sample > 1440) sample *= 2
  val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample })
    ?: throw IllegalArgumentException("تعذر قراءة الصورة")

  val matrix = Matrix()
  when (orientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
  }
  val oriented = if (!matrix.isIdentity) {
    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
      if (it !== decoded) decoded.recycle()
    }
  } else decoded

  val maxDim = max(oriented.width, oriented.height)
  val scaled = if (maxDim > 1080) {
    val ratio = 1080f / maxDim
    Bitmap.createScaledBitmap(
      oriented,
      (oriented.width * ratio).roundToInt().coerceAtLeast(1),
      (oriented.height * ratio).roundToInt().coerceAtLeast(1),
      true,
    ).also { if (it !== oriented) oriented.recycle() }
  } else oriented

  val out = ByteArrayOutputStream()
  scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
  scaled.recycle()
  return out.toByteArray()
}
