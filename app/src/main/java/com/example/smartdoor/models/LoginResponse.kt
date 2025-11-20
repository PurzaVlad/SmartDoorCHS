package com.example.smartdoor.models

data class LoginResponse(
    val success: Boolean,
    val message: String? = null,
    val error: String? = null
)