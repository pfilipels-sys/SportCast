package com.filipepimentel.sportcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CofreTest {
    private val poucas = 1_000 // iterações a menos só para os testes serem rápidos

    @Test
    fun omesmoSegredoComOMesmoSalDaOMesmoResumo() {
        val sal = Cofre.gerarSal()
        val a = Cofre.resumo("segredo123".toCharArray(), sal, poucas)
        val b = Cofre.resumo("segredo123".toCharArray(), sal, poucas)
        assertTrue(Cofre.igual(a, b))
        assertEquals(32, a.size)
    }

    @Test
    fun segredoOuSalDiferentesDaoResumosDiferentes() {
        val sal = Cofre.gerarSal()
        val a = Cofre.resumo("segredo123".toCharArray(), sal, poucas)
        assertFalse(Cofre.igual(a, Cofre.resumo("segredo124".toCharArray(), sal, poucas)))
        assertFalse(Cofre.igual(a, Cofre.resumo("segredo123".toCharArray(), Cofre.gerarSal(), poucas)))
    }

    @Test
    fun oResumoNaoContemAPalavraPasse() {
        val resumo = Cofre.resumo("segredo123".toCharArray(), Cofre.gerarSal(), poucas)
        assertFalse(String(resumo, Charsets.ISO_8859_1).contains("segredo"))
    }

    @Test
    fun osSaisNaoSeRepetem() {
        assertFalse(Cofre.igual(Cofre.gerarSal(), Cofre.gerarSal()))
    }

    @Test
    fun validaOUtilizador() {
        assertNotNull(Cofre.erroDoNome("ab"))
        assertNotNull(Cofre.erroDoNome("   a "))
        assertNull(Cofre.erroDoNome("Filipe"))
        assertNotNull(Cofre.erroDoNome("x".repeat(31)))
    }

    @Test
    fun validaAPalavraPasse() {
        assertNotNull(Cofre.erroDaPasse("12345"))
        assertNotNull(Cofre.erroDaPasse("111111"))
        assertNull(Cofre.erroDaPasse("123456"))
        assertNull(Cofre.erroDaPasse("campeao2026"))
        assertNotNull(Cofre.erroDaPasse("x".repeat(65)))
    }

    @Test
    fun nomesComparamSeSemMaiusculasNemEspacos() {
        assertEquals(Cofre.normalizar("Filipe"), Cofre.normalizar("  filipe "))
    }

    @Test
    fun aEsperaComecaNaQuintaFalhaEDuplica() {
        assertEquals(0, Cofre.esperaPorFalhas(1))
        assertEquals(0, Cofre.esperaPorFalhas(4))
        assertEquals(30, Cofre.esperaPorFalhas(5))
        assertEquals(60, Cofre.esperaPorFalhas(6))
        assertEquals(120, Cofre.esperaPorFalhas(7))
        assertEquals(900, Cofre.esperaPorFalhas(30)) // nunca passa dos 15 minutos
    }
}
