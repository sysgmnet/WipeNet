package com.example.wipenet.vpn

import com.example.wipenet.storage.ParsedConfig
import org.json.JSONArray
import org.json.JSONObject

class JsonBuilder {
    fun build(config: ParsedConfig): JSONObject {
        val root = JSONObject()

        val inbounds = JSONArray()
        val tunInbound = JSONObject().apply {
            put("type", "tun")
            put("tag", "tun-in")
            put("interface_name", "tun0")
            put("inet4_address", "172.19.0.1/30")
            put("auto_route", true)
            put("strict_route", true)
            put("stack", "system")
        }
        inbounds.put(tunInbound)
        root.put("inbounds", inbounds)

        val outbounds = JSONArray()
        val outbound = JSONObject()

        outbound.put("type", "vless")
        outbound.put("tag", "proxy")
        outbound.put("server", config.host)
        outbound.put("server_port", config.port.toInt())
        outbound.put("uuid", config.uuid)

        val flow = config.reality?.flow ?: ""
        if (flow.isNotEmpty()) {
            outbound.put("flow", flow)
        }

        val transport = JSONObject()
        transport.put("type", config.transport.transport.name.lowercase())
        when (config.transport.transport) {
            com.example.wipenet.storage.Transport.GRPC -> {
                transport.put("service_name", config.transport.serviceName)
            }
            com.example.wipenet.storage.Transport.WS -> {
                transport.put("path", config.transport.path)
                val headers = JSONObject()
                config.transport.hostHeader?.let {
                    if (it.isNotEmpty()) headers.put("Host", it)
                }
                if (headers.length() > 0) {
                    transport.put("headers", headers)
                }
            }
            else -> {}
        }
        outbound.put("transport", transport)

        if (config.tls.security.isNotEmpty()) {
            val tls = JSONObject()
            tls.put("enabled", true)
            tls.put("server_name", config.tls.sni)
            tls.put("insecure", config.tls.insecure)

            if (config.tls.alpn.isNotEmpty()) {
                val alpn = JSONArray()
                config.tls.alpn.split(",").forEach { alpn.put(it.trim()) }
                tls.put("alpn", alpn)
            }

            config.reality?.let {
                val reality = JSONObject()
                reality.put("enabled", true)
                reality.put("public_key", it.pbk)
                reality.put("short_id", it.sid)
                tls.put("reality", reality)
            }

            if (config.tls.fp.isNotEmpty()) {
                val utls = JSONObject()
                utls.put("enabled", true)
                utls.put("fingerprint", config.tls.fp)
                tls.put("utls", utls)
            }

            outbound.put("tls", tls)
        }

        outbounds.put(outbound)
        root.put("outbounds", outbounds)

        val route = JSONObject()
        val rules = JSONArray()
        val defaultRule = JSONObject().apply {
            put("outbound", "proxy")
        }
        rules.put(defaultRule)
        route.put("rules", rules)
        route.put("auto_detect_interface", true)
        root.put("route", route)

        return root
    }
}