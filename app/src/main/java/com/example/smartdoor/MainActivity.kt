package com.example.smartdoor

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var bluetoothAdapter: BluetoothAdapter
    private val discoveredDevices = mutableListOf<BluetoothDevice>()
    private lateinit var spinnerAdapter: ArrayAdapter<String>
    private lateinit var tvStatus: TextView
    private lateinit var actionsLayout: LinearLayout
    private lateinit var tvRfidStatus: TextView

    private var btSocket: BluetoothSocket? = null
    private var isConnecting = false

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val PREFS_RFID = "rfid_prefs"
        private const val PREF_LAST_UID = "last_uid"
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        loadPairedDevices()
    }

    private val enableBtLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode != Activity.RESULT_OK) {
            toast("Bluetooth must be enabled")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        val spinner = findViewById<Spinner>(R.id.spinnerDevices)
        val btnDiscover = findViewById<Button>(R.id.btnDiscover)
        val btnConnect = findViewById<Button>(R.id.btnConnect)
        val btnUnlock = findViewById<Button>(R.id.btnUnlock)
        val btnLock = findViewById<Button>(R.id.btnLock)
        val btnGoToSetPin = findViewById<Button>(R.id.btnGoToSetPin)
        val btnAddRfid = findViewById<Button>(R.id.btnAddRfid)
        val btnClearRfid = findViewById<Button>(R.id.btnClearRfid)
        actionsLayout = findViewById(R.id.actionsLayout)
        tvRfidStatus = findViewById(R.id.tvRfidStatus)

        spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, mutableListOf())
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = btManager.adapter

        val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        registerReceiver(receiver, filter)

        btnDiscover.setOnClickListener { startDiscovery() }
        btnConnect.setOnClickListener { connectToSelectedDevice() }
        btnUnlock.setOnClickListener { sendCommand("O") } // Send 'O' for Open/Unlock
        btnLock.setOnClickListener { sendCommand("L") }   // Send 'L' for Lock
        btnGoToSetPin.setOnClickListener { goToSetPin() }
        btnAddRfid.setOnClickListener { goToAddRfid() }
        btnClearRfid.setOnClickListener { clearRfid() }

        requestPermissions()
        loadPairedDevices()
        updateRfidStatus()
    }

    override fun onResume() {
        super.onResume()
        updateRfidStatus()
    }

    private fun loadPairedDevices() {
        if (!hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) return

        discoveredDevices.clear()
        spinnerAdapter.clear()

        bluetoothAdapter.bondedDevices.forEach { device ->
            if (discoveredDevices.none { it.address == device.address }) {
                discoveredDevices.add(device)
                spinnerAdapter.add("${device.name ?: "Paired Device"} (${device.address})")
            }
        }
        spinnerAdapter.notifyDataSetChanged()
        if (discoveredDevices.isEmpty()) {
            tvStatus.text = "No paired devices found."
            actionsLayout.visibility = View.GONE
        }
    }

    private fun getSelectedDevice(): BluetoothDevice? {
        val pos = findViewById<Spinner>(R.id.spinnerDevices).selectedItemPosition
        if (pos < 0 || pos >= discoveredDevices.size) return null
        return discoveredDevices[pos]
    }

    private fun startDiscovery() {
        if (!bluetoothAdapter.isEnabled) {
            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        if (!hasPermission(Manifest.permission.BLUETOOTH_SCAN)) {
            requestPermissions()
            return
        }

        tvStatus.text = "Scanning..."
        if (bluetoothAdapter.isDiscovering) bluetoothAdapter.cancelDiscovery()
        bluetoothAdapter.startDiscovery()
    }

    private fun connectT oSelectedDevice() {
        val device = getSelectedDevice() ?: run {
            toast("Please select a device from the list")
            return
        }
        connectToDevice(device, null)
    }

    private fun sendCommand(cmd: String) {
        val device = getSelectedDevice() ?: run {
            toast("Please select a device from the list")
            return
        }

        connectToDevice(device, cmd)
    }

    private fun connectToDevice(device: BluetoothDevice, cmd: String?) {
        if (!hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
            requestPermissions()
            toast("Bluetooth permission required")
            return
        }
        if (isConnecting) {
            toast("Connection in progress...")
            return
        }

        thread {
            try {
                isConnecting = true
                runOnUiThread { tvStatus.text = "Connecting to ${device.name ?: device.address}..." }

                if (btSocket?.remoteDevice?.address != device.address) {
                    btSocket?.close() // Close connection if it's to a different device
                    btSocket = null
                }

                if (btSocket == null || !btSocket!!.isConnected) {
                    if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) { return@thread }
                    btSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                    if (bluetoothAdapter.isDiscovering) bluetoothAdapter.cancelDiscovery()
                    btSocket!!.connect()
                }

                runOnUiThread {
                    actionsLayout.visibility = View.VISIBLE
                    tvStatus.text = "Connected to ${device.name ?: device.address}"
                }

                if (cmd != null) {
                    val payload = formatCommand(cmd)
                    btSocket!!.outputStream.write(payload.toByteArray(Charsets.US_ASCII))
                    runOnUiThread { tvStatus.text = "Sent command: '${cmd.trim()}' to ${device.name ?: device.address}" }
                }

            } catch (e: IOException) {
                e.printStackTrace()
                runOnUiThread { tvStatus.text = "Connection failed: ${e.message}" }
                btSocket = null
            } finally {
                isConnecting = false
            }
        }
    }

    private fun formatCommand(cmd: String): String {
        return if (cmd.endsWith("\n")) cmd else "$cmd\n"
    }

    private fun goToSetPin() {
        val device = getSelectedDevice() ?: run {
            toast("Please select a device from the list")
            return
        }
        closeCurrentSocket()
        val intent = Intent(this, SetPinActivity::class.java)
        intent.putExtra(SetPinActivity.EXTRA_DEVICE_ADDRESS, device.address)
        intent.putExtra(SetPinActivity.EXTRA_DEVICE_NAME, device.name ?: device.address)
        startActivity(intent)
    }

    private fun goToAddRfid() {
        val device = getSelectedDevice() ?: run {
            toast("Please select a device from the list")
            return
        }
        closeCurrentSocket()
        val intent = Intent(this, AddRfidActivity::class.java)
        intent.putExtra(AddRfidActivity.EXTRA_DEVICE_ADDRESS, device.address)
        intent.putExtra(AddRfidActivity.EXTRA_DEVICE_NAME, device.name ?: device.address)
        startActivity(intent)
    }

    private fun clearRfid() {
        sendCommand("R")
        getSharedPreferences(PREFS_RFID, MODE_PRIVATE).edit()
            .remove(PREF_LAST_UID)
            .apply()
        updateRfidStatus()
    }

    private fun closeCurrentSocket() {
        try {
            btSocket?.close()
        } catch (_: IOException) {}
        btSocket = null
    }

    private fun updateRfidStatus() {
        val uid = getSharedPreferences(PREFS_RFID, MODE_PRIVATE).getString(PREF_LAST_UID, null)
        tvRfidStatus.text = if (uid.isNullOrEmpty()) "RFID: Not set" else "RFID: $uid"
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        else
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

                    device ?: return
                    if (!hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) return

                    if (discoveredDevices.none { it.address == device.address }) {
                        discoveredDevices.add(device)
                        spinnerAdapter.add("${device.name ?: "Unknown Device"} (${device.address})")
                        spinnerAdapter.notifyDataSetChanged()
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    tvStatus.text = "Discovery finished."
                }
            }
        }
    }

    private fun requestPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_FINE_LOCATION)
        }
        permissionLauncher.launch(perms)
    }

    private fun hasPermission(p: String): Boolean = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
        try {
            btSocket?.close()
        } catch (_: IOException) {}
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

}
