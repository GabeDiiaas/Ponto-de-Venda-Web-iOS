package com.example.pondovenda.model

enum class PedidoRelatorioLayout(val colunas: Int) {
    COLUNAS_42(42),
    COLUNAS_80(80);

    companion object {
        fun porColunas(colunas: Int): PedidoRelatorioLayout =
            entries.firstOrNull { it.colunas == colunas } ?: COLUNAS_42
    }
}

data class PedidoRelatorioItem(
    val codigo: String,
    val eanOuReferencia: String?,
    val descricao: String,
    val quantidade: Double,
    val unidade: String,
    val valorUnitario: Double,
    val descontoPercentual: Double,
    val descontoValor: Double,
    val valorTotal: Double,
    val tamanho: String = "",
    val cor: String = "",
    val codigoImpressao: String = "",
    val tipoCodigoImpressao: String = ""
)

fun formatarIdentificacaoItemRelatorio(item: PedidoRelatorioItem): String {
    val identificacao = listOf(item.codigo.trim(), item.descricao.trim())
        .filter(String::isNotBlank)
        .joinToString(" ")
    val variacao = listOf(item.tamanho.trim(), item.cor.trim())
        .filter(String::isNotBlank)
        .joinToString(" / ")

    return if (variacao.isBlank()) identificacao else "$identificacao - $variacao"
}

data class PedidoRelatorioPagamento(
    val codigo: String,
    val descricao: String,
    val vencimento: String,
    val valor: Double
)

data class PedidoRelatorioData(
    val codigoPedido: Int,
    val dataPedido: String,
    val clienteCodigo: String,
    val clienteNome: String,
    val clienteTelefone: String,
    val vendedorCodigo: String,
    val vendedorNome: String,
    val observacao: String,
    val itens: List<PedidoRelatorioItem>,
    val pagamentos: List<PedidoRelatorioPagamento>,
    val quantidadeTotal: Double,
    val pesoTotal: Double,
    val valorBruto: Double,
    val valorDesconto: Double,
    val valorTotal: Double,
    val tipoVendaDescricao: String = "PEDIDO",
    val empresaNome: String = "",
    val localizacaoCodigo: String = "",
    val operadorNome: String = "",
    val clienteEndereco: String = "",
    val clienteNumero: String = "",
    val clienteBairro: String = "",
    val clienteCep: String = "",
    val clienteMunicipio: String = "",
    val clienteUf: String = "",
    val clienteDocumento: String = "",
    val clienteContato: String = "",
    val clienteInscricaoEstadual: String = "",
    val cobrancaCodigo: String = "",
    val cobrancaDescricao: String = "",
    val horaPedido: String = "",
    val clienteNomeAlternativo: String = "",
    val clienteComplemento: String = "",
    val clienteTelefoneContato: String = ""
)
