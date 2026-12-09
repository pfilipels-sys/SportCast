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
    /** Ação de um jogador: tipo = goal, penalty, foul, yellow ou red. */
    data class Jogador(val lado: Lado, val numero: String, val tipo: String) : Pedido()
    object Anular : Pedido()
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
            "player" -> {
                val tipo = dados.optString("kind")
                val numero = dados.optString("number")
                if (lado != null && tipo in setOf("goal", "goal2", "goal3", "penalty", "foul", "yellow", "red")) Pedido.Jogador(lado, numero, tipo) else null
            }
            "undoLast" -> Pedido.Anular
            "highlight" -> Pedido.Destaque(dados.optString("type").takeIf { it in tipos })
            else -> null
        }
    }.getOrNull()

    /** Botões de cada jogador no comando, conforme o desporto. */
    fun acoesDeJogador(d: Desporto): List<Pair<String, String>> = buildList {
        when (d.placar) {
            TipoPlacar.GOLOS -> add("goal" to "Golo")
            TipoPlacar.BASQUETE -> { add("goal" to "+1"); add("goal2" to "+2"); add("goal3" to "+3") }
            TipoPlacar.VOLEI, TipoPlacar.TENIS -> add("goal" to "Ponto")
            TipoPlacar.TREINO -> return@buildList
        }
        if (d.temExclusoes) add("penalty" to d.botaoExclusao)
        if (d.temFaltas) add("foul" to "Falta")
        if (d.placar == TipoPlacar.GOLOS) { add("yellow" to "Amarelo"); add("red" to "Vermelho") }
    }

    fun estado(
        jogo: Jogo, aGravar: Boolean, destaquePronto: Boolean, destaqueADecorrer: Boolean,
        /** Só quando as equipas, os jogadores ou as ligações mudam (logótipos são pesados). */
        plantel: Pair<List<Jogador>, List<Jogador>>? = null,
    ): String =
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
            .put("playerActions", JSONArray(acoesDeJogador(jogo.desporto).map { JSONObject().put("kind", it.first).put("label", it.second) }))
            .put("playerStats", JSONObject().apply {
                for ((chave, e) in jogo.estatisticas) {
                    put(chave, JSONArray(listOf(e.golos, e.exclusoes, e.amarelos, e.vermelhos, e.faltas)))
                }
            })
            .put("canUndoPlayer", jogo.acoesJogadores.isNotEmpty())
            .apply {
                if (plantel != null) {
                    put("homeLogo", jogo.casa.logo)
                    put("awayLogo", jogo.fora.logo)
                    put("homePlayers", JSONArray(plantel.first.map { JSONObject().put("n", it.numero).put("name", it.nome) }))
                    put("awayPlayers", JSONArray(plantel.second.map { JSONObject().put("n", it.numero).put("name", it.nome) }))
                    put("full", true)
                }
            }
            .toString()
}
