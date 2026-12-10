@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames

@Serializable
data class NaturezaOperacao(
    @WireName(value = "NOP_CODI", alternate = ["nopCodi", "codigo"])
    @SerialName("NOP_CODI")
    @JsonNames("nopCodi", "codigo")
    val codigo: String = "",
    @WireName(value = "NOP_DESC", alternate = ["nopDesc", "descricao"])
    @SerialName("NOP_DESC")
    @JsonNames("nopDesc", "descricao")
    val descricao: String = "",
    @WireName(value = "NOP_USADO_APP", alternate = ["nopUsadoApp"])
    @SerialName("NOP_USADO_APP")
    @JsonNames("nopUsadoApp")
    val nopUsadoApp: String? = null,
    @WireName(value = "NOP_ESTQ", alternate = ["nopEstq"])
    @SerialName("NOP_ESTQ")
    @JsonNames("nopEstq")
    val nopEstq: Int? = null,
    @WireName(value = "CFO_CODI", alternate = ["cfoCodi"])
    @SerialName("CFO_CODI")
    @JsonNames("cfoCodi")
    val cfoCodi: String? = null
)

@Serializable
data class NaturezaOperacaoResponse(
    @WireName(
        value = "naturezaOperacao",
        alternate = ["naturezasOperacao", "naturezas_operacao", "naturezas", "data"]
    )
    @SerialName("naturezaOperacao")
    @JsonNames("naturezasOperacao", "naturezas_operacao", "naturezas", "data")
    val naturezaOperacao: List<NaturezaOperacao> = emptyList()
)

@Serializable
data class NaturezaUsuario(
    @WireName(value = "NOP_CODI", alternate = ["nopCodi", "codigo"])
    @SerialName("NOP_CODI")
    @JsonNames("nopCodi", "codigo")
    val nopCodi: String = "",
    @WireName(value = "USU_CODI", alternate = ["usuCodi", "US_CD", "usCd"])
    @SerialName("USU_CODI")
    @JsonNames("usuCodi", "US_CD", "usCd")
    val usuCodi: String? = null,
    @WireName(value = "NOP_DESC", alternate = ["nopDesc", "descricao"])
    @SerialName("NOP_DESC")
    @JsonNames("nopDesc", "descricao")
    val nopDesc: String? = null,
    @WireName(value = "NOP_USADO_APP", alternate = ["nopUsadoApp"])
    @SerialName("NOP_USADO_APP")
    @JsonNames("nopUsadoApp")
    val nopUsadoApp: String? = null,
    @WireName(value = "NOP_ESTQ", alternate = ["nopEstq"])
    @SerialName("NOP_ESTQ")
    @JsonNames("nopEstq")
    val nopEstq: Int? = null,
    @WireName(value = "CFO_CODI", alternate = ["cfoCodi"])
    @SerialName("CFO_CODI")
    @JsonNames("cfoCodi")
    val cfoCodi: String? = null
) {
    fun toNaturezaOperacao(nopEstqPadrao: Int): NaturezaOperacao =
        NaturezaOperacao(
            codigo = nopCodi,
            descricao = nopDesc.orEmpty(),
            nopUsadoApp = nopUsadoApp,
            nopEstq = nopEstq ?: nopEstqPadrao,
            cfoCodi = cfoCodi
        )
}

@Serializable
data class NaturezaUsuarioResponse(
    @WireName(value = "data", alternate = ["naturezaUsuario", "naturezasUsuario", "naturezaOperacao"])
    @SerialName("data")
    @JsonNames("naturezaUsuario", "naturezasUsuario", "naturezaOperacao")
    val data: List<NaturezaUsuario> = emptyList()
)
