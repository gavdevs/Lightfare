package dev.loosewire.lightfare.data.remote

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

data class ReceivedRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: String,
)

/**
 * A one-connection-at-a-time HTTP/1.1 stub on loopback: enough to check the client's method,
 * path, headers and body and to hand back a canned tRPC envelope. No fixed port.
 */
class StubHttpServer(
    private val handler: (ReceivedRequest) -> Pair<Int, String>,
) : AutoCloseable {
    private val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    val received: MutableList<ReceivedRequest> = mutableListOf()
    private val thread = Thread {
        while (!socket.isClosed) {
            val connection = try {
                socket.accept()
            } catch (_: IOException) {
                return@Thread
            }
            connection.use {
                try {
                    serve(it)
                } catch (_: IOException) {
                    // A cancelled request can close its connection mid-response.
                }
            }
        }
    }.apply { isDaemon = true; start() }

    val baseUrl: String get() = "http://127.0.0.1:" + socket.localPort

    private fun serve(connection: Socket) {
        val input = connection.getInputStream()
        val head = readHead(input) ?: return
        val lines = head.split("\r\n")
        val requestLine = lines.first().split(" ")
        val method = requestLine[0]
        val path = requestLine[1]
        val headers = lines.drop(1).mapNotNull { line ->
            val split = line.indexOf(':')
            if (split <= 0) null else {
                line.substring(0, split).trim().lowercase() to line.substring(split + 1).trim()
            }
        }.toMap()
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        val body = if (contentLength > 0) readExactly(input, contentLength) else ""
        val request = ReceivedRequest(method, path, headers, body)
        synchronized(received) { received += request }
        val (status, payload) = handler(request)
        val bytes = payload.toByteArray()
        val response = "HTTP/1.1 $status OK\r\n" +
            "Content-Type: application/json\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        connection.getOutputStream().apply {
            write(response.toByteArray())
            write(bytes)
            flush()
        }
    }

    private fun readHead(input: InputStream): String? {
        val buffer = ByteArrayOutputStream()
        var matched = 0
        while (matched < 4) {
            val next = input.read()
            if (next == -1) return null
            buffer.write(next)
            matched = when {
                next == '\r'.code && (matched == 0 || matched == 2) -> matched + 1
                next == '\n'.code && (matched == 1 || matched == 3) -> matched + 1
                else -> 0
            }
        }
        return buffer.toString("UTF-8").trimEnd('\r', '\n')
    }

    private fun readExactly(input: InputStream, length: Int): String {
        val bytes = ByteArray(length)
        var read = 0
        while (read < length) {
            val chunk = input.read(bytes, read, length - read)
            if (chunk == -1) break
            read += chunk
        }
        return String(bytes, 0, read, Charsets.UTF_8)
    }

    override fun close() {
        runCatching { socket.close() }
    }
}
