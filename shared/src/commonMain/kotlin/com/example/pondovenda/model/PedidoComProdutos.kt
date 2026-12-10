package com.example.pondovenda.model

import com.example.pondovenda.AppDatabase.PedidoEmergenciaEntity
import com.example.pondovenda.AppDatabase.ProdutoEmergenciaEntity

data class PedidoComProdutos(
    val pedido: PedidoEmergenciaEntity,
    val produtos: List<ProdutoEmergenciaEntity>
)
