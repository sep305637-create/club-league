package com.example.data.remote

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

data class ServerHealthResponse(
  val ok: Boolean = false,
  val service: String = "",
  val realFootballApiConfigured: Boolean = false,
  val newsFeedConfigured: Boolean = false,
)

data class BackendAuthRequest(
  val idToken: String,
  val deviceId: String,
  val deviceLabel: String,
  val forceTakeover: Boolean = false,
)

data class BackendAuthResponse(
  val token: String = "",
  val conflict: Boolean = false,
  val existingDeviceLabel: String? = null,
)

interface GameApiService {
  @GET("health")
  suspend fun getHealth(): Response<ServerHealthResponse>

  @POST("api/auth/google")
  suspend fun loginWithGoogle(
    @Body request: BackendAuthRequest,
  ): Response<BackendAuthResponse>

  @POST("api/leagues/check-activation")
  suspend fun triggerActivationCheck(
    @Header("Authorization") bearer: String,
    @Header("x-device-id") deviceId: String,
  ): Response<Map<String, Any>>

  @POST("api/news/sync-real")
  suspend fun syncRealNews(
    @Header("Authorization") bearer: String,
    @Header("x-device-id") deviceId: String,
  ): Response<Map<String, Any>>
}

object GameBackendClient {
  val baseUrl: String
    get() = BuildConfig.GAME_SERVER_BASE_URL.trim().trimEnd('/')

  val isConfigured: Boolean
    get() = baseUrl.startsWith("http://") || baseUrl.startsWith("https://")

  val apiService: GameApiService? by lazy {
    if (!isConfigured) return@lazy null
    val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    val okHttp =
      OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    Retrofit.Builder()
      .baseUrl("$baseUrl/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(GameApiService::class.java)
  }
}
