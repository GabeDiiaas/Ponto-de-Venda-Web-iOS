@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import com.example.pondovenda.shared.platform.Parcelize
import com.example.pondovenda.shared.platform.Parcelable

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames

@Serializable
@Parcelize
data class Produto(
    @WireName("PRO_CODI") @SerialName("PRO_CODI") val proCodi: String,
    @WireName("PRO_SITU") @SerialName("PRO_SITU") val proSitu: String,
    @WireName("PRO_DESC") @SerialName("PRO_DESC") val proDesc: String?,
    @WireName("VENDA_LOC_CODI") @SerialName("VENDA_LOC_CODI") val vendaLocCodi: String? = null,
    @WireName("PRECOS") @SerialName("PRECOS") val prodPreco: String?,
    @WireName("COD_TABELAS") @SerialName("COD_TABELAS") val prodTabelasPrco: String?,
    @WireName("TAM_CODI") @SerialName("TAM_CODI") val tamCodi: String?,
    @WireName("MFT_FOTO") @SerialName("MFT_FOTO") val mftFoto: ByteArray?,

    @WireName("COR_CODI") @SerialName("COR_CODI") val corCodi: String?,
    @WireName("FOR_CODI") @SerialName("FOR_CODI") val forCodi: String?,

    val locCodi: String?,

    @WireName("DPT_DESC") @SerialName("DPT_DESC") val dptDesc: String?,
    @WireName("SEC_NOME") @SerialName("SEC_NOME") val secNome: String?,
    @WireName("GRU_DESC") @SerialName("GRU_DESC") val gruDesc: String?,
    @WireName("SGR_DESC") @SerialName("SGR_DESC") val sgrDesc: String?,
    @WireName("FAM_DESC") @SerialName("FAM_DESC") val famDesc: String?,
    @WireName("FOR_NOME") @SerialName("FOR_NOME") val forNome: String?,
    @WireName("COR") @SerialName("COR") val corProduto: String?,
    @WireName("COR_DESC") @SerialName("COR_DESC") val coresProduto: String?,
    @WireName("TAMANHO") @SerialName("TAMANHO") val prodTamanho: String?,
    @WireName("PRO_REFE") @SerialName("PRO_REFE") val refeProduto: String?,
    @WireName("EAP_LIST") @SerialName("EAP_LIST") val eans: List<Ean>?,
    @WireName("VALOR_MINIMO") @SerialName("VALOR_MINIMO") val prodPrecoMinimo: String?,
    @WireName("ESTOQUES") @SerialName("ESTOQUES") val estoques: List<Estoque>?,
    @WireName("PRO_FRACAO") @SerialName("PRO_FRACAO") val proFracao: String? = null,
    @WireName("PRO_VDTP") @SerialName("PRO_VDTP") val proVdtp: String? = null,  // ✅ ADICIONADO
    @WireName("MAT_PESO") @SerialName("MAT_PESO") val matPeso: String? = null,
    @WireName("TAB_PRC1") @SerialName("TAB_PRC1") val tabPrc1: String? = null,
    @WireName("MAT_PRCR") @SerialName("MAT_PRCR") val matPrcr: String? = null,
    @WireName("MAT_PRAQ") @SerialName("MAT_PRAQ") val matPraq: String? = null,
    @WireName("MAT_PRCU") @SerialName("MAT_PRCU") val matPrcu: String? = null,
    @WireName("MAT_PRIC") @SerialName("MAT_PRIC") val matPric: String? = null,
    @WireName("MAT_PRAD") @SerialName("MAT_PRAD") val matPrad: String? = null,
    @WireName("MAT_PRMD") @SerialName("MAT_PRMD") val matPrmd: String? = null,
    @WireName("MAT_PRCN") @SerialName("MAT_PRCN") val matPrcn: String? = null,
    ) : Parcelable

@Serializable
data class ProdutoResumoResponse(
    @WireName("PRO_CODI") @SerialName("PRO_CODI") val proCodi: String,
    @WireName("PRO_SITU") @SerialName("PRO_SITU") val proSitu: String? = null,
    @WireName("PRO_DESC") @SerialName("PRO_DESC") val proDesc: String? = null,
    @WireName("PRO_FRACAO") @SerialName("PRO_FRACAO") val proFracao: String? = null,
    @WireName("TAM_CODI") @SerialName("TAM_CODI") val tamCodi: String? = null,
    @WireName("TAMANHO") @SerialName("TAMANHO") val tamanho: String? = null,
    @WireName("COR_CODI") @SerialName("COR_CODI") val corCodi: String? = null,
    @WireName("COR") @SerialName("COR") val cor: String? = null,
    @WireName("COR_DESC") @SerialName("COR_DESC") val corDesc: String? = null,
    @WireName("PRO_REFE") @SerialName("PRO_REFE") val proRefe: String? = null,
    @WireName("PRO_VDTP") @SerialName("PRO_VDTP") val proVdtp: String? = null,
    @WireName("MFT_FOTO") @SerialName("MFT_FOTO") val mftFoto: ByteArray? = null,
    @WireName("EAP_LIST") @SerialName("EAP_LIST") val eapList: List<Ean>? = null
)

