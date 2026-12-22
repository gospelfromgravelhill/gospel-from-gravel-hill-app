package ca.fromgravelhill.gospel.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.HttpHeaders

/**
 * One shared web client for the content list, PDFs, covers and recordings.
 * Android uses OkHttp underneath and iPhone uses Apple's own networking; the choice is made by
 * the engine each app includes (see shared/build.gradle.kts).
 */
class Http(val userAgent: String) {
    val client: HttpClient by lazy {
        HttpClient {
            followRedirects = true
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 20_000
                socketTimeoutMillis = 60_000
            }
            defaultRequest {
                headers.append(HttpHeaders.UserAgent, userAgent)
            }
        }
    }
}
