package com.example.pondovenda.AppDatabase

import androidx.room.*

// ═══════════════════════════════════════════════════════════
// ENTIDADES PARA PEDIDO DE EMERGÊNCIA
// ═══════════════════════════════════════════════════════════

@Entity(tableName = "pedido_emergencia")
data class PedidoEmergenciaEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val clienteNome: String?,
    val clienteCodigo: String?,
    val clienteCpf: String?,
    val locCodi: String,
    val empCodi: String,
    val cxaCodi: String,
    val venCodi: String,
    val usCD: String,
    val tipoVenda: String,
    val tabelaPreco: Int?,
    val timestamp: Long,
    val ativo: Boolean = true,
    val codigoNaturezaOperacao: String? = null,
    val codigoLocalizacaoDestino: String? = null
)

@Entity(
    tableName = "produto_emergencia",
    foreignKeys = [
        ForeignKey(
            entity = PedidoEmergenciaEntity::class,
            parentColumns = ["id"],
            childColumns = ["pedidoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["pedidoId"])]
)
data class ProdutoEmergenciaEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val pedidoId: Long, // Chave estrangeira
    val proCodi: String,
    val proDesc: String?,
    val quantidade: Double,
    val precoUnitario: Double,
    val descontoValor: Double?,
    val descontoTipo: String?,
    val tamCodiEstoque: String?,
    val proFracao: String?
)
