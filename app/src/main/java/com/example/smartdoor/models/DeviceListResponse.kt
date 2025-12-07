package com.example.smartdoor.models

/**
 * This class is designed to match the JSON structure from the server's /devices endpoint,
 * which wraps the device list in an object.
 */
data class DeviceListResponse(
    val success: Boolean,
    val devices: List<Device>
)
