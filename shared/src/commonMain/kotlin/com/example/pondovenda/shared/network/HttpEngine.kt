package com.example.pondovenda.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

internal expect fun platformHttpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient
