@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable
import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName

@Serializable
data class EstoqueApiResponse(
    val data: List<EstoqueResponse>,
    val meta: EstoqueMeta
)

@Serializable
data class EstoqueResponse(
    @WireName("PRO_CODI") @SerialName("PRO_CODI") val PRO_CODI: String,
    @WireName("EST_QUAN") @SerialName("EST_QUAN") val EST_QUAN: Double,
    @WireName("LOC_CODI") @SerialName("LOC_CODI") val LOC_CODI: String,
    @WireName("EMP_CODI") @SerialName("EMP_CODI") val EMP_CODI: String,
    @WireName("PRO_ESTNEG") @SerialName("PRO_ESTNEG") val PRO_ESTNEG: String,
    @WireName("PRO_CTREST") @SerialName("PRO_CTREST") val PRO_CTREST: String,
    @WireName("PAR_ESTLOJ") @SerialName("PAR_ESTLOJ") val PAR_ESTLOJ: String,
    @WireName("PAR_CHKEST") @SerialName("PAR_CHKEST") val PAR_CHKEST: String
)

@Serializable
data class EstoqueMeta(
    @WireName("total_items") @SerialName("total_items") val totalItems: Int
)
