package com.seupacote.aetherbot

object BotConfig {
    @Volatile var botAtivo: Boolean = false
    @Volatile var hpPorcentagem: Int = 55
    @Volatile var curaAtiva: Boolean = true
    @Volatile var loteAtivo: Boolean = true
    @Volatile var raridadesSelecionadas: List<String> = listOf("raro", "epico", "lendario", "mistico")
    @Volatile var autoHuntAtivo: Boolean = true
    @Volatile var mapaSelecionado: String = "Esgotos de Karthul"
    @Volatile var delayMs: Int = 350
}
