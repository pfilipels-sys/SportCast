package com.filipepimentel.sportcast

import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** O acesso à aplicação: criar conta, entrar, errar, ficar bloqueado e esquecer-se da palavra-passe. */
@RunWith(AndroidJUnit4::class)
class ContaTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    @After
    fun limpar() {
        Conta.apagarTudo(contexto)
    }

    @Test
    fun semContaNaoHaSessao() {
        assertFalse(Conta.existe(contexto))
        assertFalse(Conta.sessaoAberta)
    }

    @Test
    fun criarEntrarEErrar() {
        assertTrue(Conta.criar(contexto, "Filipe", "campeao2026".toCharArray()))
        assertTrue(Conta.existe(contexto))
        assertTrue(Conta.sessaoAberta)
        assertEquals("Filipe", Conta.utilizador(contexto))

        Conta.bloquear()
        assertFalse(Conta.sessaoAberta)
        // A palavra-passe errada não abre; o nome conta tal como se escreveu ou em minúsculas
        assertEquals(Resultado.Errado(4), Conta.entrar(contexto, "Filipe", "outra-coisa".toCharArray()))
        assertFalse(Conta.sessaoAberta)
        assertEquals(Resultado.Errado(3), Conta.entrar(contexto, "ninguem", "campeao2026".toCharArray()))
        assertEquals(Resultado.Certo, Conta.entrar(contexto, "  filipe ", "campeao2026".toCharArray()))
        assertTrue(Conta.sessaoAberta)
        // Entrar bem devolve as tentativas
        Conta.bloquear()
        assertEquals(Resultado.Errado(4), Conta.entrar(contexto, "Filipe", "x".toCharArray()))
    }

    @Test
    fun cincoErrosBloqueiamUmTempo() {
        Conta.criar(contexto, "Filipe", "campeao2026".toCharArray())
        Conta.bloquear()
        repeat(4) { Conta.entrar(contexto, "Filipe", "errada1".toCharArray()) }
        val quinta = Conta.entrar(contexto, "Filipe", "errada1".toCharArray())
        assertEquals(Resultado.Espera(30), quinta)
        // Durante a espera nem a palavra-passe certa abre
        val certa = Conta.entrar(contexto, "Filipe", "campeao2026".toCharArray())
        assertTrue(certa is Resultado.Espera)
        assertFalse(Conta.sessaoAberta)
    }

    @Test
    fun mudarAPalavraPasse() {
        Conta.criar(contexto, "Filipe", "campeao2026".toCharArray())
        assertEquals(Resultado.Errado(4), Conta.alterar(contexto, "errada1".toCharArray(), "nova-passe1".toCharArray()))
        assertEquals(Resultado.Certo, Conta.alterar(contexto, "campeao2026".toCharArray(), "nova-passe1".toCharArray()))
        Conta.bloquear()
        assertTrue(Conta.entrar(contexto, "Filipe", "campeao2026".toCharArray()) is Resultado.Errado)
        assertEquals(Resultado.Certo, Conta.entrar(contexto, "Filipe", "nova-passe1".toCharArray()))
    }

    @Test
    fun aPalavraPasseNaoFicaGuardadaEmTexto() {
        Conta.criar(contexto, "Filipe", "campeao2026".toCharArray())
        val tudo = contexto.getSharedPreferences("conta", 0).all.values.joinToString("|")
        assertFalse(tudo.contains("campeao2026"))
    }

    @Test
    fun impressaoDigitalSoAbreSeFoiAtivada() {
        Conta.criar(contexto, "Filipe", "campeao2026".toCharArray())
        Conta.bloquear()
        assertFalse(Conta.biometriaAtiva(contexto))
        assertFalse(Conta.entrarComBiometria(contexto))
        assertFalse(Conta.sessaoAberta)
        Conta.definirBiometria(contexto, true)
        assertTrue(Conta.entrarComBiometria(contexto))
        assertTrue(Conta.sessaoAberta)
        // Apagar a conta desliga-a
        Conta.apagarTudo(contexto)
        assertFalse(Conta.biometriaAtiva(contexto))
        assertFalse(Conta.entrarComBiometria(contexto))
    }

    @Test
    fun esquecerApagaAContaEOsDados() {
        Conta.criar(contexto, "Filipe", "campeao2026".toCharArray())
        contexto.getSharedPreferences("jogo", 0).edit().putString("qualquer", "coisa").commit()
        Conta.apagarTudo(contexto)
        assertFalse(Conta.existe(contexto))
        assertFalse(Conta.sessaoAberta)
        assertFalse(contexto.getSharedPreferences("jogo", 0).contains("qualquer"))
    }

    @Test
    fun oEcraDeEntradaMostraACriacaoOuOLogin() {
        ActivityScenario.launch(LoginActivity::class.java).use { cenario ->
            cenario.onActivity {
                val v = it.window.decorView
                assertTrue(v.findViewWithTag<EditText>("login-repetir") != null)
                assertEquals("CRIAR E ENTRAR", v.findViewWithTag<TextView>("login-entrar").text.toString())
            }
        }
        Conta.criar(contexto, "Filipe", "campeao2026".toCharArray())
        Conta.bloquear()
        ActivityScenario.launch(LoginActivity::class.java).use { cenario ->
            cenario.onActivity {
                val v = it.window.decorView
                assertTrue(v.findViewWithTag<EditText>("login-repetir") == null)
                assertEquals("ENTRAR", v.findViewWithTag<TextView>("login-entrar").text.toString())
                assertEquals("Filipe", v.findViewWithTag<EditText>("login-utilizador").text.toString())
            }
        }
    }
}
