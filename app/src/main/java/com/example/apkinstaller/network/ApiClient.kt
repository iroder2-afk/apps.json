package com.example.apkinstaller.network

import com.example.apkinstaller.model.AppItem
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import okhttp3.Request

class ApiClient(private val baseUrl: String) {
    private val httpClient = OkHttpClient()
    private val gson = Gson()

    fun fetchApps(): List<AppItem> {
        val request = Request.Builder()
            .url(baseUrl)
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Server error: ${response.code}")
            }
            val body = response.body?.string() ?: throw IllegalStateException("Empty response")
            val type = object : TypeToken<List<AppItem>>() {}.type
            return gson.fromJson(body, type)
        }
    }
}
