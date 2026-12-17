package gerard.meli.animetracker.backend.service

import gerard.meli.animetracker.backend.config.GatewayProperties
import gerard.meli.animetracker.backend.config.ProviderProperties
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.multipart.MultipartHttpServletRequest
import org.springframework.web.util.UriComponentsBuilder
import java.net.URI
import java.security.MessageDigest
import kotlin.math.min

/**
 * Forwards incoming gateway requests to the configured external API provider,
 * injecting server-side API keys, applying per-provider rate limits, retrying transient
 * upstream failures, and caching eligible responses.
 */
@Service
class ProxyService(
    private val properties: GatewayProperties,
    private val restClient: RestClient,
    private val cacheService: GatewayCacheService,
    private val rateLimiter: ProviderRateLimiter
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun forward(
        provider: String,
        subPath: String,
        request: HttpServletRequest,
        rawBody: ByteArray?
    ): ResponseEntity<ByteArray> {
        val config = properties.providers[provider]
            ?: return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body("""{"error":"Unknown provider","provider":"$provider"}""".toByteArray())

        val targetUri = buildTargetUri(config, subPath, request)
        val method = HttpMethod.valueOf(request.method)
        val isMultipart = request is MultipartHttpServletRequest
        val cacheKey = if (!isMultipart && isCacheable(provider, config, method)) {
            buildCacheKey(method, targetUri, rawBody)
        } else {
            null
        }

        if (cacheKey != null) {
            cacheService.get(provider, cacheKey)?.let { cached ->
                return toResponseEntity(cached.status.value(), cached.contentType, cached.body, cacheStatus = "HIT")
            }
        }

        val decision = rateLimiter.acquire(provider)
        if (!decision.allowed) {
            log.warn("Local rate limit exceeded for provider {}", provider)
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, decision.retryAfterSeconds.toString())
                .header("X-Gateway-Cache", "BYPASS")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""{"error":"Too Many Requests","provider":"$provider","retryAfterSeconds":${decision.retryAfterSeconds}}""".toByteArray())
        }

        val retryable = !isMultipart && isRetryable(provider, method)
        val maxAttempts = if (retryable) properties.retry.maxRetries.coerceAtLeast(0) + 1 else 1
        var attempt = 0

        while (true) {
            attempt++
            try {
                val response = executeUpstream(config, method, targetUri, request, rawBody, isMultipart)
                val statusCode = response.statusCode.value()
                val body = response.body ?: ByteArray(0)
                val contentType = response.headers.contentType?.toString()

                if (cacheKey != null && response.statusCode.is2xxSuccessful) {
                    cacheService.put(provider, cacheKey, CachedResponse(response.statusCode, contentType, body))
                }

                return toResponseEntity(statusCode, contentType, body, cacheStatus = if (cacheKey != null) "MISS" else "BYPASS")
            } catch (ex: RestClientResponseException) {
                val status = ex.statusCode.value()
                if (attempt < maxAttempts && isRetryableStatus(status)) {
                    val backoffMs = computeBackoffMs(attempt, ex.responseHeaders?.getFirst(HttpHeaders.RETRY_AFTER))
                    log.warn(
                        "Upstream {} returned {} (attempt {}/{}), retrying in {}ms",
                        redactUri(targetUri, config),
                        status,
                        attempt,
                        maxAttempts,
                        backoffMs
                    )
                    sleepQuietly(backoffMs)
                    continue
                }

                log.warn("Upstream {} returned {}: {}", redactUri(targetUri, config), status, ex.statusText)
                return toResponseEntity(
                    statusCode = status,
                    contentType = ex.responseHeaders?.contentType?.toString(),
                    body = ex.responseBodyAsByteArray,
                    cacheStatus = "ERROR"
                )
            } catch (ex: ResourceAccessException) {
                if (attempt < maxAttempts) {
                    val backoffMs = computeBackoffMs(attempt, null)
                    log.warn(
                        "Upstream {} unreachable (attempt {}/{}), retrying in {}ms: {}",
                        redactUri(targetUri, config),
                        attempt,
                        maxAttempts,
                        backoffMs,
                        ex.message
                    )
                    sleepQuietly(backoffMs)
                    continue
                }
                log.error("Failed calling upstream {}: {}", redactUri(targetUri, config), ex.message, ex)
                return badGatewayResponse(ex.message)
            } catch (ex: Exception) {
                log.error("Failed calling upstream {}: {}", redactUri(targetUri, config), ex.message, ex)
                return badGatewayResponse(ex.message)
            }
        }
    }

    private fun executeUpstream(
        config: ProviderProperties,
        method: HttpMethod,
        targetUri: URI,
        request: HttpServletRequest,
        rawBody: ByteArray?,
        isMultipart: Boolean
    ): ResponseEntity<ByteArray> {
        val spec = restClient.method(method)
            .uri(targetUri)
            .header(HttpHeaders.USER_AGENT, "AnimeTracker-Backend/1.0")

        request.getHeader(HttpHeaders.ACCEPT)?.let { spec.header(HttpHeaders.ACCEPT, it) }
        request.getHeader(HttpHeaders.ACCEPT_LANGUAGE)?.let { spec.header(HttpHeaders.ACCEPT_LANGUAGE, it) }

        val apiKeyHeader = config.apiKeyHeader
        val apiKey = config.apiKey
        if (!apiKeyHeader.isNullOrBlank() && !apiKey.isNullOrBlank()) {
            spec.header(apiKeyHeader, apiKey)
        }

        if (isMultipart) {
            val multipartRequest = request as MultipartHttpServletRequest
            val form = LinkedMultiValueMap<String, Any>()
            multipartRequest.parameterMap.forEach { (key, values) ->
                if (key != config.apiKeyParam) {
                    values.forEach { form.add(key, it) }
                }
            }
            multipartRequest.multiFileMap.forEach { (key, files) ->
                files.forEach { file ->
                    val resource = object : ByteArrayResource(file.bytes) {
                        override fun getFilename(): String = file.originalFilename ?: "upload.bin"
                    }
                    form.add(key, resource)
                }
            }
            spec.contentType(MediaType.MULTIPART_FORM_DATA).body(form)
        } else if (rawBody != null && rawBody.isNotEmpty() && method != HttpMethod.GET && method != HttpMethod.HEAD) {
            request.contentType?.let { spec.header(HttpHeaders.CONTENT_TYPE, it) }
            spec.body(rawBody)
        }

        return spec.retrieve().toEntity(ByteArray::class.java)
    }

    internal fun buildTargetUri(
        config: ProviderProperties,
        subPath: String,
        request: HttpServletRequest
    ): URI {
        val cleanBase = config.baseUrl.trimEnd('/')
        val cleanPath = subPath.trimStart('/')
        val fullBase = if (cleanPath.isEmpty()) cleanBase else "$cleanBase/$cleanPath"

        val builder = UriComponentsBuilder.fromUriString(fullBase)
        request.parameterMap.forEach { (key, values) ->
            if (key != config.apiKeyParam) {
                values.forEach { value -> builder.queryParam(key, value) }
            }
        }

        val apiKeyParam = config.apiKeyParam
        val apiKey = config.apiKey
        if (!apiKeyParam.isNullOrBlank() && !apiKey.isNullOrBlank()) {
            builder.queryParam(apiKeyParam, apiKey)
        }

        return builder.encode().build().toUri()
    }

    internal fun redactUri(uri: URI, config: ProviderProperties): String {
        val raw = uri.toString()
        val secret = config.apiKey
        return if (!secret.isNullOrBlank()) raw.replace(secret, "***") else raw
    }

    private fun isCacheable(provider: String, config: ProviderProperties, method: HttpMethod): Boolean {
        if (config.cacheTtlSeconds <= 0) return false
        return method == HttpMethod.GET || (provider == "anilist" && method == HttpMethod.POST)
    }

    private fun isRetryable(provider: String, method: HttpMethod): Boolean {
        return method == HttpMethod.GET || method == HttpMethod.HEAD || (provider == "anilist" && method == HttpMethod.POST)
    }

    private fun isRetryableStatus(status: Int): Boolean {
        return status == 429 || status == 502 || status == 503 || status == 504
    }

    private fun computeBackoffMs(attempt: Int, retryAfterHeader: String?): Long {
        val maxBackoff = properties.retry.maxBackoffMs.coerceAtLeast(100)
        val headerSeconds = retryAfterHeader?.trim()?.toLongOrNull()
        if (headerSeconds != null && headerSeconds > 0) {
            return min(headerSeconds * 1000L, maxBackoff)
        }
        val base = properties.retry.initialBackoffMs.coerceAtLeast(50)
        val exponential = base * (1L shl (attempt - 1).coerceAtMost(6))
        return min(exponential, maxBackoff)
    }

    private fun sleepQuietly(ms: Long) {
        try {
            Thread.sleep(ms)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun badGatewayResponse(message: String?): ResponseEntity<ByteArray> {
        val safeMessage = (message ?: "Upstream error").replace("\"", "'")
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
            .contentType(MediaType.APPLICATION_JSON)
            .body("""{"error":"Bad Gateway","message":"$safeMessage"}""".toByteArray())
    }

    private fun buildCacheKey(method: HttpMethod, uri: URI, body: ByteArray?): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(method.name().toByteArray())
        digest.update(uri.toString().toByteArray())
        if (body != null && body.isNotEmpty()) {
            digest.update(body)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun toResponseEntity(
        statusCode: Int,
        contentType: String?,
        body: ByteArray,
        cacheStatus: String
    ): ResponseEntity<ByteArray> {
        val headers = HttpHeaders()
        if (!contentType.isNullOrBlank()) {
            headers.set(HttpHeaders.CONTENT_TYPE, contentType)
        } else {
            headers.contentType = MediaType.APPLICATION_JSON
        }
        headers.set("X-Gateway-Cache", cacheStatus)
        return ResponseEntity.status(statusCode).headers(headers).body(body)
    }
}
