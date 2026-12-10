@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName

@Serializable
data class PedidoCodigoRequest(
    @WireName("emp_codi") @SerialName("emp_codi") val empCodi: String,
    @WireName("loc_codi") @SerialName("loc_codi") val locCodi: String,
    @WireName("cxa_codi") @SerialName("cxa_codi") val cxaCodi: String
)

@Serializable
data class PedidoCodigosResponse(
    @WireName("PAR_SEQU") @SerialName("PAR_SEQU") val parSequ: Long? = null,
    @WireName("data") @SerialName("data") val data: PedidoCodigoData? = null
)

@Serializable
data class PedidoCodigoData(
    @WireName("PAR_SEQU") @SerialName("PAR_SEQU") val parSequ: Long? = null
)
