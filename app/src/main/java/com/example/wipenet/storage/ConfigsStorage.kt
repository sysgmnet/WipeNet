package com.example.wipenet.storage

enum class Transport { GRPC, WS, TCP, UNKNOWN }

data class TransportConfig(
    val transport: Transport,
    val serviceName: String,
    val path: String,
    val hostHeader: String?,
    val mode: String,
    val headerType: String
)

data class TlsConfig(
    val security: String,
    val sni: String,
    val alpn: String,
    val insecure: Boolean,
    val fp: String,
    val encryption: String
)

data class RealityConfig(
    val pbk: String,
    val sid: String,
    val flow: String
)

data class ParsedConfig(
    val id: String,
    val name: String,
    val fullLink: String,
    val uuid: String,
    val host: String,
    val port: String,
    val transport: TransportConfig,
    val tls: TlsConfig,
    val reality: RealityConfig?
)