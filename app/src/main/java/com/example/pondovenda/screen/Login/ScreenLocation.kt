package com.example.pondovenda.screen.Login

import androidx.compose.runtime.Composable
import com.example.pondovenda.model.LocalizationUser
import com.example.pondovenda.model.SessionManager
import com.example.pondovenda.network.ApiClient

@Composable
fun LocalizationScreen(
    locCodi: String? = null,
    empCodi: String? = null,
    cxaCodi: String? = null,
    venCodi: String? = null,
    usCD: String? = null,
    onItemClick: suspend (LocalizationUser, String, String, String, String) -> Unit,
) {
    LocalizationScreenContent(
        locCodi, empCodi, cxaCodi, venCodi, usCD,
        carregarLocalizacoes = { loc, emp, user, cxa, ven ->
            val result = ApiClient.apiService.getLocalizationUser(
                locCodi = loc, empCodi = emp, usCodi = user, cxaCodi = cxa,
                vendCodi = ven, instancia = SessionManager.getInstancia(),
            )
            LocalizacoesResult(result.code(), result.body()?.localizacao.orEmpty())
        },
        onItemClick = onItemClick,
    )
}
