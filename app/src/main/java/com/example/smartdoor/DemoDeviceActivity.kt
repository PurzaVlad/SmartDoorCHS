package com.example.smartdoor

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.smartdoor.api.RetrofitClient
import com.example.smartdoor.models.DeviceDetailResponse
import com.example.smartdoor.models.SetDeviceStateRequest
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class DemoDeviceActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvDeviceStatus: TextView
    private var enteredPin = ""
    private var deviceId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_demo_device)

        deviceId = intent.getStringExtra("DEVICE_ID")
        if (deviceId == null) {
            Toast.makeText(this, "Device ID not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        tvStatus = findViewById(R.id.tvDemoStatus)
        tvDeviceStatus = findViewById(R.id.tvDeviceStatus)
        updateStatus()

        setupKeypad()
    }

    override fun onResume() {
        super.onResume()
        fetchDeviceStatus()
    }

    private fun fetchDeviceStatus() {
        deviceId?.let {
            tvDeviceStatus.text = "Status: Fetching..."
            RetrofitClient.instance.getDevice(it).enqueue(object : Callback<DeviceDetailResponse> {
                override fun onResponse(call: Call<DeviceDetailResponse>, response: Response<DeviceDetailResponse>) {
                    if (response.isSuccessful) {
                        val deviceStatus = response.body()?.device?.status
                        tvDeviceStatus.text = "Status: ${deviceStatus?.replaceFirstChar { it.uppercase() } ?: "Unknown"}"
                    } else {
                        tvDeviceStatus.text = "Status: Error (${response.code()})"
                    }
                }

                override fun onFailure(call: Call<DeviceDetailResponse>, t: Throwable) {
                    tvDeviceStatus.text = "Status: Network Error"
                }
            })
        }
    }

    private fun attemptUnlock() {
        if (enteredPin.isEmpty()) {
            Toast.makeText(this, "Please enter a PIN", Toast.LENGTH_SHORT).show()
            return
        }

        updateStatus("Unlocking...")
        val request = SetDeviceStateRequest(status = "unlocked", pin = enteredPin)

        deviceId?.let {
            RetrofitClient.instance.setDeviceState(it, request).enqueue(object : Callback<Void> {
                override fun onResponse(call: Call<Void>, response: Response<Void>) {
                    if (response.isSuccessful) {
                        updateStatus("Unlocked!")
                        fetchDeviceStatus() // Refresh the status
                    } else {
                        updateStatus("Invalid PIN")
                    }
                    enteredPin = "" // Reset PIN after attempt
                }

                override fun onFailure(call: Call<Void>, t: Throwable) {
                    updateStatus("Network Error")
                    enteredPin = ""
                }
            })
        }
    }

    private fun setupKeypad() {
        val buttonIds = arrayOf(
            R.id.btnKey1, R.id.btnKey2, R.id.btnKey3,
            R.id.btnKey4, R.id.btnKey5, R.id.btnKey6,
            R.id.btnKey7, R.id.btnKey8, R.id.btnKey9, R.id.btnKey0
        )

        buttonIds.forEach { id ->
            findViewById<Button>(id).setOnClickListener { onNumberClick(it as Button) }
        }

        findViewById<Button>(R.id.btnKeyClear).setOnClickListener { clearPin() }
        findViewById<Button>(R.id.btnKeyEnter).setOnClickListener { attemptUnlock() } // Changed to call attemptUnlock
    }

    private fun onNumberClick(button: Button) {
        if (enteredPin.length < 6) {
            enteredPin += button.text
            updateStatus()
        }
    }

    private fun clearPin() {
        enteredPin = ""
        updateStatus("Enter PIN")
    }

    private fun updateStatus(message: String? = null) {
        tvStatus.text = message ?: "PIN: ${enteredPin.map { '*' }.joinToString("")}"
    }
}
