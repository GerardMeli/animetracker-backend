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
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.multipart.MultipartHttpServletRequest
import org.springframework.web.util.UriComponentsBuilder
import java.net.URI
import java.security.MessageDigest

/**
 * Forwards incoming gateway requests to the configured external API provider,
 * injecting server-side API keys and caching eligible responses.
 */
@Service
class ProxyService(
    private val properties: GatewayProperties,
    private val restClient: RestClient,
    private val cacheService: GatewayCacheService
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
        val cacheKey = if (!isMultipart && isCacheable(provider, method)) {
            buildCacheKey(method, targetUri, rawBody)
        } else {
            null
        }

        if (cacheKey != null) {
            cacheService.get(provider, cacheKey)?.let { cached ->
                return toResponseEntity(cached.status.value(), cached.contentType, cached.body, cacheStatus = "HIT")
            }
        }

        return try {
            val response = executeUpstream(method, targetUri, request, rawBody, isMultipart)
            val statusCode = response.statusCode.value()
            val body = response.body ?: ByteArray(0)
            val contentType = response.headers.contentType?.toString()

            if (cacheKey != null && response.statusCode.is2xxSuccessful) {
                cacheService.put(provider, cacheKey, CachedResponse(response.statusCode, contentType, body))
            }

            toResponseEntity(statusCode, contentType, body, cacheStatus = if (cacheKey != null) "MISS" else "BYPASS")
        } catch (ex: RestClientResponseException) {
            log.warn("Upstream {} returned {}: {}", targetUri, ex.statusCode.value(), ex.statusText)
            toResponseEntity(
                statusCode = ex.statusCode.value(),
                contentType = ex.responseHeaders?.contentType?.toString(),
                body = ex.responseBodyAsByteArray,
                cacheStatus = "ERROR"
            )
        } catch (ex: Exception) {
            log.error("Failed calling upstream {}: {}", targetUri, ex.message, ex)
            ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .contentType(MediaType.APPLICATION_JSON)
                .body("""{"error":"Bad Gateway","message":"${ex.message?.replace("\"", "'") ?: "Upstream error"}"}""".toByteArray())
        }
    }

    private fun executeUpstream(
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

        if (isMultipart) {
            val multipartRequest = request as MultipartHttpServletRequest
            val form = LinkedMultiValueMap<String, Any>()
            multipartRequest.parameterMap.forEach { (key, values) ->
                values.forEach { form.add(key, it) }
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

        return builder.build(true).toUri()
    }

    private fun isCacheable(provider: String, method: HttpMethod): Boolean {
        return method == HttpMethod.GET || (provider == "anilist" && method == HttpMethod.POST)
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
