package com.example.pondovenda.AppDatabase

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "estoque",
    foreignKeys = [ForeignKey(
        entity = ProdutoEntity::class,
        parentColumns = ["proCodi"],
        childColumns = ["produtoProCodi"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class EstoqueEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val produtoProCodi: String,
    val locCodi: String?,
    val empCodi: String?,
    val tamCodiEstoque: String?,
    val estQuan: Double?
)
