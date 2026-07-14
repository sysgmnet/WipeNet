package com.example.wipenet.vpn

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log

class VPNService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private lateinit var engine: VPNEngine

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        when (action) {
            "STOP_VPN" -> {
                Log.d("Wipenet", "Stop VPN command received")
                stopVpn()
                return START_NOT_STICKY
            }
            "START_VPN" -> {
                Log.d("Wipenet", "Start VPN command received")
                val configJson = intent.getStringExtra("CONFIG_JSON")
                if (configJson != null) {
                    startVpn(configJson)
                }
            }
        }
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        engine = VPNEngine(this)
    }

    private fun startVpn(configJson: String) {
        if (vpnInterface != null) {
            engine.stop()
            vpnInterface?.close()
        }

        val builder = Builder()
            .setSession("Wipenet")
            .addAddress("10.0.0.2", 24)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("8.8.8.8")
            .addDnsServer("1.1.1.1")
            .setMtu(1500)

        try {
            vpnInterface = builder.establish()
            vpnInterface?.let { pfd ->
                engine.start(configJson, pfd.fd)
                Log.d("Wipenet", "Tunnel established")
            }
        } catch (e: Exception) {
            Log.e("Wipenet", "Error establishing TUN: ${e.message}")
        }
    }

    private fun stopVpn() {
        engine.stop()
        try {
            vpnInterface?.close()
        } catch (e: Exception) {
            Log.e("Wipenet", "Error closing interface: ${e.message}")
        }
        vpnInterface = null
        stopSelf()
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }
}