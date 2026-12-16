package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText

@Composable
fun PasswordUpdateDialog(
  isLoading: Boolean,
  isDismissible: Boolean = true,
  onDismiss: () -> Unit = {},
  onSave: (String) -> Unit,
) {
  var password by remember { mutableStateOf("") }
  var confirmation by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = {
      if (isDismissible && !isLoading) onDismiss()
    },
    containerColor = PureWhite,
    title = {
      Text("تعيين كلمة مرور جديدة", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
    },
    text = {
      Column {
        Text(
          text = "أدخل كلمة المرور الجديدة لحسابك (6 أحرف على الأقل).",
          color = Color.DarkGray,
          fontSize = 14.sp,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
          value = password,
          onValueChange = { password = it; error = null },
          label = { Text("كلمة المرور الجديدة") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          enabled = !isLoading,
          modifier = Modifier.fillMaxWidth().testTag("new_password_input"),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
          value = confirmation,
          onValueChange = { confirmation = it; error = null },
          label = { Text("تأكيد كلمة المرور الجديدة") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          enabled = !isLoading,
          modifier = Modifier.fillMaxWidth().testTag("confirm_new_password_input"),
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
          when {
            password.length < 6 -> error = "يجب ألا تقل كلمة المرور عن 6 أحرف"
            password != confirmation -> error = "كلمتا المرور غير متطابقتين"
            else -> onSave(password)
          }
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
        modifier = Modifier.testTag("save_new_password_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            color = WhiteText,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp),
          )
        } else {
          Text("حفظ كلمة المرور", color = WhiteText, fontWeight = FontWeight.Bold)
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
  )
}
