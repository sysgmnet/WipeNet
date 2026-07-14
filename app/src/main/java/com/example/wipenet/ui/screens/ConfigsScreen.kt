package com.example.wipenet.ui.screens

import com.example.wipenet.storage.ParsedConfig
import com.example.wipenet.storage.Transport
import com.example.wipenet.storage.TransportConfig
import com.example.wipenet.storage.TlsConfig
import com.example.wipenet.storage.RealityConfig

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalContext
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.wipenet.vpn.JsonBuilder
import com.example.wipenet.vpn.VPNEngine
import com.example.wipenet.vpn.VPNService
import android.content.Intent
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

@Composable
fun ConfigsScreen() {
    var lastActionTime by rememberSaveable { mutableStateOf(0L) }
    var isCooldown by rememberSaveable { mutableStateOf(false) }
    var connectingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var connectedIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    val context = LocalContext.current

    // Сохраняем интент для запуска, если нужно спросить разрешение у пользователя
    var pendingVpnIntent by remember { mutableStateOf<Intent?>(null) }

    // Лаунчер для системного окна "Разрешить VPN?"
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Пользователь разрешил! Запускаем сервис
            pendingVpnIntent?.let {
                context.startService(it)
                pendingVpnIntent = null
            }
        } else {
            // Пользователь отказал. Сбрасываем UI
            connectingIndex = null
            connectedIndex = null
        }
    }

    var configs by rememberSaveable {
        mutableStateOf(loadConfigs(context))
    }
    var pingStates by rememberSaveable {
        mutableStateOf(configs.map { "✖" })
    }

    LaunchedEffect(configs.size, connectedIndex) {
        val newPingStates = MutableList(configs.size) { "✖" }

        if (connectedIndex != null && connectedIndex!! < configs.size) {
            newPingStates[connectedIndex!!] = "..."
            pingStates = newPingStates.toList()

            try {
                val configLink = configs[connectedIndex!!]
                val parsed = parseConfigCached(configLink, "0")
                val pingResult = measureTcpPing(parsed.host, parsed.port.toIntOrNull() ?: 443)
                newPingStates[connectedIndex!!] = pingResult
            } catch (e: Exception) {
                newPingStates[connectedIndex!!] = "✖"
            }
        }

        // Финально обновляем состояния
        pingStates = newPingStates.toList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val greenActive = androidx.compose.ui.graphics.Color(0xFF4CAF50)
        val redActive = androidx.compose.ui.graphics.Color(0xD9E53935)
        val defaultDisabledColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        val waitDisabledColor = defaultDisabledColor.copy(alpha = 0.06f)

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                if (configs.size >= 3) return@Button

                val clipboard = context.getSystemService(
                    Context.CLIPBOARD_SERVICE
                ) as android.content.ClipboardManager

                if (!clipboard.hasPrimaryClip()) return@Button

                val text = clipboard.primaryClip
                    ?.getItemAt(0)
                    ?.text
                    ?.toString()
                    ?: return@Button

                val isValid = isValidVlessLink(text)
                val alreadyExists = configs.contains(text)

                if (isValid && !alreadyExists) {
                    configs = configs + text
                    saveConfigs(context, configs)
                    pingStates = (pingStates + "✖")
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+")
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(configs) { index, config ->
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(parseConfigName(config, configs))

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val now = System.currentTimeMillis()
                                            if (connectingIndex != null || isCooldown || now - lastActionTime < 1000) return@Button

                                            if (connectedIndex == index) {
                                                connectingIndex = index
                                                context.startService(getVpnStopIntent(context))

                                                connectingIndex = null
                                                connectedIndex = null
                                                lastActionTime = System.currentTimeMillis()
                                                isCooldown = true
                                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                                    isCooldown = false
                                                }, 1000)
                                            } else {
                                                connectingIndex = index
                                                val startIntent = getVpnStartIntent(config, context)

                                                val prepareIntent = VpnService.prepare(context)
                                                if (prepareIntent != null) {
                                                    pendingVpnIntent = startIntent
                                                    vpnPermissionLauncher.launch(prepareIntent)
                                                } else {
                                                    context.startService(startIntent)
                                                }

                                                connectingIndex = null
                                                connectedIndex = index
                                                lastActionTime = System.currentTimeMillis()
                                                isCooldown = true
                                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                                    isCooldown = false
                                                }, 1000)
                                            }
                                        },
                                        enabled = when {
                                            connectingIndex != null -> false
                                            isCooldown -> false
                                            connectedIndex == index -> true
                                            connectedIndex != null -> false
                                            else -> true
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (connectedIndex == index) {
                                                androidx.compose.ui.graphics.Color(0xFFD32F2F)
                                            } else {
                                                androidx.compose.ui.graphics.Color(0xFF4CAF50)
                                            },
                                            disabledContainerColor = if (connectingIndex == index) {
                                                androidx.compose.ui.graphics.Color(0xFF0A0A0A)
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                            }
                                        )
                                    ) {
                                        Text(
                                            when {
                                                connectingIndex == index -> "Wait..."
                                                connectedIndex == index -> "Disconnect"
                                                else -> "Connect"
                                            }
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            configCache.remove(config)
                                            val newConfigs = configs.toMutableList().also {
                                                it.removeAt(index)
                                            }
                                            val newPingStates = pingStates.toMutableList().also {
                                                it.removeAt(index)
                                            }
                                            configs = newConfigs
                                            pingStates = newPingStates
                                            saveConfigs(context, newConfigs)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = androidx.compose.ui.graphics.Color(0xFFB71C1C),
                                            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                        ),
                                        enabled = connectedIndex != index && connectingIndex != index
                                    ) {
                                        Text("Del")
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 60.dp)
                                    .fillMaxHeight(),
                                contentAlignment = androidx.compose.ui.Alignment.CenterEnd
                            ) {
                                Text(
                                    text = pingStates.getOrNull(index) ?: "✖",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val configCache = mutableMapOf<String, ParsedConfig>()

private fun parseConfigCached(link: String, configId: String): ParsedConfig {
    return configCache.getOrPut(link) { parseVlessConfig(link, configId) }
}

private fun parseConfigName(config: String, configs: List<String>): String {
    return try {
        val id = findLowestAvailableId(configs.mapNotNull {
            try { configCache[it]?.id ?: parseVlessConfig(it, "0").id } catch (e: Exception) { null }
        }.toSet())
        parseConfigCached(config, id).name
    } catch (e: Exception) {
        "Unknown"
    }
}

private var encryptedPrefs: SharedPreferences? = null
private val lock = Any()

private fun getEncryptedPrefs(context: Context): SharedPreferences {
    return encryptedPrefs ?: synchronized(lock) {
        encryptedPrefs ?: run {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context, "wipenet_secure_prefs", masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.also { encryptedPrefs = it }
    }
}

private fun saveConfigs(context: Context, configs: List<String>) {
    val json = org.json.JSONArray(configs).toString()
    getEncryptedPrefs(context).edit().putString("configs", json).apply()
}

private fun loadConfigs(context: Context): List<String> {
    return try {
        val json = getEncryptedPrefs(context).getString("configs", "[]") ?: "[]"
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }
}

suspend fun measureTcpPing(host: String, port: Int): String = withContext(Dispatchers.IO) {
    if (host.isEmpty() || port <= 0) return@withContext "✖"

    try {
        val start = System.currentTimeMillis()
        val socket = Socket()
        socket.connect(InetSocketAddress(host, port), 2000)
        val time = System.currentTimeMillis() - start
        socket.close()
        "${time}ms"
    } catch (e: Exception) {
        "✖"
    }
}

private fun parseVlessConfig(link: String, configId: String): ParsedConfig {
    val uri = android.net.Uri.parse(link)
    val uuid = uri.userInfo?.takeIf { it.contains("-") } ?: ""
    val host = uri.host ?: ""
    val port = if (uri.port == -1) "443" else uri.port.toString()
    val fragment = uri.fragment ?: ""
    val name = android.net.Uri.decode(fragment).ifEmpty { "Unknown" }

    val type = uri.getQueryParameter("type") ?: "tcp"
    val transport = when (type) {
        "grpc" -> Transport.GRPC
        "ws" -> Transport.WS
        "tcp" -> Transport.TCP
        else -> Transport.UNKNOWN
    }

    val transportConfig = TransportConfig(
        transport = transport,
        serviceName = uri.getQueryParameter("serviceName") ?: "",
        path = uri.getQueryParameter("path") ?: "",
        hostHeader = uri.getQueryParameter("host"),
        mode = uri.getQueryParameter("mode") ?: "",
        headerType = uri.getQueryParameter("headerType") ?: "none"
    )

    val security = uri.getQueryParameter("security") ?: ""
    val insecure = uri.getQueryParameter("allowInsecure")?.toBoolean()
        ?: uri.getQueryParameter("insecure")?.toBoolean()
        ?: false

    val tlsConfig = TlsConfig(
        security = security,
        sni = uri.getQueryParameter("sni") ?: host,
        alpn = uri.getQueryParameter("alpn") ?: "",
        insecure = insecure,
        fp = uri.getQueryParameter("fp") ?: "chrome",
        encryption = uri.getQueryParameter("encryption") ?: "none"
    )

    val pbk = uri.getQueryParameter("pbk") ?: ""
    val sid = uri.getQueryParameter("sid") ?: ""
    val flow = uri.getQueryParameter("flow") ?: ""

    val realityConfig = if (security == "reality" && pbk.isNotEmpty()) {
        RealityConfig(pbk, sid, flow)
    } else null

    return ParsedConfig(
        configId, name, link, uuid, host, port,
        transportConfig, tlsConfig, realityConfig
    )
}

private fun findLowestAvailableId(existingIds: Set<String>): String {
    val used = existingIds.mapNotNull { it.toIntOrNull() }.toSet()
    var lowest = 0
    while (lowest in used) lowest++
    return lowest.toString()
}

private fun isValidVlessLink(link: String): Boolean {
    return try {
        val uri = android.net.Uri.parse(link)
        link.startsWith("vless://") &&
                uri.userInfo?.contains("-") == true &&
                !uri.host.isNullOrEmpty()
    } catch (e: Exception) {
        false
    }
}

private fun getVpnStartIntent(config: String, context: Context): Intent {
    val parsed = parseConfigCached(
        config,
        findLowestAvailableId(
            loadConfigs(context).mapNotNull {
                try { configCache[it]?.id ?: parseVlessConfig(it, "0").id } catch (e: Exception) { null }
            }.toSet()
        )
    )
    val json = JsonBuilder().build(parsed)

    return Intent(context, VPNService::class.java).apply {
        action = "START_VPN"
        putExtra("CONFIG_JSON", json.toString())
    }
}

private fun getVpnStopIntent(context: Context): Intent {
    return Intent(context, VPNService::class.java).apply {
        action = "STOP_VPN"
    }
}