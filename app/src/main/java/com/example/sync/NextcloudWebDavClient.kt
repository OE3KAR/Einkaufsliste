package com.example.sync

import com.example.data.NextcloudConfig
import com.example.model.ShoppingListDocument
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface FetchResult {
    data class Success(val document: ShoppingListDocument, val etag: String?) : FetchResult
    data object NotModified : FetchResult
    data object NotFound : FetchResult
    data class Unauthorized(val message: String) : FetchResult
    data class Error(val message: String) : FetchResult
}

sealed interface UploadResult {
    data class Success(val etag: String?) : UploadResult
    data object Conflict : UploadResult
    data class Unauthorized(val message: String) : UploadResult
    data class Error(val message: String) : UploadResult
}

sealed interface ConnectionTestResult {
    data class Success(val serverVersion: String?) : ConnectionTestResult
    data class Failure(val message: String) : ConnectionTestResult
}

@JsonClass(generateAdapter = true)
data class LoginFlowV2InitResponse(
    val poll: LoginFlowV2Poll,
    val login: String,
)

@JsonClass(generateAdapter = true)
data class LoginFlowV2Poll(
    val token: String,
    val endpoint: String,
)

@JsonClass(generateAdapter = true)
data class LoginFlowV2Credentials(
    val server: String,
    val loginName: String,
    val appPassword: String,
)

class NextcloudWebDavClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val moshi: Moshi = defaultMoshi(),
) {
    private val documentAdapter = moshi.adapter(ShoppingListDocument::class.java)
    private val loginInitAdapter = moshi.adapter(LoginFlowV2InitResponse::class.java)
    private val loginCredsAdapter = moshi.adapter(LoginFlowV2Credentials::class.java)

    suspend fun testConnection(config: NextcloudConfig): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            val rootUrl = buildWebDavRootUrl(config)
                ?: return@withContext ConnectionTestResult.Failure("Invalid Nextcloud server URL or username.")

            val propfindBody = """
                <?xml version="1.0" encoding="UTF-8"?>
                <d:propfind xmlns:d="DAV:">
                  <d:prop>
                    <d:resourcetype/>
                  </d:prop>
                </d:propfind>
            """.trimIndent().toRequestBody(XML_MEDIA_TYPE)

            val request = Request.Builder()
                .url(rootUrl)
                .method("PROPFIND", propfindBody)
                .header("Authorization", Credentials.basic(config.username.trim(), config.appPassword))
                .header("Depth", "0")
                .header("OCS-APIRequest", "true")
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    when (response.code) {
                        in 200..299 -> ConnectionTestResult.Success(response.header("X-Nextcloud-Version"))
                        401, 403 -> ConnectionTestResult.Failure("Authentication failed (${response.code}). Check username and App Password.")
                        404 -> ConnectionTestResult.Failure("WebDAV endpoint not found (404). Verify this is a Nextcloud server URL.")
                        else -> ConnectionTestResult.Failure("Server returned HTTP ${response.code}.")
                    }
                }
            } catch (e: IOException) {
                ConnectionTestResult.Failure("Network error: ${e.localizedMessage ?: "Unable to reach server"}")
            }
        }

    suspend fun fetchDocument(
        config: NextcloudConfig,
        ifNoneMatchEtag: String?,
    ): FetchResult = withContext(Dispatchers.IO) {
        val fileUrl = buildWebDavFileUrl(config)
            ?: return@withContext FetchResult.Error("Invalid Nextcloud URL or path.")

        val requestBuilder = Request.Builder()
            .url(fileUrl)
            .get()
            .header("Authorization", Credentials.basic(config.username.trim(), config.appPassword))
            .header("Cache-Control", "no-cache")

        if (!ifNoneMatchEtag.isNullOrBlank()) {
            requestBuilder.header("If-None-Match", ifNoneMatchEtag)
        }

        try {
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                when (response.code) {
                    304 -> FetchResult.NotModified
                    404 -> FetchResult.NotFound
                    401, 403 -> FetchResult.Unauthorized("Nextcloud rejected credentials (${response.code}).")
                    in 200..299 -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) {
                            return@withContext FetchResult.NotFound
                        }
                        val doc = runCatching { documentAdapter.fromJson(body) }.getOrNull()
                            ?: return@withContext FetchResult.Error("Remote list file is not valid Einkaufskörbchen JSON.")
                        FetchResult.Success(
                            document = doc,
                            etag = response.header("ETag"),
                        )
                    }
                    else -> FetchResult.Error("Failed to fetch list: HTTP ${response.code}")
                }
            }
        } catch (e: IOException) {
            FetchResult.Error("Connection error: ${e.localizedMessage ?: "Offline"}")
        }
    }

    suspend fun uploadDocument(
        config: NextcloudConfig,
        document: ShoppingListDocument,
        expectedEtag: String?,
        creatingNew: Boolean,
    ): UploadResult = withContext(Dispatchers.IO) {
        val fileUrl = buildWebDavFileUrl(config)
            ?: return@withContext UploadResult.Error("Invalid Nextcloud URL or path.")

        if (creatingNew) {
            ensureParentDirectories(config)
        }

        val json = documentAdapter.toJson(document)
        val requestBuilder = Request.Builder()
            .url(fileUrl)
            .put(json.toRequestBody(JSON_MEDIA_TYPE))
            .header("Authorization", Credentials.basic(config.username.trim(), config.appPassword))

        if (!expectedEtag.isNullOrBlank()) {
            requestBuilder.header("If-Match", expectedEtag)
        } else if (creatingNew) {
            requestBuilder.header("If-None-Match", "*")
        }

        try {
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                when (response.code) {
                    in 200..299 -> UploadResult.Success(etag = response.header("ETag"))
                    412 -> UploadResult.Conflict
                    409 -> {
                        // Missing parent folder — create directories and retry once
                        ensureParentDirectories(config)
                        retryPutWithoutMkcol(requestBuilder.build())
                    }
                    401, 403 -> UploadResult.Unauthorized("Nextcloud rejected write access (${response.code}).")
                    else -> UploadResult.Error("Failed to save list: HTTP ${response.code}")
                }
            }
        } catch (e: IOException) {
            UploadResult.Error("Connection error: ${e.localizedMessage ?: "Offline"}")
        }
    }

    private fun retryPutWithoutMkcol(request: Request): UploadResult {
        return try {
            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    in 200..299 -> UploadResult.Success(etag = response.header("ETag"))
                    412 -> UploadResult.Conflict
                    401, 403 -> UploadResult.Unauthorized("Nextcloud rejected write access (${response.code}).")
                    else -> UploadResult.Error("Failed to save list: HTTP ${response.code}")
                }
            }
        } catch (e: IOException) {
            UploadResult.Error("Connection error: ${e.localizedMessage ?: "Offline"}")
        }
    }

    private fun ensureParentDirectories(config: NextcloudConfig) {
        val baseUrl = config.normalizedServerUrl.toHttpUrlOrNull() ?: return
        val segments = config.normalizedRemotePath
            .trim('/')
            .split('/')
            .dropLast(1)
            .filter { it.isNotBlank() }

        if (segments.isEmpty()) return

        var urlBuilder = baseUrl.newBuilder()
            .addPathSegment("remote.php")
            .addPathSegment("dav")
            .addPathSegment("files")
            .addPathSegment(config.username.trim())

        for (segment in segments) {
            urlBuilder = urlBuilder.addPathSegment(segment)
            val dirUrl = urlBuilder.build()
            val mkcolRequest = Request.Builder()
                .url(dirUrl)
                .method("MKCOL", ByteArray(0).toRequestBody(null))
                .header("Authorization", Credentials.basic(config.username.trim(), config.appPassword))
                .build()
            runCatching {
                httpClient.newCall(mkcolRequest).execute().close()
            }
        }
    }

    suspend fun startLoginFlowV2(serverUrl: String): Result<LoginFlowV2InitResponse> =
        withContext(Dispatchers.IO) {
            val normalized = NextcloudConfig(serverUrl = serverUrl).normalizedServerUrl
            val url = normalized.toHttpUrlOrNull()?.newBuilder()
                ?.addPathSegments("index.php/login/v2")
                ?.build()
                ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid Nextcloud URL first."))

            val request = Request.Builder()
                .url(url)
                .post(ByteArray(0).toRequestBody(null))
                .header("User-Agent", "Einkaufskoerbchen Android")
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IOException("Server returned HTTP ${response.code}"))
                    }
                    val body = response.body?.string().orEmpty()
                    val parsed = loginInitAdapter.fromJson(body)
                        ?: return@withContext Result.failure(IOException("Unexpected login response from server."))
                    Result.success(parsed)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun pollLoginFlowV2(pollEndpoint: String, token: String): LoginFlowV2Credentials? =
        withContext(Dispatchers.IO) {
            val formBody = "token=${java.net.URLEncoder.encode(token, "UTF-8")}"
                .toRequestBody("application/x-www-form-urlencoded".toMediaType())

            val request = Request.Builder()
                .url(pollEndpoint)
                .post(formBody)
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        loginCredsAdapter.fromJson(body)
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }

    internal fun buildWebDavRootUrl(config: NextcloudConfig): okhttp3.HttpUrl? {
        val base = config.normalizedServerUrl.toHttpUrlOrNull() ?: return null
        val user = config.username.trim()
        if (user.isBlank()) return null
        return base.newBuilder()
            .addPathSegment("remote.php")
            .addPathSegment("dav")
            .addPathSegment("files")
            .addPathSegment(user)
            .build()
    }

    internal fun buildWebDavFileUrl(config: NextcloudConfig): okhttp3.HttpUrl? {
        val root = buildWebDavRootUrl(config) ?: return null
        val segments = config.normalizedRemotePath
            .trim('/')
            .split('/')
            .filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        val builder = root.newBuilder()
        for (segment in segments) {
            builder.addPathSegment(segment)
        }
        return builder.build()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        fun defaultMoshi(): Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
}
