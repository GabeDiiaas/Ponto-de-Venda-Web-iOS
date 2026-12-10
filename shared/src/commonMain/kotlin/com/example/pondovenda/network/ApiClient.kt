package com.example.pondovenda.network

import com.example.pondovenda.network.catalog.CatalogApiClient

object ApiClient {
    val apiService by lazy { ApiService(CatalogApiClient.transport) }
}
