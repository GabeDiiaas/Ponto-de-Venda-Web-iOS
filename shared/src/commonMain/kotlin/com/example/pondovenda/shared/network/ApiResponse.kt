package com.example.pondovenda.shared.network

data class ApiResponse(
    val status: Int,
    val description: String,
    val rawBody: String,
) {
    val isSuccess: Boolean get() = status in 200..299
}
