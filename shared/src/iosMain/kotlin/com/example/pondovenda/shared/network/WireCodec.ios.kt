package com.example.pondovenda.shared.network

import kotlin.reflect.KType
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

@OptIn(ExperimentalSerializationApi::class)
private val wireJson = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

@PublishedApi
internal actual fun decodeWireValue(json: String, type: KType): Any? =
    if (json.trim() == "null") null else wireJson.decodeFromString(wireJson.serializersModule.serializer(type), json)

@PublishedApi
internal actual fun encodeWireValue(value: Any?, type: KType): String =
    wireJson.encodeToString(wireJson.serializersModule.serializer(type), value)
