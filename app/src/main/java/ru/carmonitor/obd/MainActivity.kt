
package ru.carmonitor.obd

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.bluetooth.BluetoothAdapter
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.core.app.ActivityCompat

class MainActivity : Activity() {

    private lateinit var spinner: Spinner
    private lateinit var status: TextView
    private lateinit var connect: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            setBackgroundColor(0xFF111820.toInt())
        }

        fun label(s: String, size: Float = 16f) =
            TextView(this).apply {
                text = s
                textSize = size
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(0, 10, 0, 10)
            }

        box.addView(label("CAR MONITOR", 24f))
        box.addView(label("Honda Freed GB3 • OBD-II Bluetooth Classic"))
        box.addView(label("Выбери сопряжённый адаптер ELM327:"))

        spinner = Spinner(this)
        box.addView(spinner)

        connect = Button(this).apply {
            text = "ПОДКЛЮЧИТЬСЯ"
        }
        box.addView(connect)

        status = label("Статус: ожидание подключения")
        box.addView(status)

        box.addView(label(
            "После подключения добавь виджет CAR MONITOR на главный экран.",
            14f
        ))

        setContentView(box)

        connect.setOnClickListener {
            connectToObd()
        }

        checkBluetoothPermission()
    }

    private fun checkBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= 31 &&
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                42
            )
        } else {
            loadDevices()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        results: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, results)

        if (requestCode == 42) {
            if (results.isNotEmpty() &&
                results[0] == PackageManager.PERMISSION_GRANTED
            ) {
                loadDevices()
            } else {
                status.text = "Нет разрешения Bluetooth"
            }
        }
    }

    private fun loadDevices() {
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()

            if (adapter == null) {
                status.text = "Bluetooth не поддерживается"
                return
            }

            val devices = adapter.bondedDevices.filter {
                it.name?.contains("ELM", true) == true ||
                it.name?.contains("OBD", true) == true
            }

            val list = devices.map {
                DeviceItem(it.name ?: "OBD", it.address)
            }

            spinner.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                list
            )

            status.text = if (list.isEmpty()) {
                "Адаптер не найден. Проверь сопряжение Bluetooth."
            } else {
                "Найдено адаптеров: ${list.size}"
            }

        } catch (e: Exception) {
            status.text = "Ошибка Bluetooth: ${e.message}"
        }
    }

    private fun connectToObd() {
        try {
            if (Build.VERSION.SDK_INT >= 31 &&
                ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                checkBluetoothPermission()
                return
            }

            val device = spinner.selectedItem as? DeviceItem

            if (device == null) {
                status.text = "Сначала выбери ELM327"
                return
            }

            status.text = "Запуск подключения к ${device.label}..."

            val intent = Intent(this, ObdService::class.java)
                .putExtra("address", device.address)

            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }

            Toast.makeText(
                this,
                "Запрос подключения отправлен",
                Toast.LENGTH_LONG
            ).show()

            status.text = "Служба запущена. Проверяем ELM327..."

        } catch (e: Exception) {
            status.text = "Ошибка запуска: ${e.javaClass.simpleName}: ${e.message}"

            Toast.makeText(
                this,
                "Ошибка: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    data class DeviceItem(
        val label: String,
        val address: String
    ) {
        override fun toString() = "$label ($address)"
    }
}