@Serializable
@Parcelize
data class Estoque(
    @WireName("LOC_CODI") @SerialName("LOC_CODI") val locCodi: String?,
    @WireName("EMP_CODI") @SerialName("EMP_CODI") val empCodi: String?,
    @WireName("TAM_CODI_ESTOQUE") @SerialName("TAM_CODI_ESTOQUE") val tamCodiEstoque: String?,
    @WireName("EST_QUAN") @SerialName("EST_QUAN") val estQuan: Double?
) : Parcelable
@Serializable
@Parcelize
data class ProdutoSelecionado(
    val proCodi: String,
    val proDesc: String?,
    val prodPreco: String? = null,
    val quantidade: Double,
    val mftFoto: ByteArray? = null,
    val prodEAN: String? = null,
    val embalagem: String = "",
    val infoAdicional: String? = null,
    val descontoValor: Double? = null,
    val descontoTipo: String? = null,
    val acrescimoValor: Double? = null,
    val acrescimoTipo: String? = null,
    val precoBaseSelecionado: Double? = null,
    val quantidadeEmbalagem: Int? = null,
    val estoqueMaximo: Double? = null,
    val estoqueMinimo: Int? = null,
    val estoqueAtual: Int? = null,
    val valorFinal: Double = 0.0,
    val tamCodiEstoque: String? = null,
    val proFracao: String? = null,
    val proVdtp: String? = null,
    val matPeso: Double? = null,  // ✅ NOVO
    val refeProduto: String? = null,

    @WireName(value = "cor_codi", alternate = ["corCodi", "COR_CODI"])
    @SerialName("cor_codi")
    @JsonNames("corCodi", "COR_CODI")
    val corCodi: String? = null,
    @WireName(value = "cor_desr", alternate = ["corDesr", "COR_DESR"])
    @SerialName("cor_desr")
    @JsonNames("corDesr", "COR_DESR")
    val corDesr: String? = null,
    @WireName(value = "tam_codi", alternate = ["tamCodi", "TAM_CODI"])
    @SerialName("tam_codi")
    @JsonNames("tamCodi", "TAM_CODI")
    val tamCodi: String? = null,
    @WireName(value = "tam_desr", alternate = ["tamDesr", "TAM_DESR"])
    @SerialName("tam_desr")
    @JsonNames("tamDesr", "TAM_DESR")
    val tamDesr: String? = null


) : Parcelable
@Serializable
@Parcelize
data class Ean(
    @WireName("EAP_CODI") @SerialName("EAP_CODI") val codigo: String,
    @WireName("EAP_NOTA") @SerialName("EAP_NOTA") val nota: String? = null
) : Parcelable


@Serializable
data class EstoqueLocal(
    @WireName("LOC_CODI")
    @SerialName("LOC_CODI")
    val locCodi: String? = null,
    @WireName("EMP_CODI")
    @SerialName("EMP_CODI")
    val empCodi: String? = null,
    @WireName("EST_QUAN")
    @SerialName("EST_QUAN")
    val estQuan: Double? = null,
    @WireName("TAM_CODI_ESTOQUE")
    @SerialName("TAM_CODI_ESTOQUE")
    val tamCodiEstoque: String? = null
)

@Serializable
data class EstoqueAtualApiResponse(
    @WireName("data")
    @SerialName("data")
    private val wrappedData: EstoqueAtualResponse? = null,
    @WireName("PRO_CODI")
    @SerialName("PRO_CODI")
    val proCodi: String? = null,
    @WireName("LOC_PRIORITARIA")
    @SerialName("LOC_PRIORITARIA")
    val locPrioritaria: String? = null,
    @WireName("ESTOQUES")
    @SerialName("ESTOQUES")
    val estoques: List<EstoqueLocal>? = null
) {
    val data: EstoqueAtualResponse?
        get() = wrappedData ?: estoques?.let {
            EstoqueAtualResponse(
                proCodi = proCodi,
                locPrioritaria = locPrioritaria,
                estoques = it
            )
        }
}

@Serializable
data class EstoqueAtualResponse(
    @WireName("PRO_CODI")
    @SerialName("PRO_CODI")
    val proCodi: String? = null,
    @WireName("LOC_PRIORITARIA")
    @SerialName("LOC_PRIORITARIA")
    val locPrioritaria: String? = null,
    @WireName("ESTOQUES")
    @SerialName("ESTOQUES")
    val estoques: List<EstoqueLocal>? = null
)


@Serializable
data class EstoqueSeparadoResponse(
    val PRO_CODI: String,
    val ESTOQUES: List<EstoqueSeparadoItem>
)

@Serializable
data class EstoqueSeparadoItem(
    val LOC_CODI: String,
    val EMP_CODI: String,
    val EST_QUAN: Double
)
