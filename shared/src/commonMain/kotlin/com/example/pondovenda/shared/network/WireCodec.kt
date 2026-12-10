package com.example.pondovenda.shared.network

import kotlin.reflect.KType
import kotlin.reflect.typeOf

@PublishedApi
internal expect fun decodeWireValue(json: String, type: KType): Any?

@PublishedApi
internal expect fun encodeWireValue(value: Any?, type: KType): String

inline fun <reified T> decodeWireJson(json: String): T? = decodeWireValue(json, typeOf<T>()) as T?

inline fun <reified T> encodeWireJson(value: T): String = encodeWireValue(value, typeOf<T>())
