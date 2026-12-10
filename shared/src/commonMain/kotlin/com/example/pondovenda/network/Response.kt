package com.example.pondovenda.network

import com.example.pondovenda.shared.network.ApiResponse

class Response<T>(private val result: ApiResponse, private val value: T?) {
    val isSuccessful: Boolean get() = result.isSuccess
    fun body(): T? = value
    fun code(): Int = result.status
    fun message(): String = result.description
    fun errorBody(): ErrorBody? = if (isSuccessful) null else ErrorBody(result.rawBody)
}

class ErrorBody(private val content: String) {
    fun string(): String = content
}

class ApiHttpException(val status: Int, description: String) : Exception("HTTP $status $description")
