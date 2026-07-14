package com.example.wipenet.vpn

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log

class VPNService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private val engine = VPNEngine()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        when (action) {
            "STOP_VPN" -> {
                Log.d("Wipenet", "Получена команда на остановку VPN")
                stopVpn()
                return START_NOT_STICKY
            }
            "START_VPN" -> {
                Log.d("Wipenet", "Получена команда на запуск VPN")
                val configJson = intent.getStringExtra("CONFIG_JSON")
                if (configJson != null) {
                    startVpn(configJson)
                }
            }
        }
        return START_STICKY
    }

    private fun startVpn(configJson: String) {
        // Защита: если уже запущен, сначала останавливаем старый
        if (vpnInterface != null) {
            engine.stop()
            vpnInterface?.close()
        }

        val builder = Builder()
            .setSession("Wipenet")
            .addAddress("172.19.0.1", 30)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("8.8.8.8")
            .setMtu(1500)

        try {
            vpnInterface = builder.establish()
            vpnInterface?.let { pfd ->
                engine.start(configJson, pfd.fd)
                Log.d("Wipenet", "Туннель открыт. Трафик пошел вникуда (пока нет ядра).")
            }
        } catch (e: Exception) {
            Log.e("Wipenet", "Ошибка при создании TUN: ${e.message}")
        }
    }

    private fun stopVpn() {
        engine.stop() // Останавливаем ядро
        try {
            vpnInterface?.close() // Закрываем системную трубу
        } catch (e: Exception) {
            Log.e("Wipenet", "Ошибка при закрытии интерфейса: ${e.message}")
        }
        vpnInterface = null
        stopSelf() // Команда Android: "Убей этот сервис"
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }
}