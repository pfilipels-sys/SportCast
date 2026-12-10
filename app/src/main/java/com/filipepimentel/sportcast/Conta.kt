package com.filipepimentel.sportcast

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** A parte da conta que não depende do Android (e por isso se testa no computador). */
object Cofre {
    const val ITERACOES = 120_000
    const val TENTATIVAS = 5
    const val MIN_PASSE = 6
    const val MAX_PASSE = 64
    private const val ESPERA_BASE = 30L
    private const val ESPERA_MAXIMA = 900L

    fun gerarSal(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    /** PBKDF2 com SHA-256: a palavra-passe nunca fica guardada, só este resumo. */
    fun resumo(passe: CharArray, sal: ByteArray, iteracoes: Int = ITERACOES): ByteArray {
        val especificacao = PBEKeySpec(passe, sal, iteracoes, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(especificacao).encoded
        } finally {
            especificacao.clearPassword()
        }
    }

    /** Comparação em tempo constante. */
    fun igual(a: ByteArray, b: ByteArray) = MessageDigest.isEqual(a, b)

    fun normalizar(nome: String) = nome.trim().lowercase()

    fun erroDoNome(nome: String): String? = when {
        nome.trim().length < 3 -> "O utilizador precisa de pelo menos 3 letras."
        nome.trim().length > 30 -> "O utilizador pode ter no máximo 30 caracteres."
        else -> null
    }

    fun erroDaPasse(passe: String): String? = when {
        passe.length < MIN_PASSE -> "A palavra-passe precisa de pelo menos $MIN_PASSE caracteres."
        passe.length > MAX_PASSE -> "A palavra-passe pode ter no máximo $MAX_PASSE caracteres."
        passe.all { it.isDigit() } && passe.toSet().size == 1 -> "Escolha uma palavra-passe menos óbvia."
        else -> null
    }

    /** Segundos de espera depois de [falhas] tentativas falhadas seguidas: 0 até à 4.ª, depois 30 s e sempre a dobrar. */
    fun esperaPorFalhas(falhas: Int): Long {
        if (falhas < TENTATIVAS) return 0
        val duplicacoes = (falhas - TENTATIVAS).coerceAtMost(10)
        return (ESPERA_BASE shl duplicacoes).coerceAtMost(ESPERA_MAXIMA)
    }
}

sealed class Resultado {
    object Certo : Resultado()
    data class Errado(val restantes: Int) : Resultado()
    data class Espera(val segundos: Int) : Resultado()
}

/**
 * A conta do utilizador, criada no primeiro arranque e guardada só neste telemóvel.
 * Protege a abertura da aplicação; não cifra os ficheiros.
 */
object Conta {
    /** Só vive na memória desta execução: se a aplicação for fechada, pede-se a palavra-passe outra vez. */
    @Volatile
    var sessaoAberta = false

    /** Minutos fora da aplicação a partir dos quais volta a pedir a palavra-passe. */
    const val MINUTOS_AUSENTE = 5
    private var saiuEm = 0L

    private fun dados(c: Context) = c.getSharedPreferences("conta", Context.MODE_PRIVATE)

    fun existe(c: Context) = dados(c).contains("resumo")

    fun utilizador(c: Context): String = dados(c).getString("utilizador", "").orEmpty()

    fun criar(c: Context, utilizador: String, passe: CharArray): Boolean {
        if (Cofre.erroDoNome(utilizador) != null || Cofre.erroDaPasse(String(passe)) != null) return false
        val sal = Cofre.gerarSal()
        val resumo = Cofre.resumo(passe, sal)
        val gravado = dados(c).edit().clear()
            .putString("utilizador", utilizador.trim())
            .putString("nome", Cofre.normalizar(utilizador))
            .putString("sal", Base64.encodeToString(sal, Base64.NO_WRAP))
            .putString("resumo", Base64.encodeToString(resumo, Base64.NO_WRAP))
            .putInt("iteracoes", Cofre.ITERACOES)
            .commit()
        if (gravado) abrirSessao()
        return gravado
    }

    fun entrar(c: Context, utilizador: String, passe: CharArray): Resultado {
        val d = dados(c)
        val agora = System.currentTimeMillis()
        val ate = d.getLong("bloqueado_ate", 0)
        if (ate > agora) return Resultado.Espera(((ate - agora + 999) / 1000).toInt())
        if (!conferir(d, utilizador, passe)) {
            val falhas = d.getInt("falhas", 0) + 1
            val espera = Cofre.esperaPorFalhas(falhas)
            // commit: fechar a aplicação à força não pode devolver as tentativas
            d.edit().putInt("falhas", falhas)
                .putLong("bloqueado_ate", if (espera > 0) agora + espera * 1000 else 0).commit()
            return if (espera > 0) Resultado.Espera(espera.toInt()) else Resultado.Errado(Cofre.TENTATIVAS - falhas)
        }
        d.edit().putInt("falhas", 0).putLong("bloqueado_ate", 0).commit()
        abrirSessao()
        return Resultado.Certo
    }

