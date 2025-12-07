package com.example.smartdoor.models

import com.google.gson.annotations.SerializedName

/**
 * Represents the request body for setting the state of a device.
 * The PIN is optional and only used when unlocking.
 */
data class SetDeviceStateRequest(
    @SerializedName("status")
    val status: String,
    @SerializedName("pin")
    val pin: String? = null
)
