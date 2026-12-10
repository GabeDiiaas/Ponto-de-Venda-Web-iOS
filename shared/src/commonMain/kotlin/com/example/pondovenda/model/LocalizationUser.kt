@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class LocalizationUser(
    @WireName("LOC_CODI")
@SerialName("LOC_CODI")
    val codigo: String = "",
    @WireName("LOC_NOME")
@SerialName("LOC_NOME")
    val nome: String = "",
    @WireName("LOC_ENDE")
@SerialName("LOC_ENDE")
    val endereco: String = "",
    @WireName("LOC_FANT")
@SerialName("LOC_FANT")
    val nomeFantasia: String = "",
    @WireName("US_CD") @SerialName("US_CD") val localUS: String = "",
    @WireName(value = "EXIBE_NO_APP", alternate = ["exibeNoApp", "exibe_no_app", "LOC_EXIBE_APP", "LOC_USADO_APP", "LOC_USA_APP"])
    @SerialName("EXIBE_NO_APP")
    @JsonNames("exibeNoApp", "exibe_no_app", "LOC_EXIBE_APP", "LOC_USADO_APP", "LOC_USA_APP")
    val exibeNoApp: String? = null,
    @WireName(value = "CLI_CODI", alternate = ["cliCodi"])
    @SerialName("CLI_CODI")
    @JsonNames("cliCodi")
    val cliCodi: String? = null,
    @WireName(value = "LOC_TAB_PREC_TRANSF", alternate = ["LOC_TABPRECTRANSF", "locTabPrecTransf", "loc_tabprectransf"])
    @SerialName("LOC_TAB_PREC_TRANSF")
    @JsonNames("LOC_TABPRECTRANSF", "locTabPrecTransf", "loc_tabprectransf")
    val locTabPrecTransf: String? = null,
    @WireName(value = "UF", alternate = ["LOC_UF", "LOC_ESTADO", "LOC_CDNAC", "UND_CDNAC"])
    @SerialName("UF")
    @JsonNames("LOC_UF", "LOC_ESTADO", "LOC_CDNAC", "UND_CDNAC")
    val uf: String? = null,
    @WireName(value = "LOC_SITU", alternate = ["loc_situ"])
    @SerialName("LOC_SITU")
    @JsonNames("loc_situ")
    val situacao: String? = null
) {
    fun isAtiva(): Boolean = situacao.isNullOrBlank() || situacao.equals("A", ignoreCase = true)
    fun deveExibirNoApp(): Boolean {
        val valor = exibeNoApp?.trim()?.uppercase().orEmpty()
        return valor.isBlank() || valor == "S"
    }
}


@Serializable
data class LocalizationResponse(
    @WireName("instancia") @SerialName("instancia") val instancia: String? = null,
    @WireName("parametrosRecebidos") @SerialName("parametrosRecebidos") val parametrosRecebidos: ParametrosRecebidos? = null,
    @WireName(value = "localizacao", alternate = ["localizacoes", "data"])
    @SerialName("localizacao")
    @JsonNames("localizacoes", "data")
    val localizacao: List<LocalizationUser> = emptyList()
)

@Serializable
data class ParametrosRecebidos(
    @WireName("us_codi") @SerialName("us_codi")   val usCodi:   String? = null,
    @WireName("cxa_codi") @SerialName("cxa_codi")  val cxaCodi:  String? = null,
    @WireName("loc_codi") @SerialName("loc_codi")  val locCodi:  String? = null,
    @WireName("vend_codi") @SerialName("vend_codi") val vendCodi: String? = null,
    @WireName("emp_codi") @SerialName("emp_codi")  val empCodi:  String? = null
)
