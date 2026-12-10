@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames

@Serializable
data class PrecoTransferenciaResponse(
    @WireName(value = "preco_transferencia", alternate = ["precoTransferencia", "PRECO_TRANSFERENCIA"])
    @SerialName("preco_transferencia")
    @JsonNames("precoTransferencia", "PRECO_TRANSFERENCIA")
    val precoTransferencia: Double? = null
)
