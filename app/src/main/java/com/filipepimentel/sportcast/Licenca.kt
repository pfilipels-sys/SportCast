package com.filipepimentel.sportcast

import android.content.Context
import android.provider.Settings
import com.filipepimentel.sportcast.comum.CodigoLicenca
import java.io.File

/** A chave pública que confirma os códigos de ativação. Vazia = a licença está desligada (sem teste nem bloqueio). */
object ChaveLicenca {
    const val PUBLICA = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAES162cUMcjHkcuDIBJK7KgTECn5pSGwMHX1EDDezsCzX27iDRLYXa8qDhDOBF20sLj6mYsoTSKAMvOrM0mOkJyQ=="
}

/** Teste de 14 dias e ativação com código. */
object Licenca {
    const val DIAS = 14
    private const val DIA = 86_400_000L
    /** Pequenas diferenças do relógio (sincronização da rede) não contam como data alterada. */
    private const val FOLGA = 10 * 60_000L

    sealed class Estado {
        object Desligada : Estado()
        object Ativada : Estado()
        data class EmTeste(val dias: Int) : Estado()
        object Expirada : Estado()
        object RelogioAlterado : Estado()
    }

    /** Decide o estado só com os números: fácil de testar. */
    fun avaliar(inicio: Long, ultimo: Long, agora: Long, ativada: Boolean): Estado {
        if (ativada) return Estado.Ativada
        if (agora < ultimo - FOLGA || agora < inicio - FOLGA) return Estado.RelogioAlterado
        val decorrido = agora - inicio
        if (decorrido >= DIAS * DIA) return Estado.Expirada
        return Estado.EmTeste(((DIAS * DIA - decorrido + DIA - 1) / DIA).toInt())
    }

    private fun prefs(c: Context) = c.getSharedPreferences("licenca", Context.MODE_PRIVATE)

    // O início fica em dois sítios: apagar só um deles não recomeça o teste
    private fun ficheiro(c: Context) = File(c.noBackupFilesDir, ".sc_inicio")

    fun id(c: Context): String {
        val androidId = Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        return CodigoLicenca.idDoTelemovel(androidId, c.packageName)
    }

    fun estado(c: Context, agora: Long = System.currentTimeMillis()): Estado {
        if (ChaveLicenca.PUBLICA.isEmpty()) return Estado.Desligada
        val p = prefs(c)
        val codigo = p.getString("codigo", "").orEmpty()
        if (codigo.isNotEmpty() && CodigoLicenca.verificar(ChaveLicenca.PUBLICA, id(c), codigo)) return Estado.Ativada

        val dePrefs = p.getLong("inicio", 0L)
        val deFicheiro = runCatching { ficheiro(c).readText().trim().toLong() }.getOrDefault(0L)
        val inicio = listOf(dePrefs, deFicheiro).filter { it > 0 }.minOrNull() ?: agora
        if (dePrefs != inicio) p.edit().putLong("inicio", inicio).apply()
        if (deFicheiro != inicio) runCatching { ficheiro(c).writeText(inicio.toString()) }

        val ultimo = p.getLong("ultimo", 0L)
        val estado = avaliar(inicio, ultimo, agora, false)
        if (estado !is Estado.RelogioAlterado && agora > ultimo) p.edit().putLong("ultimo", agora).apply()
        return estado
    }

    fun permitido(c: Context) = estado(c).let { it is Estado.Desligada || it is Estado.Ativada || it is Estado.EmTeste }

    /** Verdadeiro se o código serve para este telemóvel; fica guardado. */
    fun ativar(c: Context, codigo: String): Boolean {
        if (!CodigoLicenca.verificar(ChaveLicenca.PUBLICA, id(c), codigo)) return false
        prefs(c).edit().putString("codigo", codigo.filter { !it.isWhitespace() }).commit()
        return true
    }
}
