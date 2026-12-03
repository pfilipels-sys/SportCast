package com.filipepimentel.sportcast

import org.json.JSONArray
import org.json.JSONObject

/** Um pedido vindo do telemóvel que serve de comando. */
sealed class Pedido {
    data class Golo(val lado: Lado, val diferenca: Int) : Pedido()
    data class Falta(val lado: Lado, val diferenca: Int) : Pedido()
    object Servico : Pedido()
    data class Exclusao(val lado: Lado) : Pedido()
    object Tempo : Pedido()
    object Parte : Pedido()
    object Gravacao : Pedido()
    data class Destaque(val tipo: String? = null) : Pedido()
}

/** As mesmas mensagens que a aplicação web usa, para os comandos serem compatíveis. */
object Protocolo {
    private const val LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun novoCodigo(): String = (1..6).map { LETRAS.random() }.joinToString("")

    /**
     * Devolve null para tudo o que não seja um pedido conhecido. [tipos] são os tipos de destaque
     * do desporto em curso; um tipo desconhecido fica como destaque sem tipo.
     */
    fun ler(texto: String, tipos: List<String> = Desporto.ANDEBOL.destaques): Pedido? = runCatching {
        val mensagem = JSONObject(texto)
        val dados = mensagem.optJSONObject("payload") ?: JSONObject()
        val lado = when (dados.optString("team")) {
            "home" -> Lado.CASA
            "away" -> Lado.FORA
            else -> null
        }
        when (mensagem.optString("action")) {
            "goal" -> {
                val diferenca = dados.optInt("delta")
                // +1, +2 e +3 (basquetebol) ou -1
                if (lado != null && (diferenca in 1..3 || diferenca == -1)) Pedido.Golo(lado, diferenca) else null
            }
            "foul" -> {
                val diferenca = dados.optInt("delta")
                if (lado != null && (diferenca == 1 || diferenca == -1)) Pedido.Falta(lado, diferenca) else null
            }
            "toggleServe" -> Pedido.Servico
            "penalty" -> lado?.let { Pedido.Exclusao(it) }
            "toggleClock" -> Pedido.Tempo
            "cyclePeriod" -> Pedido.Parte
            "toggleRecording" -> Pedido.Gravacao
            "highlight" -> Pedido.Destaque(dados.optString("type").takeIf { it in tipos })
            else -> null
        }
    }.getOrNull()

    fun estado(jogo: Jogo, aGravar: Boolean, destaquePronto: Boolean, destaqueADecorrer: Boolean): String =
        JSONObject()
            .put("homeName", jogo.casa.nome)
            .put("awayName", jogo.fora.nome)
            .put("homeColor", Equipas.corParaTexto(jogo.casa.cor))
            .put("awayColor", Equipas.corParaTexto(jogo.fora.cor))
            .put("homeScore", jogo.casa.golos)
            .put("awayScore", jogo.fora.golos)
            .put("periodLabel", jogo.quadro().parte)
            .put("sport", jogo.desporto.name)
            .put("sportTitle", jogo.desporto.titulo)
            .put("scoreType", jogo.desporto.placar.name)
            .put("hasClock", jogo.desporto.temRelogio)
            .put("hasPenalties", jogo.desporto.temExclusoes)
            .put("penaltyLabel", jogo.desporto.botaoExclusao)
            .put("hasFouls", jogo.desporto.temFaltas)
            .put("homeFouls", jogo.casa.faltas)
            .put("awayFouls", jogo.fora.faltas)
            .put("homeColumns", JSONArray(jogo.quadro().colunasCasa))
            .put("awayColumns", JSONArray(jogo.quadro().colunasFora))
            .put("setHistory", jogo.historico.joinToString("  "))
            .put("highlightTypes", JSONArray(jogo.desporto.destaques))
            .put("elapsedSeconds", jogo.segundos)
            .put("clockRunning", jogo.aContar)
            .put("penaltyText", jogo.desporto.rotuloExclusao)
            .put("homePenalties", JSONArray(jogo.casa.exclusoes))
            .put("awayPenalties", JSONArray(jogo.fora.exclusoes))
            .put("isRecording", aGravar)
            .put("highlightReady", destaquePronto)
            .put("highlightPending", destaqueADecorrer)
            .toString()
}
