package com.example.pondovenda.AppDatabase

import androidx.room.ColumnInfo
import kotlinx.datetime.Clock
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// ═══════════════════════════════════════════════════════════════════════
// ENTIDADE: Cabeçalho do pedido finalizado
// Tabela: pedido_historico
// Salva quando: enviarPedidoComDetalhes() finaliza com sucesso
// ═══════════════════════════════════════════════════════════════════════

@Entity(tableName = "pedido_historico")
data class PedidoHistoricoEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // ── Identificação do pedido no servidor ──────────────────────────────
    @ColumnInfo(name = "codigo_pedido")
    val codigoPedido: Long,                     // codigoPedidoAtual do ViewModel

    @ColumnInfo(name = "codigo_pedido_formatado")
    val codigoPedidoFormatado: String,           // ex: "000000042"

    // ── Cliente ──────────────────────────────────────────────────────────
    @ColumnInfo(name = "cliente_codigo")
    val clienteCodigo: String,

    @ColumnInfo(name = "cliente_nome")
    val clienteNome: String,

    @ColumnInfo(name = "cliente_cpf_cnpj")
    val clienteCpfCnpj: String?,

    // ── Tipo e configuração da venda ─────────────────────────────────────
    @ColumnInfo(name = "tipo_venda")
    val tipoVenda: String,                       // "0"=Orçamento, "1"=Fat, "2"=PDV

    @ColumnInfo(name = "tipo_venda_descricao")
    val tipoVendaDescricao: String,              // "Orçamento" / "Faturamento" / "Venda PDV"

    @ColumnInfo(name = "tabela_preco")
    val tabelaPreco: Int?,                       // índice da tabela de preço

    // ── Localização / Empresa ────────────────────────────────────────────
    @ColumnInfo(name = "loc_codi")
    val locCodi: String,

    @ColumnInfo(name = "emp_codi")
    val empCodi: String,

    @ColumnInfo(name = "cxa_codi")
    val cxaCodi: String,

    @ColumnInfo(name = "ven_codi")
    val venCodi: String,

    @ColumnInfo(name = "us_cd")
    val usCD: String,

    // ── Totais financeiros ───────────────────────────────────────────────
    @ColumnInfo(name = "total_itens")
    val totalItens: Int,                         // quantidade de itens distintos

    @ColumnInfo(name = "total_quantidade")
    val totalQuantidade: Double,                 // soma de todas as quantidades

    @ColumnInfo(name = "valor_bruto")
    val valorBruto: Double,                      // soma sem descontos

    @ColumnInfo(name = "valor_desconto_total")
    val valorDescontoTotal: Double,              // soma de todos os descontos

    @ColumnInfo(name = "valor_liquido")
    val valorLiquido: Double,                    // valor final (bruto - descontos)

    // ── Situação do pedido ───────────────────────────────────────────────
    // 1=Finalizado, 2=Pendente, 3=Cancelado
    @ColumnInfo(name = "situacao")
    val situacao: Int = 1,

    // ── Datas ────────────────────────────────────────────────────────────
    @ColumnInfo(name = "data_finalizacao")
    val dataFinalizacao: Long = Clock.System.now().toEpochMilliseconds(),   // timestamp millis

    @ColumnInfo(name = "data_finalizacao_formatada")
    val dataFinalizacaoFormatada: String,        // "dd/MM/yyyy HH:mm"

    // ── Observação do pedido ─────────────────────────────────────────────
    @ColumnInfo(name = "observacao")
    val observacao: String? = null,

    @ColumnInfo(name = "codigo_natureza_operacao")
    val codigoNaturezaOperacao: String? = null,

    @ColumnInfo(name = "nop_desc")
    val nopDesc: String? = null,

    @ColumnInfo(name = "nop_estq")
    val nopEstq: Int? = null,

    @ColumnInfo(name = "cfo_codi")
    val cfoCodi: String? = null,

    @ColumnInfo(name = "codigo_localizacao_destino")
    val codigoLocalizacaoDestino: String? = null
)

// ═══════════════════════════════════════════════════════════════════════
// ENTIDADE: Itens do pedido finalizado
// Tabela: pedido_historico_item
// FK → pedido_historico.id
// ═══════════════════════════════════════════════════════════════════════

@Entity(
    tableName = "pedido_historico_item",
    foreignKeys = [
        ForeignKey(
            entity = PedidoHistoricoEntity::class,
            parentColumns = ["id"],
            childColumns = ["pedido_historico_id"],
            onDelete = ForeignKey.CASCADE          // deleta itens se o pedido for removido
        )
    ],
    indices = [
        Index(value = ["pedido_historico_id"]),
        Index(value = ["pro_codi"])
    ]
)
data class PedidoHistoricoItemEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // ── Chave estrangeira ────────────────────────────────────────────────
    @ColumnInfo(name = "pedido_historico_id")
    val pedidoHistoricoId: Long,                 // FK → PedidoHistoricoEntity.id

    // ── Identificação do pedido no servidor (redundante para facilitar queries) ──
    @ColumnInfo(name = "codigo_pedido")
    val codigoPedido: Long,

    // ── Produto ──────────────────────────────────────────────────────────
    @ColumnInfo(name = "pro_codi")
    val proCodi: String,

    @ColumnInfo(name = "pro_desc")
    val proDesc: String?,

    @ColumnInfo(name = "ean")
    val ean: String?,

    @ColumnInfo(name = "tam_codi_estoque")
    val tamCodiEstoque: String?,

    @ColumnInfo(name = "pro_fracao")
    val proFracao: String?,                      // "S" ou "N"

    // ── Quantidades ──────────────────────────────────────────────────────
    @ColumnInfo(name = "quantidade")
    val quantidade: Double,

    // ── Preços ───────────────────────────────────────────────────────────
    @ColumnInfo(name = "preco_unitario")
    val precoUnitario: Double,                   // precoBaseSelecionado

    @ColumnInfo(name = "preco_unitario_formatado")
    val precoUnitarioFormatado: String,          // ex: "R$ 12,50"

    // ── Desconto ─────────────────────────────────────────────────────────
    @ColumnInfo(name = "desconto_valor")
    val descontoValor: Double,                   // 0.0 se não houver

    @ColumnInfo(name = "desconto_tipo")
    val descontoTipo: String?,                   // "Percentual" / "Valor" / null

    @ColumnInfo(name = "desconto_percentual_calculado")
    val descontoPercentualCalculado: Double,     // % real aplicada (0.0–100.0)

    // ── Totais do item ───────────────────────────────────────────────────
    @ColumnInfo(name = "subtotal_bruto")
    val subtotalBruto: Double,                   // precoUnitario * quantidade

    @ColumnInfo(name = "subtotal_liquido")
    val subtotalLiquido: Double,                 // subtotalBruto - desconto aplicado

    // ── Tabela de preço usada ────────────────────────────────────────────
    @ColumnInfo(name = "tabela_preco_indice")
    val tabelaPrecoIndice: Int?
)
