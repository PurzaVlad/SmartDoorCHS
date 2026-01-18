package com.example.smartdoor

import android.app.PendingIntent
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class AddRfidActivity : AppCompatActivity() {

    private var deviceAddress: String? = null
    private var deviceName: String? = null
    private var nfcAdapter: NfcAdapter? = null
    private lateinit var pendingIntent: PendingIntent
    private lateinit var tvStatus: TextView
    private lateinit var tvUid: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_rfid)

        tvStatus = findViewById(R.id.tvNfcStatus)
        tvUid = findViewById(R.id.tvUid)
        findViewById<Button>(R.id.btnClose).setOnClickListener { finish() }

        deviceAddress = intent.getStringExtra(EXTRA_DEVICE_ADDRESS)
        deviceName = intent.getStringExtra(EXTRA_DEVICE_NAME)
        if (deviceAddress == null) {
            Toast.makeText(this, "Bluetooth device is missing.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        requestBluetoothPermissionIfNeeded()

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        if (nfcAdapter == null) {
            tvStatus.text = "NFC is not available on this phone"
            return
        }

        val intentFlags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        val nfcIntent = Intent(this, javaClass).addFlags(intentFlags)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        pendingIntent = PendingIntent.getActivity(this, 0, nfcIntent, flags)
    }

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) return
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1002)
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.enableForegroundDispatch(this, pendingIntent, null, null)
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableForegroundDispatch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tag: Tag? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
            }
        handleTag(tag)
    }

    private fun handleTag(tag: Tag?) {
        if (tag == null) return
        val uidHex = tag.id.joinToString("") { "%02X".format(it) }
        tvUid.text = "UID: $uidHex"
        tvStatus.text = "Sending UID to ${deviceName ?: "device"}..."

        BluetoothCommandSender.send(this, deviceAddress!!, "A$uidHex") { success, message ->
            tvStatus.text = message
            if (success) {
                getSharedPreferences(PREFS_RFID, MODE_PRIVATE).edit()
                    .putString(PREF_LAST_UID, uidHex)
                    .apply()
            }
        }
    }

    companion object {
        const val EXTRA_DEVICE_ADDRESS = "EXTRA_DEVICE_ADDRESS"
        const val EXTRA_DEVICE_NAME = "EXTRA_DEVICE_NAME"
        private const val PREFS_RFID = "rfid_prefs"
        private const val PREF_LAST_UID = "last_uid"
    }
}
