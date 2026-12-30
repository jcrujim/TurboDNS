package com.turbodns.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

sealed class LatencyResult {
    data class Success(val latencyMs: Long) : LatencyResult()
    data class Failed(val reasonEs: String) : LatencyResult()
}

object DotWireCodec {

    fun buildTcpDnsQuery(
        domain: String = "example.com",
        transactionId: Int = 0x1A2B
    ): ByteArray {
        val body = ByteArrayOutputStream()
        val tx = transactionId and 0xFFFF
        // Header (12 bytes)
        body.write((tx ushr 8) and 0xFF)
        body.write(tx and 0xFF)
        body.write(0x01) // Flags: RD (Recursion Desired)
        body.write(0x00)
        body.write(0x00); body.write(0x01) // QDCOUNT = 1
        body.write(0x00); body.write(0x00) // ANCOUNT = 0
        body.write(0x00); body.write(0x00) // NSCOUNT = 0
        body.write(0x00); body.write(0x00) // ARCOUNT = 0

        // Question: QNAME
        val labels = domain.trim().trim('.').split('.').filter { it.isNotEmpty() }
        for (label in labels) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            body.write(bytes.size)
            body.write(bytes)
        }
        body.write(0x00) // Root terminator

        body.write(0x00); body.write(0x01) // QTYPE = A
        body.write(0x00); body.write(0x01) // QCLASS = IN

        val payload = body.toByteArray()
        val framed = ByteArray(payload.size + 2)
        framed[0] = ((payload.size ushr 8) and 0xFF).toByte()
        framed[1] = (payload.size and 0xFF).toByte()
        System.arraycopy(payload, 0, framed, 2, payload.size)
        return framed
    }

    fun isValidDnsResponse(responseBody: ByteArray, expectedTxId: Int): Boolean {
        if (responseBody.size < 12) return false
        val actualTxId = ((responseBody[0].toInt() and 0xFF) shl 8) or (responseBody[1].toInt() and 0xFF)
        val expected = expectedTxId and 0xFFFF
        val isResponseFlagSet = (responseBody[2].toInt() and 0x80) != 0
        return actualTxId == expected && isResponseFlagSet
    }
}

object DotLatencyTester {

    private const val DOT_PORT = 853
    private val txCounter = AtomicInteger(0x1000)

    suspend fun measure(
        hostname: String,
        timeoutMs: Int = 3000
    ): LatencyResult = withContext(Dispatchers.IO) {
        var socket: SSLSocket? = null
        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val sslSocket = factory.createSocket() as SSLSocket
            socket = sslSocket
            sslSocket.soTimeout = timeoutMs

            val params = sslSocket.sslParameters
            params.serverNames = listOf(SNIHostName(hostname))
            params.endpointIdentificationAlgorithm = "HTTPS"
            sslSocket.sslParameters = params

            sslSocket.connect(InetSocketAddress(hostname, DOT_PORT), timeoutMs)
            sslSocket.startHandshake()

            val txId = txCounter.incrementAndGet() and 0xFFFF
            val query = DotWireCodec.buildTcpDnsQuery("example.com", txId)

            val output = sslSocket.outputStream
            val input = DataInputStream(sslSocket.inputStream)

            val startNs = System.nanoTime()
            output.write(query)
            output.flush()

            val respLen = input.readUnsignedShort()
            if (respLen < 12 || respLen > 8192) {
                return@withContext LatencyResult.Failed("Respuesta DNS no válida")
            }
            val respBody = ByteArray(respLen)
            input.readFully(respBody)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

            if (!DotWireCodec.isValidDnsResponse(respBody, txId)) {
                LatencyResult.Failed("Respuesta DNS inesperada")
            } else {
                LatencyResult.Success(elapsedMs)
            }
        } catch (_: SocketTimeoutException) {
            LatencyResult.Failed("Tiempo agotado (puerto 853 bloqueado o lento)")
        } catch (_: SSLHandshakeException) {
            LatencyResult.Failed("Error TLS/certificado")
        } catch (_: UnknownHostException) {
            LatencyResult.Failed("No se pudo resolver el dominio")
        } catch (_: EOFException) {
            LatencyResult.Failed("Conexión cerrada por el servidor")
        } catch (_: Exception) {
            LatencyResult.Failed("Sin respuesta")
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun measureAll(
        hostnames: List<String>,
        concurrency: Int = 6,
        timeoutMs: Int = 3000,
        onSingleResult: (String, LatencyResult) -> Unit
    ) = coroutineScope {
        val semaphore = Semaphore(concurrency.coerceAtLeast(1))
        hostnames.distinct().map { host ->
            async(Dispatchers.IO) {
                val res = semaphore.withPermit {
                    measure(host, timeoutMs)
                }
                withContext(Dispatchers.Main) {
                    onSingleResult(host, res)
                }
            }
        }.awaitAll()
    }
}
