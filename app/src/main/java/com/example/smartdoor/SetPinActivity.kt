package com.example.smartdoor

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.smartdoor.api.RetrofitClient
import com.example.smartdoor.models.SetPinRequest
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class SetPinActivity : AppCompatActivity() {

    private var deviceId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_set_pin)

        deviceId = intent.getStringExtra("DEVICE_ID")
        if (deviceId == null) {
            Toast.makeText(this, "Device ID is missing.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val etOldPin = findViewById<EditText>(R.id.etOldPin)
        val etNewPin = findViewById<EditText>(R.id.etNewPin)
        val btnSubmit = findViewById<Button>(R.id.btnSubmitPin)
        val tvStatus = findViewById<TextView>(R.id.tvSetPinStatus)

        btnSubmit.setOnClickListener {
            val oldPin = etOldPin.text.toString().trim()
            val newPin = etNewPin.text.toString().trim()

            if (oldPin.isEmpty() || newPin.isEmpty()) {
                Toast.makeText(this, "Both PINs are required.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            tvStatus.text = "Setting new PIN..."
            val request = SetPinRequest(oldPin = oldPin, newPin = newPin)

            RetrofitClient.instance.setPin(deviceId!!, request).enqueue(object : Callback<Void> {
                override fun onResponse(call: Call<Void>, response: Response<Void>) {
                    tvStatus.text = if (response.isSuccessful) "PIN updated successfully!" else "Error: ${response.code()} - Check old PIN"
                }

                override fun onFailure(call: Call<Void>, t: Throwable) {
                    tvStatus.text = "Network Error: ${t.message}"
                }
            })
        }
    }
}
