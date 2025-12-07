package com.example.smartdoor

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.smartdoor.api.RetrofitClient
import com.example.smartdoor.models.Device
import com.example.smartdoor.models.DeviceListResponse
import com.example.smartdoor.models.SetDeviceStateRequest
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class MainActivity : AppCompatActivity() {

    private lateinit var bluetoothAdapter: BluetoothAdapter
    private val discoveredDevices = mutableListOf<Any>()
    private lateinit var spinnerAdapter: ArrayAdapter<String>
    private lateinit var tvStatus: TextView
    private lateinit var actionsLayout: LinearLayout

    private val requestMultiplePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { /* ... */ }
    private val requestEnableBluetooth = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { /* ... */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Initialize Views
        tvStatus = findViewById(R.id.tvStatus)
        actionsLayout = findViewById(R.id.actionsLayout)
        val spinner = findViewById<Spinner>(R.id.spinnerDevices)
        val btnDiscover = findViewById<Button>(R.id.btnDiscover)
        val btnLock = findViewById<Button>(R.id.btnLock)
        val btnUnlock = findViewById<Button>(R.id.btnUnlock)
        val btnGoToSetPin = findViewById<Button>(R.id.btnGoToSetPin)
        val btnGoToDemoSimulator = findViewById<Button>(R.id.btnGoToDemoSimulator)

        spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, mutableListOf<String>())
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                actionsLayout.visibility = if (position >= 0) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(parent: AdapterView<*>) {
                actionsLayout.visibility = View.GONE
            }
        }

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter
        registerReceiver(receiver, IntentFilter(BluetoothDevice.ACTION_FOUND))

        btnDiscover.setOnClickListener { startDiscovery() }
        btnLock.setOnClickListener { handleDeviceAction("locked") }
        btnUnlock.setOnClickListener { showPinPrompt() }

        btnGoToSetPin.setOnClickListener {
            val selectedDevice = getSelectedDevice()
            if (selectedDevice != null) {
                val deviceId = if (selectedDevice is Device) selectedDevice.id else (selectedDevice as BluetoothDevice).address
                val intent = Intent(this, SetPinActivity::class.java)
                intent.putExtra("DEVICE_ID", deviceId)
                startActivity(intent)
            } else {
                Toast.makeText(this, "Please select a device first.", Toast.LENGTH_SHORT).show()
            }
        }

        btnGoToDemoSimulator.setOnClickListener {
            val demoDevice = discoveredDevices.filterIsInstance<Device>().firstOrNull()
            if (demoDevice != null) {
                val intent = Intent(this, DemoDeviceActivity::class.java)
                intent.putExtra("DEVICE_ID", demoDevice.id)
                startActivity(intent)
            } else {
                Toast.makeText(this, "Demo device not loaded. Please Discover first.", Toast.LENGTH_SHORT).show()
            }
        }

        requestPermissions()
    }

    private fun getSelectedDevice(): Any? {
        val position = (findViewById<Spinner>(R.id.spinnerDevices)).selectedItemPosition
        return discoveredDevices.getOrNull(position)
    }

    private fun showPinPrompt() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Enter PIN")

        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        builder.setView(input)

        builder.setPositiveButton("OK") { _, _ ->
            val pin = input.text.toString()
            handleDeviceAction("unlocked", pin)
        }
        builder.setNegativeButton("Cancel") { dialog, _ -> dialog.cancel() }

        builder.show()
    }

    private fun handleDeviceAction(action: String, pin: String? = null) {
        if (action == "unlocked" && pin == null) {
            showPinPrompt()
            return
        }

        when (val selectedDevice = getSelectedDevice()) {
            is Device -> setDemoDeviceState(selectedDevice.id, action, pin) // Pass the pin for unlocking
            is BluetoothDevice -> {
                val deviceName = if (hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) selectedDevice.name else selectedDevice.address
                val pinText = if (action == "unlocked") " with PIN $pin" else ""
                tvStatus.text = "Simulating '$action' for $deviceName$pinText"
                Handler(Looper.getMainLooper()).postDelayed({ tvStatus.text = "Simulated RX: OK" }, 400)
            }
            null -> Toast.makeText(this, "No device selected.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setDemoDeviceState(deviceId: String, status: String, pin: String?) {
        tvStatus.text = "Setting state to $status..."
        val request = SetDeviceStateRequest(status = status, pin = pin)
        RetrofitClient.instance.setDeviceState(deviceId, request).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                tvStatus.text = if (response.isSuccessful) "Demo state set to $status" else "Error: ${response.code()} (Incorrect PIN?)"
            }
            override fun onFailure(call: Call<Void>, t: Throwable) {
                tvStatus.text = "Network Error: ${t.message}"
            }
        })
    }

    private fun startDiscovery() {
        if (!bluetoothAdapter.isEnabled) {
            promptEnableBluetooth()
            return
        }
        discoveredDevices.clear()
        spinnerAdapter.clear()
        spinnerAdapter.notifyDataSetChanged()
        actionsLayout.visibility = View.GONE
        tvStatus.text = "Scanning..."

        fetchBackendDevices()

        if (hasPermission(Manifest.permission.BLUETOOTH_SCAN)) {
            if (bluetoothAdapter.isDiscovering) bluetoothAdapter.cancelDiscovery()
            bluetoothAdapter.startDiscovery()
        } else {
            requestPermissions()
        }
    }

    private fun fetchBackendDevices() {
        RetrofitClient.instance.getDevices().enqueue(object : Callback<DeviceListResponse> {
            override fun onResponse(call: Call<DeviceListResponse>, response: Response<DeviceListResponse>) {
                if (response.isSuccessful) {
                    response.body()?.devices?.forEach { device ->
                        if (discoveredDevices.none { it is Device && it.id == device.id }) {
                            discoveredDevices.add(0, device)
                            spinnerAdapter.insert("${device.name} (Demo)", 0)
                        }
                    }
                    spinnerAdapter.notifyDataSetChanged()
                    if (!bluetoothAdapter.isDiscovering) tvStatus.text = "Discovery finished."
                } else {
                    Toast.makeText(this@MainActivity, "Failed to fetch server devices", Toast.LENGTH_SHORT).show()
                }
            }
            override fun onFailure(call: Call<DeviceListResponse>, t: Throwable) {
                Toast.makeText(this@MainActivity, "Network error fetching devices", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (BluetoothDevice.ACTION_FOUND == intent.action) {
                val device: BluetoothDevice? = getDeviceFromIntent(intent)
                device?.let { bluetoothDevice ->
                    if (hasPermission(Manifest.permission.BLUETOOTH_CONNECT) && bluetoothDevice.name != null) {
                        if (discoveredDevices.none { it is BluetoothDevice && it.address == bluetoothDevice.address }) {
                            discoveredDevices.add(bluetoothDevice)
                            spinnerAdapter.add(bluetoothDevice.name)
                            spinnerAdapter.notifyDataSetChanged()
                        }
                    }
                }
            }
        }
    }

    private fun getDeviceFromIntent(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }
    private fun hasPermission(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    private fun requestPermissions() {
        val permissionsToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_FINE_LOCATION)
        }
        requestMultiplePermissions.launch(permissionsToRequest)
    }
    private fun promptEnableBluetooth() { /* Implementation omitted for brevity */ }
    private fun cancelDiscovery() {  if (hasPermission(Manifest.permission.BLUETOOTH_SCAN) && bluetoothAdapter.isDiscovering) { bluetoothAdapter.cancelDiscovery() } }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
        if(this::bluetoothAdapter.isInitialized) cancelDiscovery()
    }
}
