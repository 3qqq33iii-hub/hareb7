package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText

@Composable
fun ProfileCompletionDialog(
  isLoading: Boolean,
  initialFullName: String = "",
  initialPhone: String = "",
  isDismissible: Boolean = false,
  onDismiss: () -> Unit = {},
  onSave: (String, String) -> Unit,
) {
  var fullName by remember(initialFullName) { mutableStateOf(initialFullName) }
  var phone by remember(initialPhone) { mutableStateOf(initialPhone) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = {
      if (isDismissible && !isLoading) onDismiss()
    },
    title = {
      Text(
        text = if (isDismissible) "تعديل بيانات الحساب" else "أكمل بيانات حسابك",
        color = DarkPetrolGreen,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column {
        Text(
          text = "أدخل اسمك ورقم جوالك لإكمال بيانات الحساب. لن نطلب هذه البيانات مرة أخرى بعد حفظها.",
          color = Color.DarkGray,
          fontSize = 14.sp,
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it; error = null },
          label = { Text("الاسم الكامل") },
          singleLine = true,
          enabled = !isLoading,
          modifier = Modifier.fillMaxWidth().testTag("profile_fullname_input"),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it; error = null },
          label = { Text("رقم الجوال / واتساب") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          enabled = !isLoading,
          modifier = Modifier.fillMaxWidth().testTag("profile_phone_input"),
        )
        if (error != null) {
          Spacer(Modifier.height(8.dp))
          Text(error!!, color = SoftErrorRed, fontSize = 13.sp)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = fullName.trim()
          val cleanPhone = phone.trim()
          val phoneDigits = cleanPhone.filter { it.isDigit() }
          if (trimmed.length < 2) {
            error = "اكتب اسماً صحيحاً من حرفين على الأقل"
          } else if (phoneDigits.length !in 7..15) {
            error = "أدخل رقم جوال صحيحاً من 7 إلى 15 رقماً"
          } else {
            onSave(trimmed, cleanPhone)
          }
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
        modifier = Modifier.testTag("profile_save_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            color = WhiteText,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp),
          )
        } else {
          Text("حفظ ومتابعة", color = WhiteText, fontWeight = FontWeight.Bold)
        }
      }
    },
    dismissButton =
      if (isDismissible) {
        {
          TextButton(onClick = onDismiss, enabled = !isLoading) {
            Text("إلغاء", color = DarkPetrolGreen)
          }
        }
      } else {
        null
      },
    containerColor = PureWhite,
  )
}
