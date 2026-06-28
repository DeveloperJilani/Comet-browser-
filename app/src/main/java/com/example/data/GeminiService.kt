package com.example.data

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null,
    val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val temperature: Float? = null,
    val topP: Float? = null,
    val topK: Int? = null,
    val responseMimeType: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent? = null
)

interface GeminiApi {
    @POST("v1beta/models/gemini-1.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val api: GeminiApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApi::class.java)
    }

    /**
     * Helper to call the Gemini API safely and return the text.
     */
    suspend fun fetchSummary(apiKey: String, webpageTitle: String, webpageContent: String): String {
        val actualKey = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        if (actualKey.isBlank() || actualKey == "MY_GEMINI_API_KEY") {
            throw Exception("API Key is missing. Please set your Gemini API Key in the AI Studio secrets panel or enter it in settings.")
        }

        val systemInstruction = "You are an intelligent browser companion called Orbit AI. " +
                "You help users summarize, digest, and understand webpage content. Provide structured, visually pleasing, and clean summaries."

        val prompt = "Please analyze and summarize the following webpage content.\n\n" +
                "Webpage Title: $webpageTitle\n\n" +
                "Content:\n$webpageContent\n\n" +
                "Please provide a structured response with:\n" +
                "1. A concise, professional 2-3 sentence overview of what the webpage is about.\n" +
                "2. 4-5 bullet points listing the most critical information or key takeaways.\n" +
                "3. If applicable, a very brief practical conclusion or next step.\n\n" +
                "Format the response beautifully with clean Markdown spacing."

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(text = prompt)))
            ),
            generationConfig = GeminiGenerationConfig(temperature = 0.4f),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemInstruction)))
        )

        return try {
            val response = api.generateContent(actualKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "Orbit AI could not analyze the page. The response was empty."
        } catch (e: Exception) {
            throw Exception("Gemini API Error: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    /**
     * Ask a custom question about the webpage content.
     */
    suspend fun askQuestion(apiKey: String, webpageTitle: String, webpageContent: String, question: String): String {
        val actualKey = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        if (actualKey.isBlank() || actualKey == "MY_GEMINI_API_KEY") {
            throw Exception("API Key is missing. Please set your Gemini API Key in the AI Studio secrets panel or enter it in settings.")
        }

        val systemInstruction = "You are Orbit AI, a helpful browser companion. Answer the user's question about the following webpage content with high precision, using facts from the page."

        val prompt = "Webpage Title: $webpageTitle\n" +
                "Webpage Content:\n$webpageContent\n\n" +
                "User's Question: $question\n\n" +
                "Answer the question concisely and clearly using Markdown formatting."

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(text = prompt)))
            ),
            generationConfig = GeminiGenerationConfig(temperature = 0.5f),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemInstruction)))
        )

        return try {
            val response = api.generateContent(actualKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "Orbit AI could not answer. The response was empty."
        } catch (e: Exception) {
            throw Exception("Gemini API Error: ${e.localizedMessage ?: "Unknown error"}")
        }
    }
}
