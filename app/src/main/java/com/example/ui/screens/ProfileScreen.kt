package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppDisplaySettings
import com.example.data.model.AdModel
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.ManagedUserTarget
import com.example.data.model.StaffPermissionsConfig
import com.example.data.remote.RegisteredUserProfile
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreUiState
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

@Composable
fun ProfileScreen(
  uiState: StoreUiState,
  onSignIn: (String, String) -> Unit,
  onSignUp: (String, String) -> Unit,
  onForgotPassword: (String) -> Unit,
  onGoogleIdTokenReceived: (String) -> Unit,
  onGoogleAuthError: (String) -> Unit,
  onResendVerification: () -> Unit,
  onRefreshVerification: () -> Unit,
  onEditProfileClick: () -> Unit,
  onChangePasswordClick: () -> Unit,
  onSignOut: () -> Unit,
  onAddAdClick: () -> Unit,
  onEditAd: (AdModel) -> Unit = {},
  onDeleteAd: (String) -> Unit,
  onClearAuthMessage: () -> Unit,
  onSaveStaffMember: (String, String) -> Unit,
  onRemoveStaffMember: (String) -> Unit,
  onRefreshStaffMembers: () -> Unit,
  registeredUsers: List<RegisteredUserProfile>,
  isLoadingRegisteredUsers: Boolean,
  registeredUsersError: String?,
  onRefreshRegisteredUsers: () -> Unit,
  onAssignUserRole: (String, String?) -> Unit = { _, _ -> },
  onUpdateUserRestrictions: (String, String, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
  onDeleteUser: (String, String, String, () -> Unit) -> Unit = { _, _, _, _ -> },
  onClearUserManagementFeedback: () -> Unit = {},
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
  onSaveStaffPermissions: (StaffPermissionsConfig) -> Unit = {},
  onRefreshAdminAccess: () -> Unit = {},
  pendingManagedUserTarget: ManagedUserTarget? = null,
  onConsumePendingManagedUser: () -> Unit = {},
  onNotifyMessage: (String) -> Unit = {},
  onOpenUserAds: (String, String, String) -> Unit = { _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var pendingDeleteAd by remember { mutableStateOf<AdModel?>(null) }
  var isGoogleSigningIn by remember { mutableStateOf(false) }

  LaunchedEffect(pendingManagedUserTarget, uiState.canViewRegisteredUsers) {
    if (pendingManagedUserTarget != null && uiState.canViewRegisteredUsers) {
      val targetIdx = listState.layoutInfo.totalItemsCount.let {
        if (uiState.isRestricted || uiState.restrictPosting || uiState.restrictMessaging) 3 else 2
      }
      runCatching { listState.animateScrollToItem(targetIdx) }
    }
  }

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize().background(SandGoldBackground).testTag("profile_screen"),
    contentPadding = PaddingValues(bottom = 24.dp),
  ) {
    item {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .background(DarkPetrolGreen)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp)
      ) {
        Text(
          text = if (uiState.isAuthenticated) "حسابي وإعلاناتي" else "حساب المعلن",
          color = WhiteText,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    if (!uiState.isAuthenticated) {
      item {
        Spacer(modifier = Modifier.height(16.dp))
        AuthFormCard(
          isLoading = uiState.isLoadingAuth || isGoogleSigningIn,
          authMessage = uiState.authMessage,
          authIsError = uiState.authIsError,
          onSignIn = onSignIn,
          onSignUp = onSignUp,
          onForgotPassword = onForgotPassword,
          onGoogleSignIn = {
            val activity = context.findActivity()
            if (activity == null) {
              onGoogleAuthError("تعذر تشغيل تسجيل الدخول عبر Google بدون نافذة نشطة")
              return@AuthFormCard
            }
            val clientId =
              runCatching { context.getString(R.string.default_web_client_id) }
                .getOrNull()
                ?.trim()
                .takeIf { !it.isNullOrBlank() }
                ?: run {
                  val resId = context.resources.getIdentifier(
                    "default_web_client_id",
                    "string",
                    context.packageName,
                  )
                  if (resId != 0) context.getString(resId).trim() else ""
                }
            if (clientId.isBlank()) {
              onGoogleAuthError("إعداد Google Sign-In غير مكتمل؛ ملف google-services.json مفقود أو لا يحتوي على Web client ID")
              return@AuthFormCard
            }
            val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            isGoogleSigningIn = true
            scope.launch {
              try {
                val credential = credentialManager.getCredential(activity, request).credential
                if (
                  credential is CustomCredential &&
                    credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                  val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                  isGoogleSigningIn = false
                  onGoogleIdTokenReceived(token)
                } else {
                  isGoogleSigningIn = false
                  onGoogleAuthError("نوع بيانات الاعتماد غير مدعوم")
                }
              } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
                isGoogleSigningIn = false
              } catch (e: NoCredentialException) {
                Log.w("Auth", "Google Sign-In no credential available: ${e.message}", e)
                isGoogleSigningIn = false
                onGoogleAuthError("لا يوجد حساب Google جاهز على الجهاز أو أن بصمة SHA-1 غير مطابقة في Firebase Console")
              } catch (e: CancellationException) {
                throw e
              } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                isGoogleSigningIn = false
                onGoogleAuthError("تعذر تسجيل الدخول عبر Google؛ تحقق من إعداد الحساب والإنترنت.")
              }
            }
          },
          onClearMessage = onClearAuthMessage,
        )
      }
    } else {
      item {
        Spacer(modifier = Modifier.height(16.dp))
        UserProfileHeaderCard(
          fullName = uiState.currentUser?.fullName?.ifBlank { "مستخدم متجر حريب" } ?: "مستخدم متجر حريب",
          email = uiState.currentUserEmail ?: "",
          phone = uiState.currentUser?.phone ?: "",
          isEmailVerified = uiState.isEmailVerified,
          onEditProfileClick = onEditProfileClick,
          onChangePasswordClick = onChangePasswordClick,
          onSignOut = {
            scope.launch {
              withContext(NonCancellable) {
                try {
                  credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                  Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                  onSignOut()
                }
              }
            }
          },
          onAddAdClick = onAddAdClick,
        )
      }

      if (uiState.isRestricted || uiState.restrictPosting || uiState.restrictMessaging) {
        item {
          Spacer(modifier = Modifier.height(12.dp))
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = CreamGoldSelected,
            border = BorderStroke(1.5.dp, SoftErrorRed),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("account_restriction_banner"),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("تنبيه تقييد الحساب", color = SoftErrorRed, fontSize = 15.sp, fontWeight = FontWeight.Bold)
              val details = buildList {
                if (uiState.isRestricted) add("تقييد كامل للحساب")
                if (uiState.restrictPosting) add("منع من نشر الإعلانات")
                if (uiState.restrictMessaging) add("منع من المراسلة")
              }.joinToString(" • ")
              Text("الإجراءات المفروضة من الإدارة: $details", color = DarkTextOnGold, fontSize = 13.sp)
            }
          }
        }
      }

      if (uiState.canAccessAdminDashboard) {
        item(key = "admin_control_dashboard") {
          AdminControlDashboard(
            role = uiState.appRole.orEmpty(),
            currentUserId = uiState.currentUserId,
            registeredUsers = registeredUsers,
            isLoadingRegisteredUsers = isLoadingRegisteredUsers,
            registeredUsersError = registeredUsersError,
            isManagingUser = uiState.isManagingUser,
            userManagementFeedback = uiState.userManagementFeedback,
            onRefreshRegisteredUsers = onRefreshRegisteredUsers,
            onAssignUserRole = onAssignUserRole,
            onUpdateUserRestrictions = onUpdateUserRestrictions,
            onDeleteUser = onDeleteUser,
            onClearUserManagementFeedback = onClearUserManagementFeedback,
            onSetUserVerifiedBadge = onSetUserVerifiedBadge,
            categoryFrameSettings = categoryFrameSettings,
            isSavingCategoryFrame = isSavingCategoryFrame,
            categoryFrameFeedback = categoryFrameFeedback,
            onSaveCategoryFrame = onSaveCategoryFrame,
            onResetCategoryFrame = onResetCategoryFrame,
            displaySettings = displaySettings,
            isSavingDisplaySettings = isSavingDisplaySettings,
            displaySettingsFeedback = displaySettingsFeedback,
            onSaveDisplaySettings = onSaveDisplaySettings,
            onSaveHeaderBackground = onSaveHeaderBackground,
            staffPermissions = uiState.staffPermissions,
            isSavingStaffPermissions = uiState.isSavingStaffPermissions,
            staffPermissionsFeedback = uiState.staffPermissionsFeedback,
            onSaveStaffPermissions = onSaveStaffPermissions,
            pendingManagedUserTarget = pendingManagedUserTarget,
            onConsumePendingManagedUser = onConsumePendingManagedUser,
            onNotifyMessage = onNotifyMessage,
            onOpenUserAds = onOpenUserAds,
          )
        }
      } else if (uiState.isEmailVerified && !uiState.staffRoleError.isNullOrBlank()) {
        item {
          Spacer(modifier = Modifier.height(12.dp))
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = CreamGoldSelected,
            border = BorderStroke(1.dp, SoftErrorRed.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("admin_role_retry_card"),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = uiState.staffRoleError,
                color = SoftErrorRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
              Button(
                onClick = onRefreshAdminAccess,
                enabled = !uiState.isCheckingStaffRole,
                colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("refresh_admin_access_button"),
              ) {
                if (uiState.isCheckingStaffRole) {
                  CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                  Icon(Icons.Filled.Refresh, contentDescription = null, tint = WhiteText, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("إعادة التحقق من صلاحيات الإدارة", color = WhiteText, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      if (!uiState.isEmailVerified && !uiState.currentUserEmail.isNullOrBlank()) {
        item {
          Spacer(modifier = Modifier.height(12.dp))
          EmailVerificationWarningCard(
            email = uiState.currentUserEmail,
            isResending = uiState.isResendingVerification,
            isChecking = uiState.isCheckingVerification,
            onResendVerification = onResendVerification,
            onRefreshVerification = onRefreshVerification,
          )
        }
      }

      item {
        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = "إعلاناتي (${uiState.userAds.size})",
          color = DarkTextOnGold,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
      }

      if (uiState.userAds.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = CreamGoldSelected,
            border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          ) {
            Text(
              text = "لم تقم بنشر أي إعلانات بعد. اضغط على زر \"إضافة إعلان جديد\" للبدء.",
              color = DarkTextOnGold,
              fontSize = 14.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(20.dp),
            )
          }
        }
      } else {
        items(uiState.userAds, key = { it.id }) { ad ->
          UserAdRowCard(
            ad = ad,
            onEditClick = { onEditAd(ad) },
            onDeleteClick = { pendingDeleteAd = ad },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
          )
        }
      }
    }
  }

  pendingDeleteAd?.let { ad ->
    AlertDialog(
      onDismissRequest = { pendingDeleteAd = null },
      containerColor = CreamGoldSelected,
      title = { Text("حذف الإعلان", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = "هل أنت متأكد من رغبتك في حذف إعلان \"${ad.title}\"؟",
          color = DarkTextOnGold,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteAd(ad.id)
            pendingDeleteAd = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
        ) {
          Text("حذف", color = WhiteText)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteAd = null }) {
          Text("إلغاء", color = DarkPetrolGreen)
        }
      },
    )
  }
}

@Composable
private fun EmailVerificationWarningCard(
  email: String,
  isResending: Boolean,
  isChecking: Boolean,
  onResendVerification: () -> Unit,
  onRefreshVerification: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = CreamGoldSelected,
    border = BorderStroke(1.5.dp, Color(0xFFE65100)),
    shadowElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("email_verification_banner"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.MarkEmailUnread,
          contentDescription = "تنبيه تأكيد البريد",
          tint = Color(0xFFE65100),
          modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "البريد الإلكتروني غير مؤكد بعد",
          color = Color(0xFFBF360C),
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "أرسلنا رسالة تحقق إلى $email. افتح الرسالة واضغط رابط التفعيل ثم اضغط \"تحديث الحالة\".",
        color = DarkTextOnGold,
        fontSize = 13.sp,
        lineHeight = 19.sp,
      )
      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onResendVerification,
          enabled = !isResending && !isChecking,
          colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
          shape = RoundedCornerShape(50),
          modifier = Modifier.weight(1f).height(48.dp).testTag("resend_verification_button"),
        ) {
          if (isResending) {
            CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
          } else {
            Text("إعادة إرسال الرابط", color = WhiteText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
        OutlinedButton(
          onClick = onRefreshVerification,
          enabled = !isResending && !isChecking,
          border = BorderStroke(1.dp, DarkPetrolGreen),
          shape = RoundedCornerShape(50),
          modifier = Modifier.weight(1f).height(48.dp).testTag("refresh_verification_button"),
        ) {
          if (isChecking) {
            CircularProgressIndicator(color = DarkPetrolGreen, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
          } else {
            Icon(Icons.Filled.Refresh, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("تحديث الحالة", color = DarkPetrolGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}


@Composable
private fun AuthFormCard(
  isLoading: Boolean,
  authMessage: String?,
  authIsError: Boolean,
  onSignIn: (String, String) -> Unit,
  onSignUp: (String, String) -> Unit,
  onForgotPassword: (String) -> Unit,
  onGoogleSignIn: () -> Unit,
  onClearMessage: () -> Unit,
) {
  var isSignUpMode by remember { mutableStateOf(false) }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var localError by remember { mutableStateOf<String?>(null) }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = DarkPetrolGreen,
      unfocusedBorderColor = DarkPetrolGreen.copy(alpha = 0.45f),
      focusedContainerColor = PureWhite,
      unfocusedContainerColor = PureWhite,
      focusedLabelColor = DarkPetrolGreen,
    )

  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = CreamGoldSelected,
      shadowElevation = 4.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Text(
          text = if (isSignUpMode) "إنشاء حساب جديد" else "تسجيل الدخول",
          color = DarkPetrolGreen,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
          textAlign = TextAlign.Center,
        )

        OutlinedTextField(
          value = email,
          onValueChange = { email = it; localError = null; onClearMessage() },
          label = { Text("البريد الإلكتروني") },
          leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          singleLine = true,
          colors = fieldColors,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = password,
          onValueChange = { password = it; localError = null; onClearMessage() },
          label = { Text("كلمة المرور") },
          leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
          trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(
                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = "إظهار أو إخفاء كلمة المرور",
              )
            }
          },
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          singleLine = true,
          colors = fieldColors,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
        )

        if (isSignUpMode) {
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; localError = null; onClearMessage() },
            label = { Text("تأكيد كلمة المرور") },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("signup_confirm_password_input"),
          )
        } else {
          TextButton(
            onClick = { localError = null; onForgotPassword(email) },
            enabled = !isLoading,
            modifier = Modifier.align(Alignment.End).testTag("forgot_password_button"),
          ) {
            Text("نسيت كلمة المرور؟", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
          }
        }

        val message = localError ?: authMessage
        if (!message.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = message,
            color = if (localError != null || authIsError) SoftErrorRed else DarkPetrolGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = {
            if (isSignUpMode) {
              if (password != confirmPassword) {
                localError = "كلمتا المرور غير متطابقتين"
              } else {
                localError = null
                onSignUp(email, password)
              }
            } else {
              onSignIn(email, password)
            }
          },
          enabled = !isLoading,
          colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
          shape = RoundedCornerShape(50),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("auth_submit_button"),
        ) {
          if (isLoading) {
            CircularProgressIndicator(color = WhiteText, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
          } else {
            Text(
              text = if (isSignUpMode) "تأكيد إنشاء الحساب" else "دخول",
              color = WhiteText,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          HorizontalDivider(Modifier.weight(1f), color = DarkPetrolGreen.copy(alpha = 0.25f))
          Text("أو", color = DarkTextOnGold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp))
          HorizontalDivider(Modifier.weight(1f), color = DarkPetrolGreen.copy(alpha = 0.25f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
          onClick = onGoogleSignIn,
          enabled = !isLoading,
          border = BorderStroke(1.dp, Color(0xFF9AA0A6)),
          colors = ButtonDefaults.outlinedButtonColors(containerColor = PureWhite, contentColor = DarkTextOnGold),
          shape = RoundedCornerShape(50),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("google_signin_button"),
        ) {
          Text("G", color = Color(0xFF4285F4), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
          Spacer(modifier = Modifier.width(10.dp))
          Text("المتابعة باستخدام Google", color = DarkTextOnGold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))
    if (isSignUpMode) {
      TextButton(
        onClick = { isSignUpMode = false; localError = null; onClearMessage() },
        enabled = !isLoading,
        modifier = Modifier.fillMaxWidth().testTag("back_to_signin_button"),
      ) {
        Text("لديك حساب؟ تسجيل الدخول", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
      }
    } else {
      OutlinedButton(
        onClick = { isSignUpMode = true; confirmPassword = ""; localError = null; onClearMessage() },
        enabled = !isLoading,
        border = BorderStroke(1.dp, DarkPetrolGreen),
        shape = RoundedCornerShape(50),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_signup_button"),
      ) {
        Text("+ حساب جديد", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun UserProfileHeaderCard(
  fullName: String,
  email: String,
  phone: String,
  isEmailVerified: Boolean,
  onEditProfileClick: () -> Unit,
  onChangePasswordClick: () -> Unit,
  onSignOut: () -> Unit,
  onAddAdClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = DarkPetrolGreen,
    shadowElevation = 4.dp,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier.size(54.dp).clip(CircleShape).background(SandGoldBackground),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = DarkPetrolGreen,
            modifier = Modifier.size(30.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = fullName,
            color = WhiteText,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
          )
          if (phone.isNotBlank()) {
            Text(text = "واتساب: $phone", color = WhatsAppGreen, fontSize = 13.sp)
          }
          if (email.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = email,
                color = WhiteText.copy(alpha = 0.82f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              if (isEmailVerified) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                  imageVector = Icons.Filled.Verified,
                  contentDescription = "البريد مؤكد",
                  tint = WhatsAppGreen,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
        IconButton(
          onClick = onSignOut,
          modifier = Modifier.size(48.dp).testTag("signout_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = "تسجيل الخروج",
            tint = WhiteText,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onEditProfileClick,
          border = BorderStroke(1.dp, WhiteText.copy(alpha = 0.45f)),
          shape = RoundedCornerShape(50),
          modifier = Modifier.weight(1f).height(44.dp).testTag("edit_profile_button"),
        ) {
          Icon(Icons.Filled.Edit, contentDescription = null, tint = WhiteText, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("تعديل البيانات", color = WhiteText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
          onClick = onChangePasswordClick,
          border = BorderStroke(1.dp, WhiteText.copy(alpha = 0.45f)),
          shape = RoundedCornerShape(50),
          modifier = Modifier.weight(1f).height(44.dp).testTag("change_password_button"),
        ) {
          Icon(Icons.Filled.Lock, contentDescription = null, tint = WhiteText, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("كلمة المرور", color = WhiteText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Button(
        onClick = onAddAdClick,
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
        shape = RoundedCornerShape(50),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_add_ad_button"),
      ) {
        Icon(imageVector = Icons.Filled.AddCircle, contentDescription = null, tint = WhiteText)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "إضافة إعلان جديد",
          color = WhiteText,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun UserAdRowCard(
  ad: AdModel,
  onEditClick: () -> Unit,
  onDeleteClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = DarkPetrolGreen,
    shadowElevation = 3.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AsyncImage(
        model = ad.gallery.firstOrNull() ?: ad.imageUrl,
        contentDescription = ad.title,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(PureWhite),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = ad.title,
          color = WhiteText,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = ad.formattedPrice,
          color = WhatsAppGreen,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = ad.category,
          color = WhiteText.copy(alpha = 0.78f),
          fontSize = 12.sp,
        )
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onEditClick,
          border = BorderStroke(1.dp, HeroGoldTitle.copy(alpha = 0.85f)),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("edit_ad_${ad.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "تعديل الإعلان",
            tint = HeroGoldTitle,
            modifier = Modifier.size(18.dp),
          )
        }
        OutlinedButton(
          onClick = onDeleteClick,
          border = BorderStroke(1.dp, Color(0xFFFF8A80)),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("delete_ad_${ad.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Delete,
            contentDescription = "حذف الإعلان",
            tint = Color(0xFFFF8A80),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}
