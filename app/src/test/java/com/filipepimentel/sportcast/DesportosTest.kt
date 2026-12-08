package com.filipepimentel.sportcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesportosTest {
    private fun jogoDe(d: Desporto) = Jogo().apply { mudarDesporto(d) }

    private fun pontos(j: Jogo, lado: Lado, n: Int) = repeat(n) { j.golo(lado, 1) }

    @Test
    fun oMenuTemOsSeteDesportosNaOrdemPedida() {
        assertEquals(
            listOf("Ténis", "Futebol", "Andebol", "Voleibol", "Hóquei em patins", "Basquetebol", "Treino"),
            Desporto.MENU.map { it.titulo },
        )
        assertEquals(Desporto.entries.toSet(), Desporto.MENU.toSet())
    }

    @Test
    fun treinoSoTemRelogioSemEquipasNemExclusoes() {
        val t = Desporto.TREINO
        assertTrue(t.soRelogio)
        assertTrue(t.temRelogio)
        assertFalse(t.temExclusoes)
        assertFalse(t.temFaltas)
        assertEquals(listOf("TREINO"), t.partes)
    }

    @Test
    fun cadaDesportoTemAsSuasPartes() {
        assertEquals(listOf("1ª PARTE", "2ª PARTE", "PROL. 1", "PROL. 2"), Desporto.FUTEBOL.partes)
        assertEquals(listOf("1º Q", "2º Q", "3º Q", "4º Q", "PROL. 1", "PROL. 2", "PROL. 3"), Desporto.BASQUETEBOL.partes)
        assertEquals(5, Desporto.VOLEIBOL.partes.size)
        assertEquals(5, Desporto.TENIS.partes.size)
    }

    @Test
    fun soAndebolEHoqueiTemSuspensoesDeDoisMinutos() {
        assertTrue(Desporto.ANDEBOL.temExclusoes)
        assertTrue(Desporto.HOQUEI_PATINS.temExclusoes)
        assertFalse(Desporto.FUTEBOL.temExclusoes)
        assertFalse(jogoDe(Desporto.BASQUETEBOL).excluir(Lado.CASA, 0))
        assertTrue(jogoDe(Desporto.HOQUEI_PATINS).excluir(Lado.CASA, 0))
    }

    @Test
    fun basquetebolContaCestosDeUmDoisETres() {
        val j = jogoDe(Desporto.BASQUETEBOL)
        j.golo(Lado.CASA, 3)
        j.golo(Lado.CASA, 2)
        j.golo(Lado.CASA, 1)
        j.golo(Lado.FORA, 2)
        assertEquals(listOf("6"), j.quadro().colunasCasa)
        assertEquals(listOf("2"), j.quadro().colunasFora)
    }

    @Test
    fun faltasContamPorQuartoEZeramNoSeguinte() {
        val j = jogoDe(Desporto.BASQUETEBOL)
        repeat(5) { j.falta(Lado.CASA, 1) }
        assertEquals(5, j.quadro().faltasCasa)
        assertEquals(5, j.quadro().limiteFaltas)
        j.proximaParte()
        assertEquals(0, j.quadro().faltasCasa)
        // Futebol não conta faltas
        assertEquals(-1, jogoDe(Desporto.FUTEBOL).quadro().faltasCasa)
    }

    @Test
    fun hoqueiAvisaNaDecimaFalta() {
        val j = jogoDe(Desporto.HOQUEI_PATINS)
        assertEquals(10, j.quadro().limiteFaltas)
    }

    @Test
    fun voleibolSetsDe25ComDoisDePontosDeDiferenca() {
        val j = jogoDe(Desporto.VOLEIBOL)
        pontos(j, Lado.CASA, 24)
        pontos(j, Lado.FORA, 24)
        pontos(j, Lado.CASA, 1) // 25-24: ainda não, falta a diferença de 2
        assertEquals(0, j.casa.sets)
        pontos(j, Lado.CASA, 1) // 26-24
        assertEquals(1, j.casa.sets)
        assertEquals(listOf("26-24"), j.historico)
        assertEquals(0, j.casa.golos)
        assertEquals("SET 2", j.quadro().parte)
        assertEquals(listOf("1", "0"), j.quadro().colunasCasa)
    }

    @Test
    fun voleibolQuintoSetVaiAte15() {
        val j = jogoDe(Desporto.VOLEIBOL)
        repeat(2) {
            pontos(j, Lado.CASA, 25)
            pontos(j, Lado.FORA, 25)
        }
        assertEquals(2, j.casa.sets)
        assertEquals(2, j.fora.sets)
        assertEquals("SET 5", j.quadro().parte)
        pontos(j, Lado.FORA, 15)
        assertEquals(Lado.FORA, j.terminado)
        assertEquals("FIM", j.quadro().parte)
        // Depois do fim já não se somam pontos
        pontos(j, Lado.FORA, 3)
        assertEquals(3, j.fora.sets)
    }

    @Test
    fun menosUmDesfazOUltimoPonto() {
        val j = jogoDe(Desporto.VOLEIBOL)
        pontos(j, Lado.CASA, 3)
        j.golo(Lado.FORA, -1)
        assertEquals(2, j.casa.golos)
        // Também desfaz um set que acabou de fechar
        pontos(j, Lado.CASA, 23)
        assertEquals(1, j.casa.sets)
        j.golo(Lado.CASA, -1)
        assertEquals(0, j.casa.sets)
        assertEquals(24, j.casa.golos)
        assertTrue(j.historico.isEmpty())
    }

    @Test
    fun tenisPontosJogosESets() {
        val j = jogoDe(Desporto.TENIS)
        assertEquals(listOf("0", "0", "0"), j.quadro().colunasCasa)
        pontos(j, Lado.CASA, 1)
        assertEquals("15", j.quadro().colunasCasa[2])
        pontos(j, Lado.CASA, 2)
        assertEquals("40", j.quadro().colunasCasa[2])
        pontos(j, Lado.CASA, 1) // jogo
        assertEquals(1, j.casa.golos)
        assertEquals("0", j.quadro().colunasCasa[2])
        assertEquals(Lado.FORA, j.servidorAgora()) // o serviço troca a cada jogo
    }

    @Test
    fun tenisVantagemEIgualdade() {
        val j = jogoDe(Desporto.TENIS)
        pontos(j, Lado.CASA, 3)
        pontos(j, Lado.FORA, 3)
        assertEquals("40", j.quadro().colunasCasa[2])
        pontos(j, Lado.CASA, 1)
        assertEquals("AD", j.quadro().colunasCasa[2])
        assertEquals("40", j.quadro().colunasFora[2])
        pontos(j, Lado.FORA, 1) // volta à igualdade
        assertEquals("40", j.quadro().colunasCasa[2])
        assertEquals(0, j.casa.golos)
    }

    @Test
    fun tenisSeisJogosGanhamOSet() {
        val j = jogoDe(Desporto.TENIS)
        repeat(6) { pontos(j, Lado.CASA, 4) }
        assertEquals(1, j.casa.sets)
        assertEquals(listOf("6-0"), j.historico)
        assertEquals("SET 2", j.quadro().parte)
    }

    @Test
    fun tenisSeisIgualJogaTieBreakAteSete() {
        val j = jogoDe(Desporto.TENIS)
        repeat(5) {
            pontos(j, Lado.CASA, 4)
            pontos(j, Lado.FORA, 4)
        }
        pontos(j, Lado.CASA, 4) // 6-5
        assertEquals(0, j.casa.sets)
        pontos(j, Lado.FORA, 4) // 6-6
        assertTrue(j.tiebreak)
        assertEquals("SET 1 TB", j.quadro().parte)
        pontos(j, Lado.CASA, 7)
        assertFalse(j.tiebreak)
        assertEquals(1, j.casa.sets)
        assertEquals(listOf("7-6"), j.historico)
    }

    @Test
    fun tenisMelhorDeTresSets() {
        val j = jogoDe(Desporto.TENIS)
        repeat(12) { pontos(j, Lado.CASA, 4) }
        assertEquals(Lado.CASA, j.terminado)
        assertEquals(listOf("6-0", "6-0"), j.historico)
    }

    @Test
    fun nomeDoVideoUsaOsSetsGanhos() {
        val j = jogoDe(Desporto.VOLEIBOL)
        j.casa.nome = "AAA"
        j.fora.nome = "BBB"
        pontos(j, Lado.CASA, 25)
        assertEquals("AAA 1 - BBB 0 set 2", j.nomeFicheiro())
        assertEquals("AAA vs BBB 1-0 Ás", j.nomeDestaque("Ás"))
    }

    @Test
    fun mudarDeDesportoComecaJogoNovoMasMantemAsEquipas() {
        val j = Jogo()
        j.casa.nome = "ABC"
        j.casa.golos = 7
        j.segundos = 300
        j.mudarDesporto(Desporto.FUTEBOL)
        assertEquals(Desporto.FUTEBOL, j.desporto)
        assertEquals("ABC", j.casa.nome)
        assertEquals(0, j.casa.golos)
        assertEquals(0, j.segundos)
    }

    @Test
    fun semCronometroNaoArranca() {
        val j = jogoDe(Desporto.TENIS)
        j.iniciar(0)
        assertFalse(j.aContar)
        assertFalse(j.quadro().mostrarRelogio)
    }

    @Test
    fun nomeDesconhecidoVoltaAoAndebol() {
        assertEquals(Desporto.ANDEBOL, Desporto.porNome(null))
        assertEquals(Desporto.ANDEBOL, Desporto.porNome("xpto"))
        assertEquals(Desporto.TENIS, Desporto.porNome("TENIS"))
        assertNull(jogoDe(Desporto.FUTEBOL).terminado)
    }
}
