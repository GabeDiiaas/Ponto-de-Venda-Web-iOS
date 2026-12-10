@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.example.pondovenda.model

import com.example.pondovenda.shared.platform.Parcelize
import com.example.pondovenda.shared.platform.Parcelable

import kotlinx.serialization.Serializable

import com.example.pondovenda.shared.network.WireName
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonNames


@Serializable
data class Cliente(
    @WireName("CLI_NOME") @SerialName("CLI_NOME") val nomeCliente: String?,
    @WireName("CLI_CPF_FORMATADO") @SerialName("CLI_CPF_FORMATADO") val cpf: String?,
    @WireName("CLI_ENDE") @SerialName("CLI_ENDE") val endereco: String?,
    @WireName("UND_CDNAC") @SerialName("UND_CDNAC") val unidadeCodNac: String?,
    @WireName("LOC_CODI") @SerialName("LOC_CODI") val loccalizacaoCliente: String?,
    @WireName("CLI_FANT") @SerialName("CLI_FANT") val nomeFantasia: String?,
    @WireName("CLI_EMAI") @SerialName("CLI_EMAI") val email: String?,
    @WireName("SIT_CODI") @SerialName("SIT_CODI") val Status: String?,
    @WireName("CLI_LCRE") @SerialName("CLI_LCRE") val valorLimite: Double?,
    @WireName("SALDO_LIMITE") @SerialName("SALDO_LIMITE") val saldoLimite: Double?,
    @WireName("SIT_DESC") @SerialName("SIT_DESC") val descCliente: String?,
    @WireName("TPA_NOME") @SerialName("TPA_NOME") val ramoCliente: String?,
    @WireName("CLI_CODI") @SerialName("CLI_CODI") val codCliente: String?,
    @WireName("CEP_CODI") @SerialName("CEP_CODI") val codCep: String?,
    @WireName("CLI_COMP") @SerialName("CLI_COMP") val codComp: String?,
    @WireName("CLI_BAIR") @SerialName("CLI_BAIR") val clienteBair: String?,
    @WireName("CLI_NUME") @SerialName("CLI_NUME") val clienteNume: String?,
    @WireName("CLI_CONT") @SerialName("CLI_CONT") val contato: String?,
    @WireName("CLI_FONC") @SerialName("CLI_FONC") val telefone1: String?,
    @WireName("CLI_FONT") @SerialName("CLI_FONT") val telefone2: String?,
    @WireName("CLI_SITC") @SerialName("CLI_SITC") val cliSitc: String?,
    @WireName("UF") @SerialName("UF") val uf: String? = null,
    @WireName(value = "MUN_NOME", alternate = ["municipio", "cidade"])
    @SerialName("MUN_NOME")
    @JsonNames("municipio", "cidade")
    val municipio: String? = null,
    @WireName(value = "CLI_IE", alternate = ["inscricaoEstadual", "ie"])
    @SerialName("CLI_IE")
    @JsonNames("inscricaoEstadual", "ie")
    val inscricaoEstadual: String? = null,
    @WireName(value = "TCB_CODI", alternate = ["tcbCodi"])
    @SerialName("TCB_CODI")
    @JsonNames("tcbCodi")
    val tcbCodi: String? = null,
    @WireName(value = "TCB_DESC", alternate = ["tcbDesc"])
    @SerialName("TCB_DESC")
    @JsonNames("tcbDesc")
    val tcbDesc: String? = null
) {
    // No cadastro Ultrasyst, CLI_FONT é o telefone principal e CLI_FONC é o telefone do contato.
    val telefonePrincipal: String?
        get() = telefone2

    val telefoneContato: String?
        get() = telefone1
}

@Serializable
@Parcelize
data class ClienteSelecionado(
    val nome: String,
    val cliNome: String,
    val codigo: String,
    val cpfOuCnpj: String,
    val dataHora: String,
    val tipoVenda: String,
    val observacao: String,
    val codigoCliente: String? = null,
    val cod: String? = null,
    val cpf: String? = null,
    val selectedProducts: List<ProdutoSelecionado> = emptyList(),
    val email: String? = null,
    val telefone: String? = null,
    val valorLimite: Double? = null,
    val saldoLimite: Double? = null,
    val nomeFantasia: String? = null,   // ← ADICIONAR
    val uf: String? = null,
    val endereco: String? = null,
    val numero: String? = null,
    val bairro: String? = null,
    val cep: String? = null,
    val municipio: String? = null,
    val contato: String? = null,
    val inscricaoEstadual: String? = null,
    val tcbCodi: String? = null,
    val tcbDesc: String? = null
) : Parcelable
