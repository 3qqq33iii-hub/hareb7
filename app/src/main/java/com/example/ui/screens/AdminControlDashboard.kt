package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AppDisplaySettings
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.ManagedUserTarget
import com.example.data.model.StaffPermissionKey
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.SupportChatCodec
import com.example.data.remote.RegisteredUserProfile
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.HeroHeaderLight
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SliderGray
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
internal fun AdminControlDashboard(
  role: String,
  currentUserId: String?,
  registeredUsers: List<RegisteredUserProfile>,
  isLoadingRegisteredUsers: Boolean,
  registeredUsersError: String?,
  isManagingUser: Boolean,
  userManagementFeedback: String?,
  onRefreshRegisteredUsers: () -> Unit,
  onAssignUserRole: (String, String?) -> Unit,
  onUpdateUserRestrictions: (String, String, Boolean, Boolean, Boolean) -> Unit,
  onDeleteUser: (String, String, String, () -> Unit) -> Unit,
  onClearUserManagementFeedback: () -> Unit,
  onSetUserVerifiedBadge: (String, Boolean) -> Unit = { _, _ -> },
  categoryFrameSettings: List<CategoryFrameSetting>,
  isSavingCategoryFrame: Boolean,
  categoryFrameFeedback: String?,
  onSaveCategoryFrame: (String, ByteArray?, String, Int, Int, String, Int) -> Unit,
  onResetCategoryFrame: (String) -> Unit,
  displaySettings: AppDisplaySettings,
  isSavingDisplaySettings: Boolean,
  displaySettingsFeedback: String?,
  onSaveDisplaySettings: (AppDisplaySettings) -> Unit,
  onSaveHeaderBackground: (ByteArray?, String, Boolean) -> Unit = { _, _, _ -> },
  staffPermissions: StaffPermissionsConfig = StaffPermissionsConfig(),
  isSavingStaffPermissions: Boolean = false,
  staffPermissionsFeedback: String? = null,
  onSaveStaffPermissions: (StaffPermissionsConfig) -> Unit = {},
  pendingManagedUserTarget: ManagedUserTarget? = null,
  onConsumePendingManagedUser: () -> Unit = {},
  onNotifyMessage: (String) -> Unit = {},
  onOpenUserAds: (String, String, String) -> Unit = { _, _, _ -> },
) {
  var menuExpanded by remember { mutableStateOf(true) }
  var selectedSection by remember { mutableStateOf<String?>(null) }

  val isGeneralAdmin = role == "admin"
  val canViewUsers = isGeneralAdmin || staffPermissions.hasRolePermission(role, StaffPermissionKey.VIEW_USERS)
  val canDeleteAds = isGeneralAdmin || staffPermissions.hasRolePermission(role, StaffPermissionKey.DELETE_ADS)
  val canManageRoles = isGeneralAdmin || staffPermissions.hasRolePermission(role, StaffPermissionKey.MANAGE_ROLES)
  val canManageVerifiedBadge = isGeneralAdmin || staffPermissions.hasRolePermission(role, StaffPermissionKey.MANAGE_VERIFIED_BADGE)
  val canManageRestrictions = isGeneralAdmin || staffPermissions.hasRolePermission(role, StaffPermissionKey.MANAGE_RESTRICTIONS)
  val canDeleteUsers = isGeneralAdmin || staffPermissions.hasRolePermission(role, StaffPermissionKey.DELETE_USERS)
  val canManageAppearance = isGeneralAdmin || staffPermissions.hasRolePermission(role, StaffPermissionKey.MANAGE_APPEARANCE)

  LaunchedEffect(pendingManagedUserTarget, canViewUsers) {
    if (pendingManagedUserTarget != null && canViewUsers) {
      selectedSection = "users"
      menuExpanded = false
    }
  }

  LaunchedEffect(selectedSection, isGeneralAdmin, canViewUsers, canManageAppearance) {
    val invalidSelection = when (selectedSection) {
      "users" -> !canViewUsers
      "staff_permissions" -> !isGeneralAdmin
      "display", "header_bg", "frames", "ad_cards" -> !canManageAppearance
      else -> false
    }
    if (invalidSelection) {
      selectedSection = null
      menuExpanded = true
    }
  }

  BackHandler(enabled = selectedSection != null) {
    selectedSection = null
    menuExpanded = true
  }

  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("admin_control_dashboard"),
    shape = RoundedCornerShape(18.dp),
    color = CreamGoldSelected,
    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.22f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("لوحة تحكم الإدارة", color = DarkPetrolGreen, fontSize = 19.sp, fontWeight = FontWeight.Bold)
          Text(
            when (role) {
              "admin" -> "الأدمن العام — جميع الصلاحيات"
              "supervisor" -> "لوحة المشرف"
              "assistant" -> "لوحة المساعد"
              else -> "لوحة المراقب"
            },
            color = DarkTextOnGold,
            fontSize = 12.sp,
          )
        }
        IconButton(onClick = {
          if (selectedSection != null) {
            selectedSection = null
            menuExpanded = true
          } else {
            menuExpanded = !menuExpanded
          }
        }) {
          Icon(
            imageVector = if (selectedSection == null) Icons.Filled.Menu else Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = if (selectedSection == null) "عرض أقسام الإدارة" else "العودة إلى أقسام الإدارة",
            tint = DarkPetrolGreen,
          )
        }
      }

      if (selectedSection == null && menuExpanded) {
        Text("اختر القسم الذي تريد إدارته:", color = DarkTextOnGold, fontSize = 13.sp)
        if (canViewUsers) {
          DashboardMenuItem(
            title = "قائمة المستخدمين (بأرقام تسلسلية)",
            description = "استعراض المسجلين وإدارة الصلاحيات والتقييد والحذف عند الضغط على المستخدم",
            testTag = "admin_menu_users",
            onClick = {
              selectedSection = "users"
              menuExpanded = false
              onRefreshRegisteredUsers()
            },
          )
        }
        if (isGeneralAdmin) {
          DashboardMenuItem(
            title = "تحديد صلاحية الإداريين",
            description = "تحديد وتأكيد صلاحيات المشرف والمراقب والمساعد في لوحة التحكم والتطبيق",
            testTag = "admin_menu_staff_permissions",
            onClick = {
              selectedSection = "staff_permissions"
              menuExpanded = false
            },
          )
        }
        if (canManageAppearance) {
          DashboardMenuItem(
            title = "إعدادات الشريط المتحرك",
            description = "تعديل نص الشريط وحجمه وألوانه وإطارِه وسرعة حركته",
            testTag = "admin_menu_display",
            onClick = { selectedSection = "display"; menuExpanded = false },
          )
          DashboardMenuItem(
            title = "إدارة الترويسة والخلفية",
            description = "رفع صورة للترويسة وتنسيق أبعادها تلقائياً أو اختيار لون الخلفية",
            testTag = "admin_menu_header_bg",
            onClick = { selectedSection = "header_bg"; menuExpanded = false },
          )
          DashboardMenuItem(
            title = "إدارة إطارات الأقسام",
            description = "تعديل الإطار وخلفيته المعروضة على بطاقات الأقسام",
            testTag = "admin_menu_frames",
            onClick = { selectedSection = "frames"; menuExpanded = false },
          )
          DashboardMenuItem(
            title = "مظهر وإطارات البطاقات الإعلانية",
            description = "تغيير لون البطاقات وإضافة إطارات مفردة ومزدوجة بألوان فسفورية أو مخصصة",
            testTag = "admin_menu_ad_cards",
            onClick = { selectedSection = "ad_cards"; menuExpanded = false },
          )
        }
        if (!canViewUsers && !isGeneralAdmin && !canManageAppearance) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
          ) {
            Text(
              text = "لا توجد أقسام مفعلة لهذه الرتبة حالياً في لوحة التحكم. راجع الأدمن العام لتحديد الصلاحيات المطلوبة.",
              color = DarkTextOnGold,
              fontSize = 13.sp,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }

      if (selectedSection == null && !menuExpanded) {
        Text("القائمة مخفية. اضغط على زر الثلاثة خطوط لعرض أقسام الإدارة.", color = DarkTextOnGold, fontSize = 13.sp)
      }

      when (selectedSection) {
        "users" -> if (canViewUsers) {
          RegisteredUsersAdminPanel(
            viewerRole = role,
            currentUserId = currentUserId,
            users = registeredUsers,
            isLoading = isLoadingRegisteredUsers,
            errorMessage = registeredUsersError,
            isManagingUser = isManagingUser,
            userManagementFeedback = userManagementFeedback,
            canDeleteAds = canDeleteAds,
            canManageRoles = canManageRoles,
            canManageVerifiedBadge = canManageVerifiedBadge,
            canManageRestrictions = canManageRestrictions,
            canDeleteUsers = canDeleteUsers,
            onRefresh = onRefreshRegisteredUsers,
            onAssignUserRole = onAssignUserRole,
            onUpdateUserRestrictions = onUpdateUserRestrictions,
            onDeleteUser = onDeleteUser,
            onClearFeedback = onClearUserManagementFeedback,
            onSetVerifiedBadge = onSetUserVerifiedBadge,
            pendingManagedUserTarget = pendingManagedUserTarget,
            onConsumePendingManagedUser = onConsumePendingManagedUser,
            onNotifyMessage = onNotifyMessage,
            onOpenUserAds = onOpenUserAds,
          )
        }
        "staff_permissions" -> if (isGeneralAdmin) {
          StaffPermissionsAdminPanel(
            config = staffPermissions,
            isSaving = isSavingStaffPermissions,
            feedback = staffPermissionsFeedback,
            onSave = onSaveStaffPermissions,
          )
        }
        "display" -> if (canManageAppearance) {
          DisplaySettingsAdminPanel(
            settings = displaySettings,
            isSaving = isSavingDisplaySettings,
            feedback = displaySettingsFeedback,
            onSave = onSaveDisplaySettings,
          )
        }
        "header_bg" -> if (canManageAppearance) {
          HeaderBackgroundAdminPanel(
            settings = displaySettings,
            isSaving = isSavingDisplaySettings,
            feedback = displaySettingsFeedback,
            onSaveHeaderBackground = onSaveHeaderBackground,
          )
        }
        "frames" -> if (canManageAppearance) {
          CategoryFrameAdminPanel(
            settings = categoryFrameSettings,
            isSaving = isSavingCategoryFrame,
            feedback = categoryFrameFeedback,
            onSave = onSaveCategoryFrame,
            onReset = onResetCategoryFrame,
          )
        }
        "ad_cards" -> if (canManageAppearance) {
          AdCardsAppearanceAdminPanel(
            settings = displaySettings,
            isSaving = isSavingDisplaySettings,
            feedback = displaySettingsFeedback,
            onSave = onSaveDisplaySettings,
          )
        }
      }
    }
  }
}