    /** Muda a palavra-passe, se a atual estiver certa. */
    fun alterar(c: Context, atual: CharArray, nova: CharArray): Resultado {
        val d = dados(c)
        val agora = System.currentTimeMillis()
        val ate = d.getLong("bloqueado_ate", 0)
        if (ate > agora) return Resultado.Espera(((ate - agora + 999) / 1000).toInt())
        if (!conferir(d, utilizador(c), atual)) {
            val falhas = d.getInt("falhas", 0) + 1
            val espera = Cofre.esperaPorFalhas(falhas)
            d.edit().putInt("falhas", falhas)
                .putLong("bloqueado_ate", if (espera > 0) agora + espera * 1000 else 0).commit()
            return if (espera > 0) Resultado.Espera(espera.toInt()) else Resultado.Errado(Cofre.TENTATIVAS - falhas)
        }
        val sal = Cofre.gerarSal()
        d.edit().putString("sal", Base64.encodeToString(sal, Base64.NO_WRAP))
            .putString("resumo", Base64.encodeToString(Cofre.resumo(nova, sal), Base64.NO_WRAP))
            .putInt("iteracoes", Cofre.ITERACOES)
            .putInt("falhas", 0).putLong("bloqueado_ate", 0).commit()
        return Resultado.Certo
    }

    private fun conferir(d: android.content.SharedPreferences, utilizador: String, passe: CharArray): Boolean {
        val sal = Base64.decode(d.getString("sal", "").orEmpty(), Base64.NO_WRAP)
        val esperado = Base64.decode(d.getString("resumo", "").orEmpty(), Base64.NO_WRAP)
        // O resumo calcula-se sempre, mesmo com o utilizador errado, para não se notar qual dos dois falhou
        val obtido = Cofre.resumo(passe, sal, d.getInt("iteracoes", Cofre.ITERACOES))
        val passeCerta = Cofre.igual(obtido, esperado)
        val nomeCerto = Cofre.normalizar(utilizador) == d.getString("nome", "")
        return passeCerta && nomeCerto
    }

    /** E-mail da conta Google ligada a esta conta (vazio se nenhuma). */
    fun googleLigado(c: Context): String = dados(c).getString("google", "").orEmpty()

    fun ligarGoogle(c: Context, email: String) {
        dados(c).edit().putString("google", Cofre.normalizar(email)).putBoolean("google_perguntado", true).commit()
    }

    fun googlePerguntado(c: Context) = dados(c).getBoolean("google_perguntado", false)

    fun naoQuerGoogle(c: Context) {
        dados(c).edit().putBoolean("google_perguntado", true).commit()
    }

    /** Entrar com a conta Google já ligada: só vale se o e-mail for o mesmo. */
    fun entrarComGoogle(c: Context, email: String): Boolean {
        val ligado = googleLigado(c)
        if (!existe(c) || ligado.isEmpty() || Cofre.normalizar(email) != ligado) return false
        abrirSessao()
        return true
    }

    /** Entrar com a impressão digital (já reconhecida pelo sistema). Só vale se o utilizador a ativou. */
    fun entrarComBiometria(c: Context): Boolean {
        if (!biometriaAtiva(c)) return false
        abrirSessao()
        return true
    }

    fun biometriaAtiva(c: Context) = existe(c) && dados(c).getBoolean("biometria", false)

    fun definirBiometria(c: Context, ligada: Boolean) {
        dados(c).edit().putBoolean("biometria", ligada).putBoolean("biometria_perguntada", true).commit()
    }

    /** Já se perguntou ao utilizador, uma vez, se queria entrar com a impressão digital? */
    fun biometriaPerguntada(c: Context) = dados(c).getBoolean("biometria_perguntada", false)

    fun naoQuerBiometria(c: Context) {
        dados(c).edit().putBoolean("biometria_perguntada", true).commit()
    }

    private fun abrirSessao() {
        sessaoAberta = true
        saiuEm = 0
    }

    fun bloquear() {
        sessaoAberta = false
    }

    /** Chamado quando a aplicação deixa de se ver. */
    fun saiu() {
        saiuEm = SystemClock.elapsedRealtime()
    }

    /** Verdadeiro se a aplicação esteve fora mais do que [MINUTOS_AUSENTE] minutos. */
    fun ausenteDemais(): Boolean =
        saiuEm != 0L && SystemClock.elapsedRealtime() - saiuEm > MINUTOS_AUSENTE * 60_000L

    /** "Esqueci-me da palavra-passe": a conta e tudo o que a aplicação guardou (equipas, opções, jogo) são apagados. */
    fun apagarTudo(c: Context) {
        sessaoAberta = false
        saiuEm = 0
        dados(c).edit().clear().commit()
        c.getSharedPreferences("jogo", Context.MODE_PRIVATE).edit().clear().commit()
        File(c.filesDir, "equipas.json").delete()
    }
}
