package com.example.pondovenda.shared.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.encodedPath
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PontoVendaApiTest {
    @Test
    fun loginPreservesHeadersAndUsesNoSession() = runTest {
        val client = HttpClient(MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/auth/login", request.url.encodedPath)
            assertEquals("no-store", request.headers[HttpHeaders.CacheControl])
            assertEquals("ultrasyst", request.headers["ultrasyst"])
            assertNull(request.headers[HttpHeaders.Authorization])
            assertNull(request.url.parameters["instancia"])
            respond("{}")
        })
        val api = PontoVendaApi({ "token" }, { "base" }, client, "https://pdv.invalid/api/")
        try {
            assertEquals("{}", api.login("""{"conta":"base","email":"pessoa@example.com","senha":"exemplo"}""").rawBody)
        } finally {
            api.close()
        }
    }

    @Test
    fun skipsNullParametersAndDoesNotDuplicateInstance() = runTest {
        val client = HttpClient(MockEngine { request ->
            assertEquals("/api/precos/preco_transferencia", request.url.encodedPath)
            assertEquals(listOf("override"), request.url.parameters.getAll("instancia"))
            assertEquals("Bearer token", request.headers[HttpHeaders.Authorization])
            assertEquals("base", request.headers["x-instancia"])
            assertNull(request.url.parameters["emp_codi"])
            respond("{}")
        })
        val api = PontoVendaApi({ "token" }, { "base" }, client, "https://pdv.invalid/api/")
        try {
            api.getPrecoTransferencia(locCodi = "001", instancia = "override")
        } finally {
            api.close()
        }
    }
}
