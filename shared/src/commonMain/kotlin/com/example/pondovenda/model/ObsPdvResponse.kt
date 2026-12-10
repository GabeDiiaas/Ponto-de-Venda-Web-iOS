@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName

@Serializable
data class ObsPdvResponse(
    @WireName("EMP_CODI") @SerialName("EMP_CODI")       val empCodi: String?,
    @WireName("LOC_CODI") @SerialName("LOC_CODI")       val locCodi: String?,
    @WireName("PAR_OBSFZDPDV") @SerialName("PAR_OBSFZDPDV")  val parObsFzdPdv: String?,
    @WireName("instancia") @SerialName("instancia")      val instancia: String?
)
