package com.example.pondovenda

import androidx.room.Embedded
import androidx.room.Relation
import com.example.pondovenda.AppDatabase.EstoqueEntity
import com.example.pondovenda.AppDatabase.ProdutoEntity

data class ProdutoWithEstoque(
    @Embedded val produto: ProdutoEntity,
    @Relation(
        parentColumn = "proCodi",
        entityColumn = "produtoProCodi"
    )
    val estoques: List<EstoqueEntity>
)
