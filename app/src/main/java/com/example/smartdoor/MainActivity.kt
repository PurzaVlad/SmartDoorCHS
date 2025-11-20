package com.example.smartdoor

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var isConnected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        val tvStatus    = findViewById<TextView>(R.id.tvStatus)
        val spinner     = findViewById<Spinner>(R.id.spinnerDevices)
        val btnRefresh  = findViewById<Button>(R.id.btnRefresh)
        val btnConnect  = findViewById<Button>(R.id.btnConnect)
        val btnUnlock   = findViewById<Button>(R.id.btnUnlock)
        val btnSet      = findViewById<Button>(R.id.btnSet)
        val etPin       = findViewById<EditText>(R.id.etPin)
        val etOldPin    = findViewById<EditText>(R.id.etOldPin)
        val etNewPin    = findViewById<EditText>(R.id.etNewPin)

        fun setStatus(s: String) { tvStatus.text = s }
        fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

        setStatus("Demo mode: UI only (no Bluetooth)")

        btnRefresh.setOnClickListener {
            val demo = listOf("HC-05 (demo)", "HC-06 (demo)")
            val adp = ArrayAdapter(this, android.R.layout.simple_spinner_item, demo).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            spinner.adapter = adp
            setStatus("Found ${demo.size} demo device(s)")
        }

        btnConnect.setOnClickListener {
            val sel = spinner.selectedItem?.toString() ?: "nothing"
            setStatus("Connecting to $sel ...")
            Handler(Looper.getMainLooper()).postDelayed({
                isConnected = true
                setStatus("Connected (simulated) to $sel")
            }, 600)
        }

        btnUnlock.setOnClickListener {
            val pin = etPin.text.toString().trim()
            if (pin.isEmpty()) { toast("Enter PIN"); return@setOnClickListener }
            if (!isConnected) { setStatus("Not connected"); return@setOnClickListener }

            setStatus("TX: UNLOCK $pin")
            Handler(Looper.getMainLooper()).postDelayed({
                setStatus("RX: OK — door would open")
            }, 400)
        }

        btnSet.setOnClickListener {
            val oldP = etOldPin.text.toString().trim()
            val newP = etNewPin.text.toString().trim()
            if (oldP.isEmpty() || newP.isEmpty()) { toast("Enter old & new PIN"); return@setOnClickListener }
            if (!isConnected) { setStatus("Not connected"); return@setOnClickListener }

            setStatus("TX: SET $oldP $newP")
            Handler(Looper.getMainLooper()).postDelayed({
                setStatus("RX: OK — PIN would change")
            }, 400)
        }
    }
}
