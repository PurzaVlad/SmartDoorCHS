package com.example.smartdoor.models

import com.google.gson.annotations.SerializedName

data class SetPinRequest(
    @SerializedName("old_pin")
    val oldPin: String,
    @SerializedName("new_pin")
    val newPin: String
)
