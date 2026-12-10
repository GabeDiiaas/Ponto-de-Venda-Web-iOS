@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName

@Serializable
data class UsuarioLogin(
    @WireName("US_CD") @SerialName("US_CD") val userUS: String,
    @WireName("US_EMAIL") @SerialName("US_EMAIL") val email: String,
    @WireName("US_ACESSO") @SerialName("US_ACESSO") val acesso: String,
    @WireName("US_NM") @SerialName("US_NM") val nome: String,
    @WireName("EMP_CODI") @SerialName("EMP_CODI") val empCodi: String,
    @WireName("LOC_CODI") @SerialName("LOC_CODI") val locCodi: String,
    @WireName("CXA_CODI") @SerialName("CXA_CODI") val cxaCodi: String,
    @WireName("VEN_CODI") @SerialName("VEN_CODI") val venCodi: String,
    @WireName("TIPO_VENDA") @SerialName("TIPO_VENDA") val tipoVenda: String,
    @WireName("validacaoParametr") @SerialName("validacaoParametr") val parametroValid: String,
    @WireName("isValidCredentials") @SerialName("isValidCredentials") val isValidCredentials: Boolean,
    @WireName("empChaveApp") @SerialName("empChaveApp") val empChaveApp: String?, // ✅ hash PBKDF2 para validação do campo Conta
    @WireName("instancia") @SerialName("instancia") val instancia: String? = null
)
