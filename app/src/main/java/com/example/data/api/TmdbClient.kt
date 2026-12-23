package com.example.data.api

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object TmdbClient {
    const val BASE_URL = "https://api.tmdb.org/3/"
    private const val FALLBACK_BASE_URL = "https://api.themoviedb.org/3/"
    private const val AUTH_TOKEN = "eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiIxMjZmMDhjOTFlYjk1YzM3YjUyNzMwYmZjZjUzOWYwMiIsIm5iZiI6MTYyNTQwODU1My43MjQsInN1YiI6IjYwZTFjNDI5MDcxNjUwMDA0NjE2ZDMwYyIsInNjb3BlcyI6WyJhcGlfcmVhZCJdLCJ2ZXJzaW9uIjoxfQ.I07e6fD7KZ8jDV2z_swrqnEfqZGYa5VW4k1Ctveo82M"
    const val API_KEY = "126f08c91eb95c37b52730bfcf539f02"

    private val primaryHost = BASE_URL.toHttpUrl().host
    private val fallbackHost = FALLBACK_BASE_URL.toHttpUrl().host

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    private val authInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url

        val urlBuilder = originalUrl.newBuilder()
        if (originalUrl.queryParameter("api_key").isNullOrBlank()) {
            urlBuilder.addQueryParameter("api_key", API_KEY)
        }

        val newRequest = originalRequest.newBuilder()
            .url(urlBuilder.build())
            .header("Authorization", "Bearer $AUTH_TOKEN")
            .header("accept", "application/json")
            .build()

        chain.proceed(newRequest)
    }

    private val hostFallbackInterceptor = Interceptor { chain ->
        val request = chain.request()
        try {
            val response = chain.proceed(request)
            val shouldFallback = request.url.host == primaryHost &&
                (response.code == 403 || response.code >= 500)
            if (shouldFallback) {
                response.close()
                val fallbackUrl = request.url.newBuilder()
                    .host(fallbackHost)
                    .build()
                chain.proceed(request.newBuilder().url(fallbackUrl).build())
            } else {
                response
            }
        } catch (e: IOException) {
            if (request.url.host == primaryHost) {
                val fallbackUrl = request.url.newBuilder()
                    .host(fallbackHost)
                    .build()
                chain.proceed(request.newBuilder().url(fallbackUrl).build())
            } else {
                throw e
            }
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(hostFallbackInterceptor)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            })
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val apiService: TmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TmdbApiService::class.java)
    }
}
