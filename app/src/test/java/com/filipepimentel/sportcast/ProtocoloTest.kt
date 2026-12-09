package com.filipepimentel.sportcast

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocoloTest {
    @Test
    fun entendeOsPedidosDoComandoWeb() {
        assertEquals(
            Pedido.Golo(Lado.CASA, 1),
            Protocolo.ler("""{"action":"goal","payload":{"team":"home","delta":1}}"""),
        )
        assertEquals(
            Pedido.Exclusao(Lado.FORA),
            Protocolo.ler("""{"action":"penalty","payload":{"team":"away"}}"""),
        )
        assertEquals(Pedido.Tempo, Protocolo.ler("""{"action":"toggleClock","payload":{}}"""))
        assertEquals(Pedido.Parte, Protocolo.ler("""{"action":"cyclePeriod"}"""))
        assertEquals(Pedido.Gravacao, Protocolo.ler("""{"action":"toggleRecording"}"""))
        assertEquals(Pedido.Destaque(null), Protocolo.ler("""{"action":"highlight"}"""))
        assertEquals(Pedido.Destaque("7 metros"), Protocolo.ler("""{"action":"highlight","payload":{"type":"7 metros"}}"""))
        assertEquals(Pedido.Destaque(null), Protocolo.ler("""{"action":"highlight","payload":{"type":"outro"}}"""))
    }

    @Test
    fun entendeOsPedidosNovosDosOutrosDesportos() {
        assertEquals(Pedido.Golo(Lado.FORA, 3), Protocolo.ler("""{"action":"goal","payload":{"team":"away","delta":3}}"""))
        assertEquals(Pedido.Falta(Lado.CASA, 1), Protocolo.ler("""{"action":"foul","payload":{"team":"home","delta":1}}"""))
        assertEquals(Pedido.Servico, Protocolo.ler("""{"action":"toggleServe"}"""))
        val tipos = Desporto.BASQUETEBOL.destaques
        assertEquals(
            Pedido.Destaque("Triplo"),
            Protocolo.ler("""{"action":"highlight","payload":{"type":"Triplo"}}""", tipos),
        )
        // "7 metros" é do andebol: no basquetebol não conta
        assertEquals(
            Pedido.Destaque(null),
            Protocolo.ler("""{"action":"highlight","payload":{"type":"7 metros"}}""", tipos),
        )
    }

    @Test
    fun oEstadoDizODesportoEOsBotoesQueTem() {
        val jogo = Jogo()
        jogo.mudarDesporto(Desporto.TENIS)
        val estado = JSONObject(Protocolo.estado(jogo, false, false, false))
        assertEquals("TENIS", estado.getString("sport"))
        assertEquals(false, estado.getBoolean("hasClock"))
        assertEquals(3, estado.getJSONArray("homeColumns").length())
        assertEquals("Ás", estado.getJSONArray("highlightTypes").getString(0))
    }

    @Test
    fun ignoraPedidosEstranhos() {
        assertNull(Protocolo.ler("isto não é JSON"))
        assertNull(Protocolo.ler("""{"action":"apagarTudo"}"""))
        assertNull(Protocolo.ler("""{"action":"goal","payload":{"team":"home","delta":50}}"""))
        assertNull(Protocolo.ler("""{"action":"goal","payload":{"team":"home","delta":0}}"""))
        assertNull(Protocolo.ler("""{"action":"penalty","payload":{"team":"arbitro"}}"""))
    }

    @Test
    fun enviaOEstadoComOsNomesDaWeb() {
        val jogo = Jogo()
        jogo.golo(Lado.FORA, 1)
        jogo.excluir(Lado.CASA, 0)
        val estado = JSONObject(Protocolo.estado(jogo, aGravar = true, destaquePronto = true, destaqueADecorrer = false))
        assertEquals("CASFM", estado.getString("homeName"))
        assertEquals("#dc2626", estado.getString("awayColor"))
        assertEquals(1, estado.getInt("awayScore"))
        assertEquals(120, estado.getJSONArray("homePenalties").getInt(0))
        assertTrue(estado.getBoolean("isRecording"))
        assertEquals("1ª PARTE", estado.getString("periodLabel"))
    }

    @Test
    fun codigoDeSeisLetrasSemConfusoes() {
        repeat(50) { assertTrue(Protocolo.novoCodigo().matches(Regex("[A-HJ-NP-Z2-9]{6}"))) }
    }

    @Test
    fun acoesDeJogadorEAnular() {
        assertEquals(
            Pedido.Jogador(Lado.CASA, "7", "yellow"),
            Protocolo.ler("""{"action":"player","payload":{"team":"home","number":"7","kind":"yellow"}}"""),
        )
        assertEquals(null, Protocolo.ler("""{"action":"player","payload":{"team":"home","number":"7","kind":"x"}}"""))
        assertEquals(Pedido.Anular, Protocolo.ler("""{"action":"undoLast"}"""))
    }

    @Test
    fun botoesDeJogadorSegundoODesporto() {
        assertEquals(listOf("Golo", "2 min", "Amarelo", "Vermelho").size, Protocolo.acoesDeJogador(Desporto.ANDEBOL).size)
        assertEquals(true, Protocolo.acoesDeJogador(Desporto.BASQUETEBOL).any { it.first == "goal3" })
        assertEquals(true, Protocolo.acoesDeJogador(Desporto.TREINO).isEmpty())
    }
}
