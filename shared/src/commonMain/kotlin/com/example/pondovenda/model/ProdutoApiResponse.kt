@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

@Serializable
data class ProdutoApiResponse(
    val page: Int,
    val limit: Int,
    val data: List<Produto>
)
