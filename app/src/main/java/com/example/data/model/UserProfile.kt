package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp

@Keep
data class UserProfile(
  val id: String = "",
  val userId: String = "",
  val profileId: String = "",
  val fullName: String = "",
  val phone: String = "",
  val email: String = "",
  val emailVerified: Boolean = false,
  val isRestricted: Boolean = false,
  val restrictPosting: Boolean = false,
  val restrictMessaging: Boolean = false,
  val isDeleted: Boolean = false,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  val resolvedUid: String
    get() = userId.ifBlank { id }
}


