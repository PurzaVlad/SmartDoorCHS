package com.example.smartdoor.api

import com.example.smartdoor.models.*
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    @POST("/login")
    fun login(@Body request: LoginRequest): Call<LoginResponse>

    @GET("/devices")
    fun getDevices(): Call<DeviceListResponse>

    @GET("/devices/{id}")
    fun getDevice(@Path("id") deviceId: String): Call<DeviceDetailResponse>

    @POST("/devices/{id}/state")
    fun setDeviceState(@Path("id") deviceId: String, @Body request: SetDeviceStateRequest): Call<Void>

    @POST("/devices/{id}/pin") // Corrected path to match server
    fun setPin(@Path("id") deviceId: String, @Body request: SetPinRequest): Call<Void>

    // The verifyPin function is removed as it does not exist on the server.
}
