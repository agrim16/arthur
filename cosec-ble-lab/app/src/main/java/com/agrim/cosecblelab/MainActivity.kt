package com.agrim.cosecblelab

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var results: LinearLayout
    private var scanning = false
    private val seen = linkedSetOf<String>()

    private val scanner by lazy {
        (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager)
            .adapter?.bluetoothLeScanner
    }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            runOnUiThread {
                val name = result.scanRecord?.deviceName ?: result.device.name ?: "Unnamed BLE device"
                val key = result.device.address
                if (seen.add(key)) {
                    val services = result.scanRecord?.serviceUuids
                        ?.joinToString { it.uuid.toString() } ?: "No advertised service UUIDs"
                    val item = TextView(this@MainActivity).apply {
                        text = "$name\nSignal: ${result.rssi} dBm\nServices: $services\n"
                        textSize = 14f
                        setPadding(12, 14, 12, 14)
                    }
                    results.addView(item)
                } else {
                    // Keep the first sighting only; this screen is for discovery, not tracking.
                }
                status.text = "Scanning… ${seen.size} device(s) found"
            }
        }

        override fun onScanFailed(errorCode: Int) {
            runOnUiThread {
                scanning = false
                status.text = "Scan failed (code $errorCode)"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 28, 20, 20)
            setBackgroundColor(0xFF101713.toInt())
        }
        val heading = TextView(this).apply {
            text = "COSEC BLE Lab"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
        }
        val subtitle = TextView(this).apply {
            text = "BLE discovery · local diagnostics"
            textSize = 14f
            setTextColor(0xFFB8C8BE.toInt())
            setPadding(0, 6, 0, 18)
        }
        status = TextView(this).apply {
            text = "Ready. Scan only in an area where you have permission."
            textSize = 14f
            setTextColor(0xFFE1EEE6.toInt())
            setPadding(0, 8, 0, 14)
        }
        val start = Button(this).apply {
            text = "Start scan"
            setOnClickListener { startBleScan() }
        }
        val stop = Button(this).apply {
            text = "Stop scan"
            setOnClickListener { stopBleScan() }
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(start, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(stop, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        results = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scroll = ScrollView(this).apply { addView(results) }
        root.addView(heading)
        root.addView(subtitle)
        root.addView(status)
        root.addView(controls)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        ) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun startBleScan() {
        val missing = requiredPermissions().filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 41)
            status.text = "Grant the requested Bluetooth permission, then tap Start scan."
            return
        }
        val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Turn on Bluetooth, then tap Start scan."
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            return
        }
        val bleScanner = scanner
        if (bleScanner == null) {
            status.text = "This phone does not expose a BLE scanner."
            return
        }
        if (scanning) return
        seen.clear()
        results.removeAllViews()
        try {
            bleScanner.startScan(callback)
            scanning = true
            status.text = "Scanning nearby BLE advertisements…"
        } catch (e: SecurityException) {
            status.text = "Bluetooth permission missing. Check app permissions."
        }
    }

    private fun stopBleScan() {
        if (!scanning) return
        try {
            scanner?.stopScan(callback)
        } catch (_: SecurityException) { }
        scanning = false
        status.text = "Scan stopped · ${seen.size} device(s) discovered"
    }

    override fun onPause() {
        stopBleScan()
        super.onPause()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            Toast.makeText(this, "Permission granted. Tap Start scan.", Toast.LENGTH_SHORT).show()
        } else if (requestCode == 41) {
            status.text = "Bluetooth permission was not granted."
        }
    }
}
