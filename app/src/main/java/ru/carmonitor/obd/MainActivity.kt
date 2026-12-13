package ru.carmonitor.obd

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.*
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import androidx.core.app.ActivityCompat

class MainActivity : Activity() {
    private val requestCode = 42
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            setBackgroundColor(0xFF111820.toInt())
        }
        fun label(s: String, size: Float = 16f) = TextView(this).apply {
            text = s; textSize = size; setTextColor(0xFFFFFFFF.toInt()); setPadding(0, 10, 0, 10)
        }
        box.addView(label("CAR MONITOR", 24f))
        box.addView(label("Honda Freed GB3 • OBD-II Bluetooth Classic"))
        box.addView(label("Выбери ранее сопряжённый адаптер ELM327:"))
        val spinner = Spinner(this)
        box.addView(spinner)
        val connect = Button(this).apply { text = "ПОДКЛЮЧИТЬСЯ" }
        box.addView(connect)
        box.addView(label("После подключения добавь виджет CAR MONITOR на главный экран."))
        box.addView(label("Важно: значения доступны только если ЭБУ и адаптер поддерживают соответствующие PID.", 13f))
        setContentView(box)

        if (Build.VERSION.SDK_INT >= 31 &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), requestCode)
        } else loadDevices(spinner, connect)
        connect.setOnClickListener {
            val device = spinner.selectedItem as? DeviceItem
            if (device != null) {
                val i = Intent(this, ObdService::class.java).putExtra("address", device.address)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                Toast.makeText(this, "Подключение запущено", Toast.LENGTH_SHORT).show()
            }
        }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == this.requestCode && results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) {
            val root = (findViewById<Spinner>(android.R.id.content))
            // Recreate safely so paired devices are loaded after permission grant.
            recreate()
        }
    }
    private fun loadDevices(spinner: Spinner, connect: Button) {
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
            val devices = adapter?.bondedDevices?.filter { it.name?.contains("ELM", true) == true || it.name?.contains("OBD", true) == true }
                ?: emptyList()
            val list = devices.map { DeviceItem(it.name ?: "OBD adapter", it.address) }
            spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, list)
            if (list.isEmpty()) Toast.makeText(this, "Сначала сопряги ELM327 в настройках Bluetooth Android", Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Разреши доступ к Bluetooth", Toast.LENGTH_LONG).show()
        }
    }
    data class DeviceItem(val label: String, val address: String) {
        override fun toString() = "$label  ($address)"
    }
}
