@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames

@Serializable
data class ParametrLocalizacaoCaixaResponse(
    // Rota localizacao/validar_caixa_localizacao -> {"encontrado": true, "dados": [...]}
    @WireName(value = "encontrado", alternate = ["existe", "sucesso", "valid"])
    @SerialName("encontrado")
    @JsonNames("existe", "sucesso", "valid")
    val encontrado: Boolean? = null,
    @WireName(value = "dados", alternate = ["data"])
    @SerialName("dados")
    @JsonNames("data")
    val dados: List<ParametrLocalizacaoCaixaItem>? = null,
    @WireName(value = "mensagem", alternate = ["message"])
    @SerialName("mensagem")
    @JsonNames("message")
    val mensagem: String? = null
)

@Serializable
data class ParametrLocalizacaoCaixaItem(
    @WireName(value = "LOC_CODI", alternate = ["loc_codi", "locCodi"])
    @SerialName("LOC_CODI")
    @JsonNames("loc_codi", "locCodi")
    val locCodi: String? = null,
    @WireName(value = "CXA_CODI", alternate = ["cxa_codi", "cxaCodi"])
    @SerialName("CXA_CODI")
    @JsonNames("cxa_codi", "cxaCodi")
    val cxaCodi: String? = null
)
