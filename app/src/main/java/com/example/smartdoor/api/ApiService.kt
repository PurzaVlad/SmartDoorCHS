package com.example.smartdoor.api

import com.example.smartdoor.models.LoginRequest
import com.example.smartdoor.models.LoginResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

interface ApiService {

    @POST("/login")
    fun login(@Body request: LoginRequest): Call<LoginResponse>
}