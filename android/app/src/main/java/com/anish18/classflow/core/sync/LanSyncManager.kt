package com.anish18.classflow.core.sync

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

data class LanSyncEnvelope(
    val senderDevice: String,
    val semestersCount: Int,
    val coursesCount: Int,
    val classesCount: Int,
    val tasksCount: Int,
    val examsCount: Int,
    val topicsCount: Int,
    val backupPayload: String
)

class LanSyncServerSession(
    val host: String,
    val port: Int,
    val syncCode: String,
    private val serverSocket: ServerSocket
) {
    fun pairingUri(): String = LanSyncCrypto.buildPairingUri(host, port, syncCode)

    suspend fun awaitSingleTransfer(envelope: LanSyncEnvelope): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject().apply {
                put("senderDevice", envelope.senderDevice)
                put("semestersCount", envelope.semestersCount)
                put("coursesCount", envelope.coursesCount)
                put("classesCount", envelope.classesCount)
                put("tasksCount", envelope.tasksCount)
                put("examsCount", envelope.examsCount)
                put("topicsCount", envelope.topicsCount)
                put("backupPayload", envelope.backupPayload)
            }.toString()
            val encrypted = LanSyncCrypto.encryptPacket(json.toByteArray(Charsets.UTF_8), syncCode)

            serverSocket.soTimeout = 180_000
            serverSocket.accept().use { client ->
                client.soTimeout = 15_000
                val out = DataOutputStream(client.getOutputStream())
                out.writeInt(encrypted.size)
                out.write(encrypted)
                out.flush()
                "Sent encrypted backup to ${client.inetAddress.hostAddress}"
            }
        }
    }

    fun close() {
        runCatching { serverSocket.close() }
    }
}

object LanSyncManager {

    fun startServer(): Result<LanSyncServerSession> = runCatching {
        val host = resolveLocalIpv4Address() ?: "127.0.0.1"
        val serverSocket = ServerSocket(0)
        val syncCode = LanSyncCrypto.generateSyncCode()
        LanSyncServerSession(
            host = host,
            port = serverSocket.localPort,
            syncCode = syncCode,
            serverSocket = serverSocket
        )
    }

    suspend fun receiveEncryptedBackup(
        host: String,
        port: Int,
        syncCode: String
    ): Result<LanSyncEnvelope> = withContext(Dispatchers.IO) {
        runCatching {
            val socket = Socket()
            socket.connect(InetSocketAddress(host.trim(), port), 10_000)
            socket.soTimeout = 15_000
            socket.use { s ->
                val input = DataInputStream(s.getInputStream())
                val frameLen = input.readInt()
                require(frameLen in 32..LanSyncCrypto.MAX_FRAME_BYTES) {
                    "Unexpected sync frame size: $frameLen"
                }
                val encrypted = ByteArray(frameLen)
                input.readFully(encrypted)
                val decrypted = LanSyncCrypto.decryptPacket(encrypted, syncCode)
                val obj = JSONObject(String(decrypted, Charsets.UTF_8))
                LanSyncEnvelope(
                    senderDevice = obj.optString("senderDevice", "ClassFlow Device"),
                    semestersCount = obj.optInt("semestersCount", 0),
                    coursesCount = obj.optInt("coursesCount", 0),
                    classesCount = obj.optInt("classesCount", 0),
                    tasksCount = obj.optInt("tasksCount", 0),
                    examsCount = obj.optInt("examsCount", 0),
                    topicsCount = obj.optInt("topicsCount", 0),
                    backupPayload = obj.getString("backupPayload")
                )
            }
        }
    }

    fun resolveLocalIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            interfaces
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
    }

    fun deviceDisplayName(): String {
        val model = Build.MODEL?.trim().orEmpty()
        return if (model.isNotEmpty()) model else "Android Device"
    }
}
