package com.example.pondovenda.model

import androidx.room.Embedded
import androidx.room.Relation
import com.example.pondovenda.AppDatabase.PedidoHistoricoEntity
import com.example.pondovenda.AppDatabase.PedidoHistoricoItemEntity

// ═══════════════════════════════════════════════════════════════════════
// Modelo de relação 1:N — cabeçalho + itens
// Usado em queries @Transaction do DAO
// ═══════════════════════════════════════════════════════════════════════

data class PedidoHistoricoComItens(
    @Embedded
    val pedido: PedidoHistoricoEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "pedido_historico_id"
    )
    val itens: List<PedidoHistoricoItemEntity>
)
