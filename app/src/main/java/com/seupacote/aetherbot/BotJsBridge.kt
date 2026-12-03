package com.seupacote.aetherbot

import android.util.Log
import android.webkit.JavascriptInterface
import org.json.JSONObject

class BotJsBridge(
    private val onFecharHud: () -> Unit,
    private val onStatusMudou: (Boolean) -> Unit
) {

    @JavascriptInterface
    fun atualizarConfig(jsonString: String) {
        try {
            val json = JSONObject(jsonString)
            BotConfig.botAtivo = json.optBoolean("botAtivo", false)
            BotConfig.hpPorcentagem = json.optInt("hpPorcentagem", 55)
            BotConfig.curaAtiva = json.optBoolean("curaAtiva", true)
            BotConfig.loteAtivo = json.optBoolean("loteAtivo", true)
            BotConfig.autoHuntAtivo = json.optBoolean("autoHuntAtivo", true)
            BotConfig.mapaSelecionado = json.optString("mapaSelecionado", "Esgotos de Karthul")
            BotConfig.delayMs = json.optInt("delayMs", 350)

            val arr = json.optJSONArray("raridades")
            if (arr != null) {
                val lista = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    lista.add(arr.getString(i))
                }
                BotConfig.raridadesSelecionadas = lista
            }

            Log.d("AetherBot", "Config atualizada: Ativo=${BotConfig.botAtivo} | HP=${BotConfig.hpPorcentagem}% | Mapa=${BotConfig.mapaSelecionado}")
            onStatusMudou(BotConfig.botAtivo)
        } catch (e: Exception) {
            Log.e("AetherBot", "Erro ao ler JSON do HUD", e)
        }
    }

    @JavascriptInterface
    fun fecharOverlay() {
        onFecharHud()
    }
}
