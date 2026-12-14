package com.tonybearden.bearmes

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI

data class HermesVerificationResult(
    val isHermes: Boolean,
    val detail: String,
    val version: String? = null
)

object HermesServerVerifier {
    private const val MAX_RESPONSE_BYTES = 64 * 1024

    fun verify(baseUrl: String): HermesVerificationResult {
        var connection: HttpURLConnection? = null
        return try {
            val base = URI(baseUrl)
            val healthPath = base.path.trimEnd('/') + "/api/health"
            val healthUrl = URI(base.scheme, base.authority, healthPath, null, null).toURL()
            connection = healthUrl.openConnection() as HttpURLConnection
            connection.connectTimeout = 6_000
            connection.readTimeout = 6_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "Bearmes/1.1 Hermes verifier")

            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                HermesVerificationResult(false, "/api/health returned HTTP $status")
            } else {
                val contentType = connection.contentType.orEmpty().lowercase()
                if (!contentType.contains("application/json")) {
                    HermesVerificationResult(false, "/api/health did not return JSON")
                } else {
                    val bytes = connection.inputStream.use(::readBounded)
                    if (bytes.size > MAX_RESPONSE_BYTES) {
                        HermesVerificationResult(false, "/api/health response was unexpectedly large")
                    } else {
                        parseHealthResponse(bytes.toString(Charsets.UTF_8))
                    }
                }
            }
        } catch (error: Exception) {
            HermesVerificationResult(false, error.message ?: error.javaClass.simpleName)
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBounded(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4 * 1024)
        while (output.size() <= MAX_RESPONSE_BYTES) {
            val count = input.read(buffer, 0, minOf(buffer.size, MAX_RESPONSE_BYTES + 1 - output.size()))
            if (count == -1) break
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    internal fun parseHealthResponse(body: String): HermesVerificationResult {
        val ok = Regex("\"ok\"\\s*:\\s*true").containsMatchIn(body)
        val version = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
        val authMode = Regex("\"auth_required\"\\s*:\\s*(true|false)").containsMatchIn(body)
        return if (ok && version != null && authMode) {
            HermesVerificationResult(true, "Hermes health contract matched", version)
        } else {
            HermesVerificationResult(false, "/api/health did not match the Hermes health contract")
        }
    }
}
