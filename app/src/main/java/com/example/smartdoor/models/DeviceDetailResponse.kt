package com.example.smartdoor.models

import com.google.gson.annotations.SerializedName

/**
 * This class is designed to match the server's response for the /devices/{id} endpoint,
 * which wraps the device details in an object.
 */
data class DeviceDetailResponse(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("device")
    val device: Device
)
