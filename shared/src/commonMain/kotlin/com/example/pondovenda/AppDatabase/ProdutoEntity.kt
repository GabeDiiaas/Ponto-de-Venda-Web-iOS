package com.example.pondovenda.AppDatabase

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "produtos")
data class ProdutoEntity(
    @PrimaryKey val proCodi: String,
    val proSitu: String,
    val proDesc: String,
    val vendaLocCodi: String,
    val prodPreco: String?,
    val prodTabelasPrco: String?,
    val tamCodi: String?,
    val mftFoto: ByteArray?,
    val locCodi: String?,
    val dptDesc: String?,
    val secNome: String?,
    val gruDesc: String?,
    val sgrDesc: String?,
    val famDesc: String?,
    val forNome: String?,
    val corProduto: String?,
    val coresProduto: String?,
    val prodTamanho: String?,
    val refeProduto: String?,


    val eansJson: String?,

    val prodPrecoMinimo: String?,

    val estoque: String?,
    val proFracao: String?,
    val corCodi: String?,
    val forCodi: String?



)
