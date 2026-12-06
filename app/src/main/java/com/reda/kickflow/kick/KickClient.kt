package com.reda.kickflow.kick

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

val kickJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

fun createKickHttpClient(): HttpClient = HttpClient(OkHttp) {
    install(ContentNegotiation) {
        json(kickJson)
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 30_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 30_000
    }
}
