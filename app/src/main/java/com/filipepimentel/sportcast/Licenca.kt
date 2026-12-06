package com.filipepimentel.sportcast

import android.content.Context
import android.provider.Settings
import com.filipepimentel.sportcast.comum.CodigoLicenca
import java.io.File

/** A chave pública que confirma os códigos de ativação. Vazia = a licença está desligada (sem teste nem bloqueio). */
object ChaveLicenca {
    const val PUBLICA = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAES162cUMcjHkcuDIBJK7KgTECn5pSGwMHX1EDDezsCzX27iDRLYXa8qDhDOBF20sLj6mYsoTSKAMvOrM0mOkJyQ=="
}

/** Teste de 14 dias e depois licença de 1, 6 ou 12 meses, ativada com um código. */
object Licenca {
    const val DIAS = 14
    private const val DIA = 86_400_000L
    /** Pequenas diferenças do relógio (sincronização da rede) não contam como data alterada. */
    private const val FOLGA = 10 * 60_000L

    sealed class Estado {
        object Desligada : Estado()
        /** Licença paga em vigor: [fim] é o instante em que termina. */
        data class Ativada(val plano: CodigoLicenca.Plano, val dias: Int) : Estado()
        data class EmTeste(val dias: Int) : Estado()
        object Expirada : Estado()
        /** O plano que estava ativo já terminou. */
        data class Terminada(val plano: CodigoLicenca.Plano) : Estado()
        object RelogioAlterado : Estado()
    }

    private fun diasAte(fim: Long, agora: Long) = ((fim - agora + DIA - 1) / DIA).toInt()

    /** Decide o estado só com os números: fácil de testar. [fimDoPlano] é o fim da licença ativada, se houver. */
    fun avaliar(inicio: Long, ultimo: Long, agora: Long, fimDoPlano: Long?): Estado {
        if (agora < ultimo - FOLGA) return Estado.RelogioAlterado
        if (fimDoPlano != null) return Estado.Expirada.takeIf { agora >= fimDoPlano } ?: Estado.EmTeste(diasAte(fimDoPlano, agora))
        if (agora < inicio - FOLGA) return Estado.RelogioAlterado
        val decorrido = agora - inicio
        if (decorrido >= DIAS * DIA) return Estado.Expirada
        return Estado.EmTeste(diasAte(inicio + DIAS * DIA, agora))
    }

    private fun prefs(c: Context) = c.getSharedPreferences("licenca", Context.MODE_PRIVATE)

    // O início fica em dois sítios: apagar só um deles não recomeça o teste
    private fun ficheiro(c: Context) = File(c.noBackupFilesDir, ".sc_inicio")

    fun id(c: Context): String {
        val androidId = Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        return CodigoLicenca.idDoTelemovel(androidId, c.packageName)
    }

    /** O plano guardado, se o código ainda for válido para este telemóvel. */
    fun plano(c: Context): CodigoLicenca.Plano? {
        val codigo = prefs(c).getString("codigo", "").orEmpty()
        return if (codigo.isEmpty()) null else CodigoLicenca.ler(ChaveLicenca.PUBLICA, id(c), codigo)
    }

    fun estado(c: Context, agora: Long = System.currentTimeMillis()): Estado {
        if (ChaveLicenca.PUBLICA.isEmpty()) return Estado.Desligada
        val p = prefs(c)
        val plano = plano(c)

        val dePrefs = p.getLong("inicio", 0L)
        val deFicheiro = runCatching { ficheiro(c).readText().trim().toLong() }.getOrDefault(0L)
        val inicio = listOf(dePrefs, deFicheiro).filter { it > 0 }.minOrNull() ?: agora
        if (dePrefs != inicio) p.edit().putLong("inicio", inicio).apply()
        if (deFicheiro != inicio) runCatching { ficheiro(c).writeText(inicio.toString()) }

        val ultimo = p.getLong("ultimo", 0L)
        val fim = plano?.fim()
        val base = avaliar(inicio, ultimo, agora, fim)
        val estado = when {
            base is Estado.RelogioAlterado -> base
            plano != null && base is Estado.EmTeste -> Estado.Ativada(plano, base.dias)
            plano != null -> Estado.Terminada(plano)
            else -> base
        }
        if (estado !is Estado.RelogioAlterado && agora > ultimo) p.edit().putLong("ultimo", agora).apply()
        return estado
    }

    fun permitido(c: Context) = estado(c).let { it is Estado.Desligada || it is Estado.Ativada || it is Estado.EmTeste }

    /** Verdadeiro se o código serve para este telemóvel; fica guardado. */
    fun ativar(c: Context, codigo: String): Boolean {
        if (CodigoLicenca.ler(ChaveLicenca.PUBLICA, id(c), codigo) == null) return false
        prefs(c).edit().putString("codigo", codigo.filter { !it.isWhitespace() }).commit()
        return true
    }

    fun data(d: java.time.LocalDate): String = d.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))

    /** "1 mês 10 €  ·  6 meses 50 €  ·  12 meses 100 €" */
    fun precos(): String = CodigoLicenca.PLANOS.joinToString("   ·   ") { "${it.nome} ${it.preco}" }
}