@Composable
private fun RegisteredUsersAdminPanel(
  viewerRole: String,
  currentUserId: String?,
  users: List<RegisteredUserProfile>,
  isLoading: Boolean,
  errorMessage: String?,
  isManagingUser: Boolean,
  userManagementFeedback: String?,
  canDeleteAds: Boolean,
  canManageRoles: Boolean,
  canManageVerifiedBadge: Boolean,
  canManageRestrictions: Boolean,
  canDeleteUsers: Boolean,
  onRefresh: () -> Unit,
  onAssignUserRole: (String, String?) -> Unit,
  onUpdateUserRestrictions: (String, String, Boolean, Boolean, Boolean) -> Unit,
  onDeleteUser: (String, String, String, () -> Unit) -> Unit,
  onClearFeedback: () -> Unit,
  onSetVerifiedBadge: (String, Boolean) -> Unit,
  pendingManagedUserTarget: ManagedUserTarget? = null,
  onConsumePendingManagedUser: () -> Unit = {},
  onNotifyMessage: (String) -> Unit = {},
  onOpenUserAds: (String, String, String) -> Unit = { _, _, _ -> },
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedUserKey by remember { mutableStateOf<String?>(null) }
  val numberedUsers = remember(users) {
    users.mapIndexed { index, profile -> (index + 1) to profile }
  }

  LaunchedEffect(pendingManagedUserTarget, users, isLoading, errorMessage) {
    val target = pendingManagedUserTarget ?: return@LaunchedEffect
    if (isLoading && users.isEmpty()) return@LaunchedEffect
    if (!errorMessage.isNullOrBlank() && users.isEmpty()) {
      onConsumePendingManagedUser()
      return@LaunchedEffect
    }
    val matched = SupportChatCodec.findRegisteredUserForTarget(users, target)
    if (matched != null) {
      onClearFeedback()
      selectedUserKey = matched.id.ifBlank { matched.firebaseUid }
      onConsumePendingManagedUser()
    } else if (!isLoading) {
      searchQuery = target.phone.ifBlank { target.email.ifBlank { target.senderName } }
      selectedUserKey = null
      onNotifyMessage("المرسل غير مسجل كحساب عضو في قائمة المستخدمين")
      onConsumePendingManagedUser()
    }
  }
  val selectedEntry = remember(numberedUsers, selectedUserKey) {
    selectedUserKey?.let { key ->
      numberedUsers.firstOrNull { (_, user) ->
        (user.id.ifBlank { user.firebaseUid }) == key
      }
    }
  }

  if (selectedEntry != null) {
    BackHandler {
      selectedUserKey = null
      onClearFeedback()
    }
    UserManagementDetailView(
      serialNumber = selectedEntry.first,
      user = selectedEntry.second,
      viewerRole = viewerRole,
      currentUserId = currentUserId,
      isBusy = isManagingUser,
      feedback = userManagementFeedback,
      canDeleteAds = canDeleteAds,
      canManageRoles = canManageRoles,
      canManageVerifiedBadge = canManageVerifiedBadge,
      canManageRestrictions = canManageRestrictions,
      canDeleteUsers = canDeleteUsers,
      onBack = {
        selectedUserKey = null
        onClearFeedback()
      },
      onAssignRole = onAssignUserRole,
      onUpdateRestrictions = onUpdateUserRestrictions,
      onDeleteUser = { firebaseUid, profileId, email ->
        onDeleteUser(firebaseUid, profileId, email) {
          selectedUserKey = null
        }
      },
      onSetVerifiedBadge = onSetVerifiedBadge,
      onOpenUserAds = onOpenUserAds,
    )
    return
  }

  val cleanQuery = searchQuery.trim()
  val filteredUsers = remember(numberedUsers, cleanQuery) {
    if (cleanQuery.isBlank()) {
      numberedUsers
    } else {
      numberedUsers.filter { (_, user) ->
        user.fullName.contains(cleanQuery, ignoreCase = true) ||
          user.email.contains(cleanQuery, ignoreCase = true) ||
          user.phone.contains(cleanQuery, ignoreCase = true)
      }
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "قائمة المستخدمين (بأرقام تسلسلية)",
          color = DarkPetrolGreen,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "إجمالي المستخدمين: ${users.size} — اضغط على أي مستخدم لإدارته",
          color = DarkTextOnGold,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
        )
      }
      if (isLoading) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = DarkPetrolGreen, strokeWidth = 2.5.dp)
      } else {
        IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "تحديث قائمة المستخدمين",
            tint = DarkPetrolGreen,
          )
        }
      }
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      label = { Text("بحث بالاسم أو البريد أو الجوال") },
      leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DarkPetrolGreen) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    if (!errorMessage.isNullOrBlank()) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SoftErrorRed.copy(alpha = 0.4f)),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(errorMessage, color = SoftErrorRed, fontSize = 13.sp)
          Button(
            onClick = onRefresh,
            colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("إعادة المحاولة", color = WhiteText)
          }
        }
      }
    } else if (filteredUsers.isEmpty() && !isLoading) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
      ) {
        Text(
          text = if (cleanQuery.isBlank()) "لا يوجد مستخدمون مسجلون بعد." else "لا توجد نتائج مطابقة للبحث.",
          color = DarkTextOnGold,
          fontSize = 13.sp,
          modifier = Modifier.padding(14.dp),
        )
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        filteredUsers.forEach { (serialNumber, user) ->
          RegisteredUserRowCard(
            serialNumber = serialNumber,
            user = user,
            onClick = {
              onClearFeedback()
              selectedUserKey = user.id.ifBlank { user.firebaseUid }
            },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegisteredUserRowCard(
  serialNumber: Int,
  user: RegisteredUserProfile,
  onClick: () -> Unit,
) {
  val roleBadge = userRoleLabel(user.staffRole)
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("registered_user_row_${user.id.ifBlank { serialNumber.toString() }}"),
    shape = RoundedCornerShape(12.dp),
    color = Color.White,
    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(DarkPetrolGreen),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = serialNumber.toString(),
          color = WhiteText,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = user.fullName.ifBlank { "مستخدم بدون اسم" },
            color = DarkPetrolGreen,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (user.verifiedBadge) {
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = "شارة التوثيق الزرقاء",
              tint = Color(0xFF1E88E5),
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Text(
          text = "البريد: ${user.email.ifBlank { "غير متوفر" }}",
          color = DarkTextOnGold,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "الجوال: ${user.phone.ifBlank { "غير مضاف" }}",
          color = DarkTextOnGold,
          fontSize = 12.sp,
        )
        Text(
          text = "تاريخ التسجيل: ${formatRegistrationDate(user.createdAt)}",
          color = DarkPetrolGreen.copy(alpha = 0.8f),
          fontSize = 11.sp,
        )
        if (user.verifiedBadge || roleBadge != null || user.isRestricted || user.restrictPosting || user.restrictMessaging) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (user.verifiedBadge) {
              StatusBadgeChip(label = "موثّق ✓", containerColor = Color(0xFF1E88E5), contentColor = WhiteText)
            }
            if (roleBadge != null) {
              StatusBadgeChip(label = roleBadge, containerColor = DarkPetrolGreen, contentColor = WhiteText)
            }
            if (user.isRestricted) {
              StatusBadgeChip(label = "مقيّد", containerColor = SoftErrorRed, contentColor = WhiteText)
            }
            if (user.restrictPosting) {
              StatusBadgeChip(label = "ممنوع من النشر", containerColor = Color(0xFFE65100), contentColor = WhiteText)
            }
            if (user.restrictMessaging) {
              StatusBadgeChip(label = "ممنوع من المراسلة", containerColor = Color(0xFF6A1B9A), contentColor = WhiteText)
            }
          }
        }
      }

      Icon(
        imageVector = Icons.Filled.ManageAccounts,
        contentDescription = "فتح صلاحيات وإدارة المستخدم",
        tint = DarkPetrolGreen,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserManagementDetailView(
  serialNumber: Int,
  user: RegisteredUserProfile,
  viewerRole: String,
  currentUserId: String?,
  isBusy: Boolean,
  feedback: String?,
  canDeleteAds: Boolean,
  canManageRoles: Boolean,
  canManageVerifiedBadge: Boolean,
  canManageRestrictions: Boolean,
  canDeleteUsers: Boolean,
  onBack: () -> Unit,
  onAssignRole: (String, String?) -> Unit,
  onUpdateRestrictions: (String, String, Boolean, Boolean, Boolean) -> Unit,
  onDeleteUser: (String, String, String) -> Unit,
  onSetVerifiedBadge: (String, Boolean) -> Unit,
  onOpenUserAds: (String, String, String) -> Unit = { _, _, _ -> },
) {
  val isPrimaryAdmin = user.email.trim().equals("harib1store@gmail.com", ignoreCase = true)
  val isSelf = user.firebaseUid.isNotBlank() && user.firebaseUid == currentUserId
  var selectedRole by remember(user.id, user.staffRole) { mutableStateOf(user.staffRole) }
  var isRestricted by remember(user.id, user.isRestricted) { mutableStateOf(user.isRestricted) }
  var restrictPosting by remember(user.id, user.restrictPosting) { mutableStateOf(user.restrictPosting) }
  var restrictMessaging by remember(user.id, user.restrictMessaging) { mutableStateOf(user.restrictMessaging) }
  var showDeleteDialog by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("user_management_detail_view")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("back_to_users_list_button")) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "العودة لقائمة المستخدمين",
          tint = DarkPetrolGreen,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text("إدارة صلاحيات وقيود المستخدم", color = DarkPetrolGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("العودة إلى قائمة المستخدمين", color = DarkTextOnGold, fontSize = 11.sp)
      }
    }

    if (!feedback.isNullOrBlank()) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFE8F5E9),
        border = BorderStroke(1.dp, Color(0xFF4CAF50)),
      ) {
        Text(
          text = feedback,
          color = Color(0xFF2E7D32),
          fontWeight = FontWeight.SemiBold,
          fontSize = 13.sp,
          modifier = Modifier.padding(10.dp),
        )
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.2f)),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(DarkPetrolGreen),
            contentAlignment = Alignment.Center,
          ) {
            Text(serialNumber.toString(), color = WhiteText, fontWeight = FontWeight.Bold)
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(user.fullName.ifBlank { "مستخدم بدون اسم" }, color = DarkPetrolGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold)
              if (user.verifiedBadge) {
                Icon(
                  imageVector = Icons.Filled.Verified,
                  contentDescription = "حساب موثق بشارة زرقاء",
                  tint = Color(0xFF1E88E5),
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Text("الصلاحية الحالية: ${userRoleLabel(user.staffRole) ?: "مستخدم عادي"}", color = DarkTextOnGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
        }
        HorizontalDivider(color = DarkPetrolGreen.copy(alpha = 0.12f))
        Text("البريد الإلكتروني: ${user.email.ifBlank { "غير متوفر" }}", color = DarkTextOnGold, fontSize = 13.sp)
        Text("رقم الجوال: ${user.phone.ifBlank { "غير مضاف" }}", color = DarkTextOnGold, fontSize = 13.sp)
        Text("تاريخ التسجيل: ${formatRegistrationDate(user.createdAt)}", color = DarkPetrolGreen.copy(alpha = 0.8f), fontSize = 12.sp)
        if (canDeleteAds) {
          HorizontalDivider(color = DarkPetrolGreen.copy(alpha = 0.12f))
          OutlinedButton(
            onClick = {
              val displayName = user.fullName.ifBlank { user.email.ifBlank { "المعلن" } }
              onOpenUserAds(user.firebaseUid, user.id, displayName)
            },
            enabled = !isBusy && (user.firebaseUid.isNotBlank() || user.id.isNotBlank()),
            border = BorderStroke(1.dp, DarkPetrolGreen),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("admin_view_user_ads_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Delete,
              contentDescription = null,
              tint = SoftErrorRed,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "عرض وحذف إعلانات هذا المستخدم",
              color = DarkPetrolGreen,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
            )
          }
        }
      }
    }

    if (canManageRoles) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("1. الصلاحيات والرتبة", color = DarkPetrolGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          when {
            isPrimaryAdmin -> {
              Text("هذا حساب الأدمن العام الأساسي ولا يمكن تغيير رتبته.", color = DarkTextOnGold, fontSize = 13.sp)
            }
            user.email.isBlank() -> {
              Text("لا يمكن منح صلاحية إدارية بدون بريد إلكتروني مسجل للمستخدم.", color = SoftErrorRed, fontSize = 13.sp)
            }
            else -> {
              val roles = listOf(
                null to "مستخدم عادي",
                "supervisor" to "مشرف",
                "monitor" to "مراقب",
                "assistant" to "مساعد",
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                roles.forEach { (roleKey, label) ->
                  val selected = selectedRole == roleKey
                  OutlinedButton(
                    onClick = { selectedRole = roleKey },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                      containerColor = if (selected) DarkPetrolGreen else Color.White,
                      contentColor = if (selected) WhiteText else DarkPetrolGreen,
                    ),
                    border = BorderStroke(1.dp, DarkPetrolGreen),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.heightIn(min = 44.dp),
                  ) {
                    Text(if (selected) "✓ $label" else label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  }
                }
              }
              Button(
                onClick = { onAssignRole(user.email, selectedRole) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_user_role_button"),
              ) {
                if (isBusy) CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else Text("حفظ الصلاحية", color = WhiteText, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }

    if (canManageVerifiedBadge) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (user.verifiedBadge) Color(0xFF1E88E5).copy(alpha = 0.5f) else DarkPetrolGreen.copy(alpha = 0.16f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = null,
              tint = Color(0xFF1E88E5),
              modifier = Modifier.size(22.dp),
            )
            Text("2. شارة التوثيق الزرقاء", color = DarkPetrolGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          }
          Text(
            text = if (user.verifiedBadge)
              "هذا الحساب موثق حالياً ويحمل شارة التحقق الزرقاء الرسمية في متجر حريب."
            else
              "منح شارة التوثيق الزرقاء للمستخدم لتمييز حسابه كحساب موثوق ومعتمد في المتجر.",
            color = DarkTextOnGold,
            fontSize = 13.sp,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(if (user.verifiedBadge) Color(0xFFE3F2FD) else Color(0xFFF5F5F5))
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = if (user.verifiedBadge) Color(0xFF1E88E5) else Color.Gray,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = if (user.verifiedBadge) "شارة التوثيق مفعلة ✓" else "شارة التوثيق غير مفعلة",
                color = if (user.verifiedBadge) Color(0xFF1565C0) else Color(0xFF616161),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
              )
            }
            Button(
              onClick = {
                val targetId = user.id.ifBlank { user.firebaseUid }
                onSetVerifiedBadge(targetId, !user.verifiedBadge)
              },
              enabled = !isBusy,
              colors = ButtonDefaults.buttonColors(
                containerColor = if (user.verifiedBadge) SoftErrorRed else Color(0xFF1E88E5),
              ),
              modifier = Modifier.heightIn(min = 40.dp).testTag("toggle_verified_badge_button"),
            ) {
              if (isBusy) {
                CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
              } else {
                Text(
                  text = if (user.verifiedBadge) "إلغاء التوثيق" else "منح شارة التوثيق",
                  color = WhiteText,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp,
                )
              }
            }
          }
        }
      }
    }

    if (canManageRestrictions) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Block, contentDescription = null, tint = SoftErrorRed, modifier = Modifier.size(18.dp))
            Text("3. التقييد والمنع", color = DarkPetrolGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          }
          if (isPrimaryAdmin) {
            Text("لا يمكن تقييد حساب الأدمن العام الأساسي.", color = DarkTextOnGold, fontSize = 13.sp)
          } else {
            ModerationToggleRow(
              title = "تقييد الحساب بالكامل",
              subtitle = "يمنع المستخدم من النشر والمراسلة معاً",
              checked = isRestricted,
              enabled = !isBusy,
              onCheckedChange = { checked ->
                isRestricted = checked
                if (checked) {
                  restrictPosting = true
                  restrictMessaging = true
                }
              },
            )
            ModerationToggleRow(
              title = "منع من النشر",
              subtitle = "يمنع المستخدم من نشر إعلانات جديدة",
              checked = restrictPosting,
              enabled = !isBusy,
              onCheckedChange = { restrictPosting = it },
            )
            ModerationToggleRow(
              title = "منع من المراسلة",
              subtitle = "يمنع المستخدم من إرسال رسائل في الدردشة الخاصة",
              checked = restrictMessaging,
              enabled = !isBusy,
              onCheckedChange = { restrictMessaging = it },
            )
            Button(
              onClick = {
                onUpdateRestrictions(
                  user.firebaseUid,
                  user.id,
                  isRestricted,
                  restrictPosting,
                  restrictMessaging,
                )
              },
              enabled = !isBusy,
              colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_user_restrictions_button"),
            ) {
              if (isBusy) CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
              else Text("حفظ حالة التقييد والمنع", color = WhiteText, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

    }

    if (canDeleteUsers && !isPrimaryAdmin && !isSelf) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SoftErrorRed.copy(alpha = 0.35f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("4. حذف المستخدم", color = SoftErrorRed, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          Text("سيتم حذف سجل المستخدم وإعلاناته وصلاحياته نهائياً.", color = DarkTextOnGold, fontSize = 12.sp)
          Button(
            onClick = { showDeleteDialog = true },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_user_button"),
          ) {
            Icon(Icons.Filled.Delete, contentDescription = null, tint = WhiteText, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("حذف المستخدم نهائياً", color = WhiteText, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    if (!canManageRoles && !canManageVerifiedBadge && !canManageRestrictions && !canDeleteUsers && !canDeleteAds) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
      ) {
        Text(
          text = "تعديل الصلاحيات والتقييد وحذف المستخدمين غير مفعل لرتبتك (${userRoleLabel(viewerRole) ?: viewerRole}) حالياً.",
          color = DarkTextOnGold,
          fontSize = 13.sp,
          modifier = Modifier.padding(14.dp),
        )
      }
    }

    if (!feedback.isNullOrBlank()) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
      ) {
        Text(
          text = feedback,
          color = DarkPetrolGreen,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(12.dp),
        )
      }
    }
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      containerColor = CreamGoldSelected,
      title = { Text("تأكيد حذف المستخدم", color = SoftErrorRed, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = "هل أنت متأكد من حذف حساب \"${user.fullName.ifBlank { user.email }}\" وجميع إعلاناته نهائياً؟",
          color = DarkTextOnGold,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            onDeleteUser(user.firebaseUid, user.id, user.email)
          },
          colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
        ) {
          Text("نعم، احذف", color = WhiteText)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text("إلغاء", color = DarkPetrolGreen)
        }
      },
    )
  }
}

