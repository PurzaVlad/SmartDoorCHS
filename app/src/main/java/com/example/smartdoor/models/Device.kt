package com.example.smartdoor.models

import com.google.gson.annotations.SerializedName

data class Device(
    @SerializedName("id")
    val id: String, // Keep as String for flexibility with Retrofit/Intents
    @SerializedName("name")
    val name: String,
    @SerializedName("status")
    val status: String? = null,
    @SerializedName("description")
    val description: String? = null,
    val type: String? = null
)
