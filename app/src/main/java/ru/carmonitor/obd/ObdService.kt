package ru.carmonitor.obd

import android.app.*
import android.appwidget.AppWidgetManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.*
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.UUID
import kotlin.concurrent.thread

class ObdService : Service() {
    @Volatile private var running = false
    private var socket: BluetoothSocket? = null
    private val spp = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val notification = Notification.Builder(this, "obd")
            .setContentTitle("CAR MONITOR")
            .setContentText("Подключение к ELM327")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .build()
        startForeground(7, notification)
        val address = intent?.getStringExtra("address") ?: return START_NOT_STICKY
        if (!running) {
            running = true
            thread { connectAndPoll(address) }
        }
        return START_STICKY
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("obd", "CAR MONITOR", NotificationManager.IMPORTANCE_LOW))
        }
    }
    private fun connectAndPoll(address: String) {
        var connected = false
        try {
            val device = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address)
            socket = device.createRfcommSocketToServiceRecord(spp)
            BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery()
            socket!!.connect()
            connected = true
            val input = BufferedReader(InputStreamReader(socket!!.inputStream))
            val out = socket!!.outputStream
            command(out, input, "ATZ")
            command(out, input, "ATE0")
            command(out, input, "ATL0")
            command(out, input, "ATS0")
            command(out, input, "ATH0")
            command(out, input, "ATSP0")
            while (running && socket?.isConnected == true) {
                val speed = pid(out, input, "010D")?.toIntOrNull()
                val rpmRaw = pid(out, input, "010C")
                val rpm = rpmRaw?.toIntOrNull()?.div(4)
                val temp = pid(out, input, "0105")?.toIntOrNull()?.minus(40)
                val voltageText = command(out, input, "ATRV").replace("V", "").trim()
                updateWidget(speed, rpm, temp, voltageText, true)
                Thread.sleep(1100)
            }
        } catch (_: Exception) {
            updateWidget(null, null, null, null, false)
        } finally {
            try { socket?.close() } catch (_: Exception) {}
            running = false
            if (!connected) updateWidget(null, null, null, null, false)
            stopSelf()
        }
    }
    private fun command(out: OutputStream, input: BufferedReader, cmd: String): String {
        out.write((cmd + "\r").toByteArray(Charsets.US_ASCII)); out.flush()
        val result = StringBuilder()
        val deadline = System.currentTimeMillis() + 1800
        while (System.currentTimeMillis() < deadline) {
            if (input.ready()) {
                val c = input.read()
                if (c == '>'.code) break
                if (c >= 0) result.append(c.toChar())
            } else Thread.sleep(20)
        }
        return result.toString().replace("\r", "").replace("\n", "").replace(" ", "").uppercase()
    }
    private fun pid(out: OutputStream, input: BufferedReader, cmd: String): String? {
        val s = command(out, input, cmd)
        val marker = when (cmd) { "010D" -> "410D"; "010C" -> "410C"; else -> "4105" }
        val p = s.indexOf(marker)
        if (p < 0 || s.length < p + marker.length + 2) return null
        val hex = s.substring(p + marker.length, p + marker.length + if (cmd == "010C") 4 else 2)
        return try {
            if (cmd == "010C") (hex.take(4).toInt(16)).toString() else hex.take(2).toInt(16).toString()
        } catch (_: Exception) { null }
    }
    private fun updateWidget(speed: Int?, rpm: Int?, temp: Int?, voltage: String?, online: Boolean) {
        val mgr = AppWidgetManager.getInstance(this)
        val ids = mgr.getAppWidgetIds(android.content.ComponentName(this, MonitorWidget::class.java))
        for (id in ids) {
            val v = RemoteViews(packageName, R.layout.widget_monitor)
            v.setTextViewText(R.id.status, if (online) "ONLINE" else "OFFLINE")
            v.setTextViewText(R.id.speed, speed?.toString() ?: "—")
            v.setTextViewText(R.id.rpm, rpm?.toString() ?: "—")
            v.setTextViewText(R.id.temp, temp?.toString() ?: "—")
            v.setTextViewText(R.id.voltage, voltage?.ifBlank { "—" } ?: "—")
            mgr.updateAppWidget(id, v)
        }
    }
    override fun onDestroy() {
        running = false
        try { socket?.close() } catch (_: Exception) {}
        super.onDestroy()
    }
}
