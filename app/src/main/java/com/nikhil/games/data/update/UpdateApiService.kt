package com.nikhil.games.data.update

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Url

interface UpdateApiService {

    @GET
    suspend fun checkUpdate(@Url url: String): UpdateInfo

    companion object {
        private const val DEFAULT_BASE_URL = "https://raw.githubusercontent.com/"

        fun create(): UpdateApiService {
            val okHttpClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("Cache-Control", "no-cache, no-store")
                        .header("Pragma", "no-cache")
                        .build()
                    chain.proceed(request)
                }
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(DEFAULT_BASE_URL)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
            return retrofit.create(UpdateApiService::class.java)
        }
    }
}
