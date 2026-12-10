// ✅ ADICIONE NO model/Produto.kt OU em um novo arquivo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ✅ Classe que já existe (provavelmente) - confirme se tem
@Serializable
data class EstoqueLocal(
    @SerialName("LOC_CODI")
    val locCodi: String,

    @SerialName("EMP_CODI")
    val empCodi: String,

    @SerialName("EST_QUAN")
    val estQuan: Double,

    @SerialName("TAM_CODI_ESTOQUE")
    val tamCodiEstoque: String
)

// ✅ Response da nova rota
@Serializable
data class EstoqueApiResponse(
    @SerialName("data")
    val data: EstoqueAtualResponse? = null
)

// ✅ Dados dentro de data
@Serializable
data class EstoqueAtualResponse(
    @SerialName("PRO_CODI")
    val proCodi: String,

    @SerialName("ESTOQUES")
    val estoques: List<EstoqueLocal>
)
