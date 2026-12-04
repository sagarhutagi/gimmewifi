package com.campusconnect

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LocalMockPortalServer(
    private val validUser: String = "student1",
    private val validPass: String = "campuspass"
) : AutoCloseable {

    enum class Scenario {
        NORMAL,
        REDIRECT_TO_LOGIN,
        DELAYED,
        SERVER_ERROR,
        UNSUPPORTED_LAYOUT
    }

    @Volatile
    var isAuthenticated: Boolean = false

    @Volatile
    var scenario: Scenario = Scenario.NORMAL

    @Volatile
    var delayMs: Long = 0L

    private val running = AtomicBoolean(true)
    private val executor = Executors.newCachedThreadPool()
    private val serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))

    val port: Int get() = serverSocket.localPort
    val baseUrl: String get() = "http://127.0.0.1:$port"
    val loginUrl: String get() = "$baseUrl/login"
    val probeUrl: String get() = "$baseUrl/generate_204"

    init {
        executor.execute {
            while (running.get() && !serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                executor.execute { handleClient(client) }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val input = BufferedInputStream(s.getInputStream())
            val rawRequestLine = readLine(input) ?: return
            val parts = rawRequestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0]
            val path = parts[1].substringBefore("?")

            var contentLength = 0
            while (true) {
                val header = readLine(input) ?: break
                if (header.isEmpty()) break
                if (header.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = header.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            val body = if (contentLength > 0) {
                val buf = ByteArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = input.read(buf, read, contentLength - read)
                    if (n <= 0) break
                    read += n
                }
                String(buf, 0, read, Charsets.UTF_8)
            } else {
                ""
            }

            if (delayMs > 0) {
                Thread.sleep(delayMs)
            }

            val out = s.getOutputStream()
            when (path) {
                "/generate_204" -> {
                    when {
                        scenario == Scenario.SERVER_ERROR -> writeResponse(out, 500, "Internal Server Error", "Error")
                        isAuthenticated -> writeResponse(out, 204, "No Content", "")
                        else -> writeRedirect(out, loginUrl)
                    }
                }
                "/redirect-start" -> writeRedirect(out, loginUrl)
                "/login" -> handleLogin(out, method, body)
                else -> writeResponse(out, 404, "Not Found", "Not Found")
            }
        }
    }

    private fun handleLogin(out: java.io.OutputStream, method: String, body: String) {
        if (scenario == Scenario.SERVER_ERROR) {
            writeResponse(out, 500, "Internal Server Error", "Portal internal error")
            return
        }
        if (scenario == Scenario.UNSUPPORTED_LAYOUT) {
            writeResponse(out, 200, "OK", "<html><body><p>CAPTCHA required</p></body></html>")
            return
        }
        if (method.equals("GET", ignoreCase = true)) {
            if (isAuthenticated) {
                writeResponse(out, 200, "OK", "<html><body><p>You are signed in. Session already active.</p></body></html>")
            } else {
                writeResponse(
                    out,
                    200,
                    "OK",
                    "<form method='POST'><input name='username'/><input type='password' name='password'/></form>"
                )
            }
            return
        }

        val params = body.split("&").mapNotNull { pair ->
            val kv = pair.split("=", limit = 2)
            if (kv.size == 2) {
                URLDecoder.decode(kv[0], "UTF-8") to URLDecoder.decode(kv[1], "UTF-8")
            } else null
        }.toMap()

        if (params["username"] == validUser && params["password"] == validPass) {
            isAuthenticated = true
            writeResponse(out, 200, "OK", "<html><body><p>Login successful. You are signed in.</p></body></html>")
        } else {
            writeResponse(out, 401, "Unauthorized", "<html><body><p>Invalid username or password.</p></body></html>")
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (baos.size() == 0) null else baos.toString(Charsets.UTF_8.name())
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.UTF_8)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun writeRedirect(out: java.io.OutputStream, location: String) {
        val headers = "HTTP/1.1 302 Found\r\nLocation: $location\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.flush()
    }

    private fun writeResponse(out: java.io.OutputStream, code: Int, reason: String, body: String) {
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        if (bodyBytes.isNotEmpty()) {
            out.write(bodyBytes)
        }
        out.flush()
    }

    override fun close() {
        running.set(false)
        runCatching { serverSocket.close() }
        executor.shutdownNow()
    }
}
