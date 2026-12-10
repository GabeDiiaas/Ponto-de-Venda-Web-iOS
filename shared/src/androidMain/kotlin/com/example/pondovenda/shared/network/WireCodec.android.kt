@file:OptIn(ExperimentalStdlibApi::class)

package com.example.pondovenda.shared.network

import com.google.gson.Gson
import kotlin.reflect.KType
import kotlin.reflect.jvm.javaType

private val wireGson = Gson()

@PublishedApi
internal actual fun decodeWireValue(json: String, type: KType): Any? =
    wireGson.fromJson<Any?>(json, type.javaType)

@PublishedApi
internal actual fun encodeWireValue(value: Any?, type: KType): String =
    wireGson.toJson(value, type.javaType)