@Composable
private fun ModerationToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  enabled: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, color = DarkPetrolGreen, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
      Text(subtitle, color = DarkTextOnGold, fontSize = 11.sp)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      colors = SwitchDefaults.colors(
        checkedThumbColor = WhiteText,
        checkedTrackColor = SoftErrorRed,
        uncheckedThumbColor = DarkPetrolGreen,
        uncheckedTrackColor = CreamGoldSelected,
      ),
    )
  }
}

@Composable
private fun StatusBadgeChip(
  label: String,
  containerColor: Color,
  contentColor: Color,
) {
  Surface(
    shape = RoundedCornerShape(50),
    color = containerColor,
  ) {
    Text(
      text = label,
      color = contentColor,
      fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

private fun userRoleLabel(role: String?): String? =
  when (role) {
    "admin" -> "أدمن عام"
    "supervisor" -> "مشرف"
    "monitor" -> "مراقب"
    "assistant" -> "مساعد"
    else -> null
  }

private fun formatRegistrationDate(rawIso: String): String {
  if (rawIso.isBlank()) return "غير متاح"
  return runCatching {
    val instant = Instant.parse(rawIso)
    val formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd - HH:mm", Locale.US)
      .withZone(ZoneId.systemDefault())
    formatter.format(instant)
  }.getOrElse { rawIso.take(16).replace('T', ' ') }
}

@Composable
private fun HeaderBackgroundAdminPanel(
  settings: AppDisplaySettings,
  isSaving: Boolean,
  feedback: String?,
  onSaveHeaderBackground: (ByteArray?, String, Boolean) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var headerColor by remember(settings.headerBackgroundColor) { mutableStateOf(settings.headerBackgroundColor) }
  var isProcessingImage by remember { mutableStateOf(false) }
  var localFeedback by remember { mutableStateOf<String?>(null) }
  var previewImageBytes by remember(settings.headerBackgroundImageUrl) { mutableStateOf<ByteArray?>(null) }
  val previewColor = parseHexColorOrDefault(headerColor, HeroHeaderLight)
  val busy = isSaving || isProcessingImage

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isProcessingImage = true
        localFeedback = "جارٍ تنسيق أبعاد الصورة تلقائياً لتناسب حجم الترويسة ورفعها..."
        try {
          val bytes = withContext(Dispatchers.IO) { normalizeHeaderBackgroundImage(context, uri) }
          previewImageBytes = bytes
          isProcessingImage = false
          onSaveHeaderBackground(bytes, headerColor, false)
          localFeedback = null
        } catch (error: Exception) {
          isProcessingImage = false
          localFeedback = error.message ?: "تعذر معالجة الصورة المحددة"
        }
      }
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("إدارة الترويسة والخلفية", color = DarkPetrolGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Text(
      "يمكنك رفع صورة من جهازك ليتم تنسيق أبعادها آلياً لتناسب حجم الترويسة (1200×540)، أو اختيار لون للخلفية.",
      color = DarkTextOnGold,
      fontSize = 12.sp,
    )

    Text("معاينة مباشرة للترويسة", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

    Surface(
      modifier = Modifier.fillMaxWidth().aspectRatio(1200f / 540f),
      shape = RoundedCornerShape(14.dp),
      color = previewColor,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        val activeImageModel: Any? = previewImageBytes ?: settings.headerBackgroundImageUrl
        if (activeImageModel != null) {
          AsyncImage(
            model = activeImageModel,
            contentDescription = "معاينة صورة خلفية الترويسة",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("صورة الترويسة (تنسيق تلقائي للأبعاد)", color = DarkPetrolGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
          "يتم قص الصورة وملاءمتها تلقائياً بنسبة عرض الترويسة دون تشويه.",
          color = DarkTextOnGold,
          fontSize = 11.sp,
        )
        Button(
          onClick = {
            localFeedback = null
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          enabled = !busy,
          colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("upload_header_image_button"),
        ) {
          Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = WhiteText, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (isProcessingImage) "جارٍ تنسيق الصورة..." else "رفع صورة للترويسة من الجهاز",
            color = WhiteText,
            fontWeight = FontWeight.Bold,
          )
        }
        if (!settings.headerBackgroundImageUrl.isNullOrBlank() || previewImageBytes != null) {
          OutlinedButton(
            onClick = {
              previewImageBytes = null
              localFeedback = null
              onSaveHeaderBackground(null, headerColor, true)
            },
            enabled = !busy,
            border = BorderStroke(1.dp, SoftErrorRed),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("remove_header_image_button"),
          ) {
            Icon(Icons.Filled.Delete, contentDescription = null, tint = SoftErrorRed, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("إزالة صورة الترويسة (استخدام اللون فقط)", color = SoftErrorRed, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VisualColorPickerField(
          label = "لون خلفية الترويسة (الاحتياطي أو الأساسي)",
          selectedHex = headerColor,
          onColorSelected = { headerColor = it },
          enabled = !busy,
          quickPresets = listOf("#F7F1E3", "#FFFFFF", "#FFF8E1", "#D2B46C", "#1B4D46", "#E3F2FD", "#E8F5E9", "#263238"),
        )
      }
    }

    Button(
      onClick = {
        localFeedback = null
        onSaveHeaderBackground(null, headerColor, false)
      },
      enabled = !busy,
      colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_header_color_button"),
    ) {
      Text(if (isSaving) "جارٍ الحفظ..." else "حفظ لون خلفية الترويسة", color = WhiteText, fontWeight = FontWeight.Bold)
    }

    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    (localFeedback ?: feedback)?.let { Text(it, color = DarkTextOnGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
  }
}

private fun normalizeHeaderBackgroundImage(context: Context, uri: Uri): ByteArray {
  val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    ?: throw IllegalArgumentException("تعذر قراءة الصورة المحددة")
  require(raw.isNotEmpty() && raw.size <= 12 * 1024 * 1024) {
    "اختر صورة لا يتجاوز حجمها 12 ميغابايت"
  }

  val exifOrientation = runCatching {
    ExifInterface(ByteArrayInputStream(raw))
      .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
  }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
  require(bounds.outWidth > 0 && bounds.outHeight > 0) { "ملف الصورة غير صالح" }

  var sampleSize = 1
  while (bounds.outWidth / sampleSize > 2400 || bounds.outHeight / sampleSize > 2400) {
    sampleSize *= 2
  }
  val options = BitmapFactory.Options().apply {
    inSampleSize = sampleSize
    inPreferredConfig = Bitmap.Config.ARGB_8888
  }
  val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, options)
    ?: throw IllegalArgumentException("تعذر فك ترميز الصورة")

  val matrix = Matrix()
  when (exifOrientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
    ExifInterface.ORIENTATION_TRANSPOSE -> {
      matrix.postRotate(90f)
      matrix.preScale(-1f, 1f)
    }
    ExifInterface.ORIENTATION_TRANSVERSE -> {
      matrix.postRotate(270f)
      matrix.preScale(-1f, 1f)
    }
  }
  val oriented = if (!matrix.isIdentity) {
    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
      if (it !== decoded) decoded.recycle()
    }
  } else {
    decoded
  }

  // Fit any image automatically to the wide header aspect ratio (1200x540, center-crop without distortion)
  val targetWidth = 1200
  val targetHeight = 540
  val scale = max(targetWidth.toFloat() / oriented.width, targetHeight.toFloat() / oriented.height)
  val drawWidth = oriented.width * scale
  val drawHeight = oriented.height * scale
  val left = (targetWidth - drawWidth) / 2f
  val top = (targetHeight - drawHeight) / 2f

  val normalized = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
  Canvas(normalized).drawBitmap(
    oriented,
    null,
    RectF(left, top, left + drawWidth, top + drawHeight),
    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
  )
  val output = ByteArrayOutputStream()
  normalized.compress(Bitmap.CompressFormat.JPEG, 90, output)
  oriented.recycle()
  normalized.recycle()
  val bytes = output.toByteArray()
  require(bytes.size <= 8 * 1024 * 1024) {
    "الصورة الناتجة كبيرة جداً؛ اختر صورة أصغر"
  }
  return bytes
}

@Composable
private fun DisplaySettingsAdminPanel(
  settings: AppDisplaySettings,
  isSaving: Boolean,
  feedback: String?,
  onSave: (AppDisplaySettings) -> Unit,
) {
  var text by remember(settings.marqueeText) { mutableStateOf(settings.marqueeText) }
  var fontSize by remember(settings.marqueeFontSize) { mutableStateOf(settings.marqueeFontSize.toString()) }
  var textColor by remember(settings.marqueeTextColor) { mutableStateOf(settings.marqueeTextColor) }
  var barColor by remember(settings.marqueeBackgroundColor) { mutableStateOf(settings.marqueeBackgroundColor) }
  var borderColor by remember(settings.marqueeBorderColor) { mutableStateOf(settings.marqueeBorderColor) }
  var borderWidth by remember(settings.marqueeBorderWidth) { mutableStateOf(settings.marqueeBorderWidth.toString()) }
  var speed by remember(settings.marqueeSpeed) { mutableStateOf(settings.marqueeSpeed) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("إعدادات الشريط النصي المتحرك", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
    Text("رتّبنا الخيارات حسب وظيفتها لتسهيل التعديل عليها.", color = DarkTextOnGold, fontSize = 12.sp)

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("1. محتوى الشريط", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = { Text("النص الذي سيظهر في الشريط") },
          modifier = Modifier.fillMaxWidth(),
          minLines = 2,
        )
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("2. مظهر النص والخلفية", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
        OutlinedTextField(
          value = fontSize,
          onValueChange = { fontSize = it },
          label = { Text("حجم الخط (8 إلى 48)") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
        )
        VisualColorPickerField(
          label = "لون النص",
          selectedHex = textColor,
          onColorSelected = { textColor = it },
          enabled = !isSaving,
          quickPresets = listOf("#FFFFFF", "#111111", "#D4AF37", "#FFF8E1", "#25D366", "#1B4D46", "#E53935", "#1E88E5"),
        )
        VisualColorPickerField(
          label = "لون خلفية الشريط",
          selectedHex = barColor,
          onColorSelected = { barColor = it },
          enabled = !isSaving,
          quickPresets = listOf("#1B4D46", "#D2B46C", "#111111", "#FFFFFF", "#25D366", "#1565C0", "#6A1B9A", "#B71C1C"),
        )
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("3. حركة الشريط", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
        Text("اتجاه الحركة: من اليسار إلى اليمين", color = DarkTextOnGold, fontSize = 13.sp)
        Text("سرعة الحركة: ${speed.toInt()} (كلما زاد الرقم زادت السرعة)", color = DarkTextOnGold, fontSize = 13.sp)
        Slider(value = speed, onValueChange = { speed = it }, valueRange = 20f..180f, steps = 15)
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("4. إطار الشريط", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
        VisualColorPickerField(
          label = "لون إطار الشريط",
          selectedHex = borderColor,
          onColorSelected = { borderColor = it },
          enabled = !isSaving,
          quickPresets = listOf("#D4AF37", "#FFFFFF", "#1B4D46", "#25D366", "#D2B46C", "#E53935", "#1E88E5", "#111111"),
        )
        OutlinedTextField(
          value = borderWidth,
          onValueChange = { borderWidth = it },
          label = { Text("سماكة الإطار بالنقاط (0 إلى 12)") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
        )
      }
    }

    Button(
      onClick = {
        val size = fontSize.toFloatOrNull()
        val width = borderWidth.toFloatOrNull()
        if (size != null && width != null) {
          onSave(
            settings.copy(
              marqueeText = text,
              marqueeFontSize = size,
              marqueeTextColor = textColor,
              marqueeBackgroundColor = barColor,
              marqueeBorderColor = borderColor,
              marqueeBorderWidth = width,
              marqueeSpeed = speed,
            )
          )
        }
      },
      enabled = !isSaving && fontSize.toFloatOrNull() != null && borderWidth.toFloatOrNull() != null,
      colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
      Text(if (isSaving) "جارٍ الحفظ..." else "حفظ إعدادات الشريط", color = WhiteText, fontWeight = FontWeight.Bold)
    }
    feedback?.let { Text(it, color = DarkTextOnGold) }
    Text("تُحفظ التعديلات وتظهر لجميع المستخدمين.", color = DarkTextOnGold, fontSize = 12.sp)
  }
}

private val NEON_BORDER_PRESETS = listOf(
  "#39FF14" to "أخضر نيون",
  "#00E5FF" to "سماوي نيون",
  "#FF10F0" to "وردي نيون",
  "#FFFF00" to "أصفر فسفوري",
  "#FF5E00" to "برتقالي نيون",
  "#BC13FE" to "بنفسجي نيون",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdCardsAppearanceAdminPanel(
  settings: AppDisplaySettings,
  isSaving: Boolean,
  feedback: String?,
  onSave: (AppDisplaySettings) -> Unit,
) {
  var cardBgColor by remember(settings.adCardBackgroundColor) { mutableStateOf(settings.adCardBackgroundColor) }
  var borderEnabled by remember(settings.adCardBorderEnabled) { mutableStateOf(settings.adCardBorderEnabled) }
  var borderColor by remember(settings.adCardBorderColor) { mutableStateOf(settings.adCardBorderColor) }
  var borderWidth by remember(settings.adCardBorderWidth) {
    mutableFloatStateOf(settings.adCardBorderWidth.coerceIn(1f, 10f))
  }
  var doubleBorderEnabled by remember(settings.adCardDoubleBorderEnabled) { mutableStateOf(settings.adCardDoubleBorderEnabled) }
  var innerBorderColor by remember(settings.adCardInnerBorderColor) { mutableStateOf(settings.adCardInnerBorderColor) }
  var innerBorderWidth by remember(settings.adCardInnerBorderWidth) {
    mutableFloatStateOf(settings.adCardInnerBorderWidth.coerceIn(1f, 10f))
  }

  val previewBgColor = parseHexColorOrDefault(cardBgColor, DarkPetrolGreen)
  val previewOuterColor = parseHexColorOrDefault(borderColor, Color(0xFF39FF14))
  val previewInnerColor = parseHexColorOrDefault(innerBorderColor, Color(0xFF00E5FF))
  val previewTextColor = if (previewBgColor.luminance() > 0.55f) DarkPetrolGreen else WhiteText

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("مظهر وإطارات البطاقات الإعلانية", color = DarkPetrolGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Text(
      "تحكم بلون خلفية البطاقات وإضافة إطارات مفردة أو دبل بألوان فسفورية قوية أو مخصصة.",
      color = DarkTextOnGold,
      fontSize = 12.sp,
    )

    // Live mini preview card
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("معاينة حية مصغرة للبطاقة", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Column(
          modifier = Modifier
            .width(178.dp)
            .shadow(4.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(previewBgColor)
            .then(
              if (borderEnabled && borderWidth > 0f) {
                Modifier
                  .border(borderWidth.dp, previewOuterColor, RoundedCornerShape(16.dp))
                  .padding(borderWidth.dp)
              } else {
                Modifier
              }
            )
            .then(
              if (borderEnabled && doubleBorderEnabled && innerBorderWidth > 0f) {
                Modifier
                  .padding(3.dp)
                  .clip(RoundedCornerShape(13.dp))
                  .border(innerBorderWidth.dp, previewInnerColor, RoundedCornerShape(13.dp))
                  .padding(innerBorderWidth.dp + 6.dp)
              } else {
                Modifier.padding(8.dp)
              }
            )
            .testTag("ad_card_live_preview"),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = previewTextColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, HeroGoldTitle.copy(alpha = 0.85f)),
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
          ) {
            Text(
              text = "متجر حريب المميز",
              color = previewTextColor,
              fontSize = 11.sp,
              fontWeight = FontWeight.ExtraBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )
          }
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(82.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(PureWhite),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Filled.Image, contentDescription = null, tint = SliderGray, modifier = Modifier.size(34.dp))
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "منتج تجريبي للمعاينة",
            color = previewTextColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "45000 ريال",
            color = WhatsAppGreen,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }
    }

    // Card background color section
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("1. لون خلفية البطاقات الإعلانية", color = DarkPetrolGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        VisualColorPickerField(
          label = "اختر لون خلفية البطاقة",
          selectedHex = cardBgColor,
          onColorSelected = { cardBgColor = it },
          enabled = !isSaving,
          quickPresets = listOf("#1B4D46", "#0F2D29", "#1E293B", "#111827", "#4A148C", "#1565C0", "#B71C1C", "#FFFFFF"),
        )
        OutlinedButton(
          onClick = { cardBgColor = "#1B4D46" },
          enabled = !isSaving,
          border = BorderStroke(1.dp, DarkPetrolGreen),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("reset_ad_card_bg_button"),
        ) {
          Text("استعادة الافتراضي (#1B4D46)", color = DarkPetrolGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
      }
    }

    // Outer border section
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("2. الإطار الخارجي للبطاقة", color = DarkPetrolGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("إطار خارجي ملون حول كل بطاقة إعلان", color = DarkTextOnGold, fontSize = 11.sp)
          }
          Switch(
            checked = borderEnabled,
            onCheckedChange = { checked ->
              borderEnabled = checked
              if (!checked) doubleBorderEnabled = false
            },
            enabled = !isSaving,
            colors = SwitchDefaults.colors(
              checkedThumbColor = WhiteText,
              checkedTrackColor = DarkPetrolGreen,
            ),
            modifier = Modifier.testTag("toggle_ad_card_border_switch"),
          )
        }

        if (borderEnabled) {
          Text("ألوان فسفورية سريعة للإطار الخارجي", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          NeonQuickColorsRow(
            selectedHex = borderColor,
            enabled = !isSaving,
            onSelect = { borderColor = it },
          )
          VisualColorPickerField(
            label = "تخصيص لون الإطار الخارجي",
            selectedHex = borderColor,
            onColorSelected = { borderColor = it },
            enabled = !isSaving,
            quickPresets = NEON_BORDER_PRESETS.map { it.first },
          )
          Text(
            text = "سماكة الإطار الخارجي: ${String.format(Locale.US, "%.1f", borderWidth)} dp",
            color = DarkPetrolGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Slider(
            value = borderWidth,
            onValueChange = { borderWidth = it },
            valueRange = 1f..10f,
            enabled = !isSaving,
          )
        }
      }
    }

    // Double (inner) border section
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.14f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("3. الإطار الدبل (المزدوج)", color = DarkPetrolGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("إطار داخلي ثانٍ يظهر داخل الإطار الخارجي", color = DarkTextOnGold, fontSize = 11.sp)
          }
          Switch(
            checked = doubleBorderEnabled,
            onCheckedChange = { checked ->
              doubleBorderEnabled = checked
              if (checked) borderEnabled = true
            },
            enabled = !isSaving,
            colors = SwitchDefaults.colors(
              checkedThumbColor = WhiteText,
              checkedTrackColor = DarkPetrolGreen,
            ),
            modifier = Modifier.testTag("toggle_ad_card_double_border_switch"),
          )
        }

        if (doubleBorderEnabled) {
          Text("ألوان فسفورية سريعة للإطار الثاني", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          NeonQuickColorsRow(
            selectedHex = innerBorderColor,
            enabled = !isSaving,
            onSelect = { innerBorderColor = it },
          )
          VisualColorPickerField(
            label = "تخصيص لون الإطار الثاني",
            selectedHex = innerBorderColor,
            onColorSelected = { innerBorderColor = it },
            enabled = !isSaving,
            quickPresets = NEON_BORDER_PRESETS.map { it.first },
          )
          Text(
            text = "سماكة الإطار الثاني: ${String.format(Locale.US, "%.1f", innerBorderWidth)} dp",
            color = DarkPetrolGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Slider(
            value = innerBorderWidth,
            onValueChange = { innerBorderWidth = it },
            valueRange = 1f..10f,
            enabled = !isSaving,
          )
        }
      }
    }

    Button(
      onClick = {
        onSave(
          settings.copy(
            adCardBackgroundColor = cardBgColor,
            adCardBorderEnabled = borderEnabled,
            adCardBorderColor = borderColor,
            adCardBorderWidth = borderWidth,
            adCardDoubleBorderEnabled = borderEnabled && doubleBorderEnabled,
            adCardInnerBorderColor = innerBorderColor,
            adCardInnerBorderWidth = innerBorderWidth,
          )
        )
      },
      enabled = !isSaving,
      colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_ad_cards_appearance_button"),
    ) {
      if (isSaving) {
        CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
      } else {
        Text("حفظ مظهر وإطارات البطاقات", color = WhiteText, fontWeight = FontWeight.Bold)
      }
    }

    if (isSaving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    feedback?.let {
      Text(it, color = DarkTextOnGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
    Text("تُحفظ التعديلات وتنعكس فوراً على بطاقات الإعلانات لجميع المستخدمين.", color = DarkTextOnGold, fontSize = 12.sp)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NeonQuickColorsRow(
  selectedHex: String,
  enabled: Boolean,
  onSelect: (String) -> Unit,
) {
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    NEON_BORDER_PRESETS.forEach { (hex, label) ->
      val swatchColor = parseHexColorOrDefault(hex)
      val isSelected = selectedHex.trim().equals(hex, ignoreCase = true)
      Surface(
        onClick = { if (enabled) onSelect(hex) },
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = if (isSelected) DarkPetrolGreen else Color(0xFFF8F6F0),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) swatchColor else DarkPetrolGreen.copy(alpha = 0.25f)),
        modifier = Modifier.heightIn(min = 40.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier = Modifier
              .size(16.dp)
              .clip(CircleShape)
              .background(swatchColor)
              .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape),
          )
          Text(
            text = label,
            color = if (isSelected) WhiteText else DarkPetrolGreen,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffPermissionsAdminPanel(
  config: StaffPermissionsConfig,
  isSaving: Boolean,
  feedback: String?,
  onSave: (StaffPermissionsConfig) -> Unit,
) {
  var draftConfig by remember(config) { mutableStateOf(config) }
  var selectedRoleKey by rememberSaveable { mutableStateOf("supervisor") }
  var showConfirmDialog by remember { mutableStateOf(false) }

  val activeRolePermissions = draftConfig.permissionsForRole(selectedRoleKey)
  val totalPermissions = StaffPermissionKey.entries.size

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("staff_permissions_admin_panel"),
  ) {
    Text(
      text = "تحديد صلاحية الإداريين",
      color = DarkPetrolGreen,
      fontSize = 16.sp,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = "حدد الصلاحيات المسموح بها لكل من المشرف والمراقب والمساعد، ثم اضغط على زر التأكيد لحفظ الإعدادات وتطبيقها.",
      color = DarkTextOnGold,
      fontSize = 12.sp,
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      StaffPermissionsConfig.CONFIGURABLE_ROLES.forEach { (roleKey, roleTitle) ->
        val isSelected = selectedRoleKey == roleKey
        val count = draftConfig.permissionsForRole(roleKey).grantedCount()
        OutlinedButton(
          onClick = { selectedRoleKey = roleKey },
          enabled = !isSaving,
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isSelected) DarkPetrolGreen else Color.White,
            contentColor = if (isSelected) WhiteText else DarkPetrolGreen,
          ),
          border = BorderStroke(1.dp, DarkPetrolGreen),
          shape = RoundedCornerShape(50),
          modifier = Modifier.heightIn(min = 48.dp).testTag("staff_perm_role_$roleKey"),
        ) {
          Text(
            text = "$roleTitle ($count/$totalPermissions)",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "خيارات ${StaffPermissionsConfig.roleTitle(selectedRoleKey)}:",
        color = DarkPetrolGreen,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(
          onClick = {
            draftConfig = draftConfig.withRolePermissions(
              selectedRoleKey,
              activeRolePermissions.withAll(true),
            )
          },
          enabled = !isSaving,
          modifier = Modifier.heightIn(min = 48.dp).testTag("staff_perm_select_all"),
        ) {
          Text("تحديد الكل", color = DarkPetrolGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        TextButton(
          onClick = {
            draftConfig = draftConfig.withRolePermissions(
              selectedRoleKey,
              activeRolePermissions.withAll(false),
            )
          },
          enabled = !isSaving,
          modifier = Modifier.heightIn(min = 48.dp).testTag("staff_perm_clear_all"),
        ) {
          Text("إلغاء الكل", color = SoftErrorRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      StaffPermissionKey.entries.forEach { permissionKey ->
        val isGranted = activeRolePermissions.isGranted(permissionKey)
        val toggle = {
          if (!isSaving) {
            draftConfig = draftConfig.withRolePermissions(
              selectedRoleKey,
              activeRolePermissions.withPermission(permissionKey, !isGranted),
            )
          }
        }
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(enabled = !isSaving, onClick = toggle)
            .testTag("staff_perm_option_${selectedRoleKey}_${permissionKey.jsonKey}"),
          shape = RoundedCornerShape(12.dp),
          color = if (isGranted) Color(0xFFE8F5E9) else Color.White,
          border = BorderStroke(
            width = if (isGranted) 1.5.dp else 1.dp,
            color = if (isGranted) DarkPetrolGreen else DarkPetrolGreen.copy(alpha = 0.18f),
          ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Checkbox(
              checked = isGranted,
              onCheckedChange = null,
              enabled = !isSaving,
              colors = CheckboxDefaults.colors(
                checkedColor = DarkPetrolGreen,
                uncheckedColor = DarkPetrolGreen.copy(alpha = 0.6f),
                checkmarkColor = WhiteText,
              ),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = permissionKey.title,
                color = DarkPetrolGreen,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = permissionKey.description,
                color = DarkTextOnGold,
                fontSize = 11.sp,
              )
            }
          }
        }
      }
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
    ) {
      Text(
        text = "المشرف: ${draftConfig.supervisor.grantedCount()}/$totalPermissions • " +
          "المراقب: ${draftConfig.monitor.grantedCount()}/$totalPermissions • " +
          "المساعد: ${draftConfig.assistant.grantedCount()}/$totalPermissions",
        color = DarkPetrolGreen,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(12.dp),
      )
    }

    Button(
      onClick = { showConfirmDialog = true },
      enabled = !isSaving,
      colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("confirm_staff_permissions_button"),
    ) {
      if (isSaving) {
        CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
      } else {
        Text("تحديد وتأكيد الصلاحيات", color = WhiteText, fontWeight = FontWeight.Bold)
      }
    }

    if (isSaving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

    if (!feedback.isNullOrBlank()) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFE8F5E9),
        border = BorderStroke(1.dp, Color(0xFF4CAF50)),
      ) {
        Text(
          text = feedback,
          color = Color(0xFF2E7D32),
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(12.dp),
        )
      }
    }
  }

  if (showConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showConfirmDialog = false },
      containerColor = CreamGoldSelected,
      title = {
        Text(
          text = "تأكيد حفظ صلاحيات الإداريين",
          color = DarkPetrolGreen,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "سيتم اعتماد الصلاحيات المحددة التالية لجميع أعضاء الطاقم الإداري:",
            color = DarkTextOnGold,
            fontSize = 13.sp,
          )
          StaffPermissionsConfig.CONFIGURABLE_ROLES.forEach { (roleKey, roleTitle) ->
            val labels = draftConfig.permissionsForRole(roleKey).grantedLabels()
            val summaryText = if (labels.isEmpty()) "بدون صلاحيات إضافية" else labels.joinToString("، ")
            Text(
              text = "• $roleTitle (${labels.size}): $summaryText",
              color = DarkPetrolGreen,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showConfirmDialog = false
            onSave(draftConfig)
          },
          colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_staff_permissions_dialog_ok"),
        ) {
          Text("تأكيد وحفظ", color = WhiteText, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showConfirmDialog = false },
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_staff_permissions_dialog_cancel"),
        ) {
          Text("إلغاء", color = DarkPetrolGreen)
        }
      },
    )
  }
}

@Composable
private fun DashboardMenuItem(
  title: String,
  description: String,
  testTag: String? = null,
  onClick: () -> Unit,
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(onClick = onClick)
      .let { base -> if (testTag != null) base.testTag(testTag) else base },
    shape = RoundedCornerShape(13.dp),
    color = Color.White,
    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.18f)),
  ) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)) {
      Text(title, color = DarkPetrolGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold)
      Text(description, color = DarkTextOnGold, fontSize = 12.sp)
    }
  }
}
