package com.example.smartdoor

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class SetPinActivity : AppCompatActivity() {

    private var deviceAddress: String? = null
    private var deviceName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_set_pin)

        deviceAddress = intent.getStringExtra(EXTRA_DEVICE_ADDRESS)
        deviceName = intent.getStringExtra(EXTRA_DEVICE_NAME)
        if (deviceAddress == null) {
            Toast.makeText(this, "Bluetooth device is missing.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        requestBluetoothPermissionIfNeeded()

        val etNewPin = findViewById<EditText>(R.id.etNewPin)
        val etConfirmPin = findViewById<EditText>(R.id.etConfirmPin)
        val btnSubmit = findViewById<Button>(R.id.btnSubmitPin)
        val tvStatus = findViewById<TextView>(R.id.tvSetPinStatus)

        btnSubmit.setOnClickListener {
            val newPin = etNewPin.text.toString().trim()
            val confirmPin = etConfirmPin.text.toString().trim()

            if (newPin.isEmpty() || confirmPin.isEmpty()) {
                Toast.makeText(this, "Both PIN fields are required.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (newPin != confirmPin) {
                Toast.makeText(this, "PINs do not match.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (newPin.length != 7) {
                Toast.makeText(this, "PIN must be 7 digits.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            tvStatus.text = "Sending new PIN to ${deviceName ?: "device"}..."
            BluetoothCommandSender.send(
                this,
                deviceAddress!!,
                "P$newPin"
            ) { success, message ->
                tvStatus.text = message
                if (success) {
                    etNewPin.text.clear()
                    etConfirmPin.text.clear()
                }
            }
        }
    }

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) return
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1001)
    }

    companion object {
        const val EXTRA_DEVICE_ADDRESS = "EXTRA_DEVICE_ADDRESS"
        const val EXTRA_DEVICE_NAME = "EXTRA_DEVICE_NAME"
    }
}
