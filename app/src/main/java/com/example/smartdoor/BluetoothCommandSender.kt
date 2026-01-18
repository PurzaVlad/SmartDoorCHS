package com.example.smartdoor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import android.bluetooth.BluetoothAdapter
import android.os.Handler
import android.os.Looper
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

object BluetoothCommandSender {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun send(
        context: Context,
        deviceAddress: String,
        command: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!hasConnectPermission(context)) {
            onResult(false, "Bluetooth permission required")
            return
        }

        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null) {
            onResult(false, "Bluetooth not available on this device")
            return
        }

        val mainHandler = Handler(Looper.getMainLooper())
        thread {
            var socket = null as android.bluetooth.BluetoothSocket?
            try {
                val device = adapter.getRemoteDevice(deviceAddress)
                socket = device.createRfcommSocketToServiceRecord(sppUuid)
                if (adapter.isDiscovering) adapter.cancelDiscovery()
                socket.connect()

                val payload = if (command.endsWith("\n")) command else "$command\n"
                socket.outputStream.write(payload.toByteArray(Charsets.US_ASCII))
                mainHandler.post { onResult(true, "Command sent to ${device.name ?: device.address}") }
            } catch (e: IOException) {
                mainHandler.post { onResult(false, "Bluetooth error: ${e.message}") }
            } finally {
                try {
                    socket?.close()
                } catch (_: IOException) { }
            }
        }
    }

    private fun hasConnectPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }
}
