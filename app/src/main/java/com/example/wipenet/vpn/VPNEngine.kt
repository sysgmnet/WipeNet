package com.example.wipenet.vpn

import android.content.Context
import android.util.Log
import java.io.File

class VPNEngine(private val context: Context) {

    private var process: Process? = null

    fun start(configJson: String, tunFd: Int) {
        Log.d("VPNEngine", "Initializing binary execution")

        val executable = File(context.applicationInfo.nativeLibraryDir, "sing-box")

        if (!executable.exists()) {
            Log.e("VPNEngine", "Executable file not found in nativeLibraryDir")
            return
        }

        try {
            executable.setExecutable(true)

            val configFile = File(context.cacheDir, "sing-box-config-${System.currentTimeMillis()}.json")
            configFile.writeText(configJson)
            configFile.deleteOnExit()

            val processBuilder = ProcessBuilder(
                executable.absolutePath,
                "run",
                "-c",
                configFile.absolutePath,
                "--tun-fd", tunFd.toString()
            )

            processBuilder.redirectErrorStream(true)
            process = processBuilder.start()

            Log.d("VPNEngine", "Binary process started successfully")
        } catch (e: Exception) {
            Log.e("VPNEngine", "Failed to start binary: ${e.message}")
        }
    }

    fun stop() {
        process?.destroy()
        process = null
        Log.d("VPNEngine", "Binary process destroyed")
    }
}