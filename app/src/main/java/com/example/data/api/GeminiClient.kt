package com.example.data.api

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.concurrent.TimeUnit

// --- Gemini REST API Request & Response Data Models (Moshi format) ---

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null
)

@JsonClass(generateAdapter = true)
data class InlineData(
    val mimeType: String,
    val data: String
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content?
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiClient {
    private const val TAG = "GeminiClient"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val service: GeminiApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
        retrofit.create(GeminiApiService::class.java)
    }

    /**
     * Helper to encode standard Bitmap into Base64 for Gemini multimodal input.
     */
    private fun Bitmap.toBase64(): String {
        val outputStream = ByteArrayOutputStream()
        // Compress quality slightly so the request size remains small and ultra fast.
        compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Executes AI assistance over a specific image. If bitmap is provided, it performs 
     * true multi-modal analysis. Otherwise, it falls back to a smart description query.
     */
    suspend fun askAssistantAboutImage(
        prompt: String,
        imageUrl: String?,
        localBitmap: Bitmap?
    ): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "Please configure a valid GEMINI_API_KEY in the Secrets panel."
        }

        try {
            val parts = mutableListOf<Part>()
            parts.add(Part(text = prompt))

            // Use provided localBitmap or try downloading from imageUrl if it's a web url
            val bitmapToUse: Bitmap? = when {
                localBitmap != null -> localBitmap
                imageUrl != null && imageUrl.startsWith("http") -> {
                    try {
                        val connection = URL(imageUrl).openConnection()
                        connection.connectTimeout = 5000
                        connection.readTimeout = 5000
                        val inputStream = connection.getInputStream()
                        BitmapFactory.decodeStream(inputStream)
                    } catch (ex: Exception) {
                        Log.e(TAG, "Error downloading image for Gemini: ${ex.message}")
                        null
                    }
                }
                else -> null
            }

            if (bitmapToUse != null) {
                // Resize if too huge
                val maxDimension = 800
                val scaledBitmap = if (bitmapToUse.width > maxDimension || bitmapToUse.height > maxDimension) {
                    val ratio = bitmapToUse.width.toFloat() / bitmapToUse.height.toFloat()
                    val newWidth = if (ratio > 1) maxDimension else (maxDimension * ratio).toInt()
                    val newHeight = if (ratio > 1) (maxDimension / ratio).toInt() else maxDimension
                    Bitmap.createScaledBitmap(bitmapToUse, newWidth, newHeight, true)
                } else {
                    bitmapToUse
                }

                val base64 = scaledBitmap.toBase64()
                parts.add(Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64)))
            } else {
                // Informative fallback
                parts.add(Part(text = "[Image description / context: Path is $imageUrl]"))
            }

            val request = GeminiRequest(
                contents = listOf(Content(parts = parts)),
                systemInstruction = Content(
                    parts = listOf(
                        Part(
                            text = "You are OneGallery's smart AI assistant, integrated into a top-tier premium OnePlus-styled gallery app. " +
                                    "Provide beautiful, crisp, helpful, and concise analysis, tags, or answers in under 3 sentences. Be friendly and highly objective."
                        )
                    )
                )
            )

            val response = service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "No response content from Gemini API."

        } catch (e: Exception) {
            Log.e(TAG, "Gemini API failure: ${e.message}", e)
            "AI Service currently offline or API key is not valid: ${e.localizedMessage}"
        }
    }
}
