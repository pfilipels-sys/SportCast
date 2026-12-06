package com.filipepimentel.sportcast

import com.filipepimentel.sportcast.comum.CodigoLicenca
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LicencaTest {
    private val dia = 86_400_000L
    private val inicio = 1_800_000_000_000L

    @Test
    fun contaOsCatorzeDiasDeTeste() {
        assertEquals(Licenca.Estado.EmTeste(14), Licenca.avaliar(inicio, inicio, inicio, null))
        assertEquals(Licenca.Estado.EmTeste(1), Licenca.avaliar(inicio, inicio + 13 * dia, inicio + 13 * dia + 1000, null))
        assertEquals(Licenca.Estado.Expirada, Licenca.avaliar(inicio, inicio + 14 * dia, inicio + 14 * dia, null))
    }

    @Test
    fun relogioParaTrasBloqueia() {
        assertEquals(Licenca.Estado.RelogioAlterado, Licenca.avaliar(inicio, inicio + 5 * dia, inicio + 2 * dia, null))
        assertEquals(Licenca.Estado.EmTeste(10), Licenca.avaliar(inicio, inicio + 5 * dia, inicio + 5 * dia - 60_000, null))
        // Também com uma licença paga: recuar a data não alarga o prazo
        assertEquals(Licenca.Estado.RelogioAlterado, Licenca.avaliar(inicio, inicio + 5 * dia, inicio + 2 * dia, inicio + 100 * dia))
    }

    @Test
    fun licencaPagaTerminaNoFimDoPlano() {
        val fim = inicio + 30 * dia
        assertEquals(Licenca.Estado.EmTeste(30), Licenca.avaliar(inicio, inicio, inicio, fim))
        assertEquals(Licenca.Estado.EmTeste(1), Licenca.avaliar(inicio, inicio + 29 * dia, inicio + 29 * dia + 1000, fim))
        assertEquals(Licenca.Estado.Expirada, Licenca.avaliar(inicio, inicio + 30 * dia, inicio + 30 * dia, fim))
    }

    @Test
    fun codigoLevaODuracaoESoServeParaOTelemovelCerto() {
        val (privada, publica) = CodigoLicenca.novoPar()
        val id = CodigoLicenca.idDoTelemovel("abc123", "com.filipepimentel.sportcast")
        assertTrue(CodigoLicenca.idValido(id))
        val hoje = LocalDate.of(2026, 12, 6)
        for ((meses, ultimoDia) in listOf(1 to LocalDate.of(2027, 1, 6), 6 to LocalDate.of(2027, 6, 6), 12 to LocalDate.of(2027, 12, 6))) {
            val codigo = CodigoLicenca.assinar(privada, id, meses, hoje)
            val plano = CodigoLicenca.ler(publica, id, codigo)
            assertNotNull(plano)
            assertEquals(meses, plano!!.meses)
            assertEquals(ultimoDia, plano.ultimoDia)
        }
        val codigo = CodigoLicenca.assinar(privada, id, 6, hoje)
        // Maiúsculas, hífen e espaços no identificador não importam; quebras de linha no código também não
        assertNotNull(CodigoLicenca.ler(publica, id.lowercase().replace("-", " "), codigo.chunked(40).joinToString("\n")))
        // Outro telemóvel, e mudar a duração ou a data estraga a assinatura
        assertNull(CodigoLicenca.ler(publica, CodigoLicenca.idDoTelemovel("outro", "com.filipepimentel.sportcast"), codigo))
        assertNull(CodigoLicenca.ler(publica, id, codigo.replace("SC2-6-", "SC2-12-")))
        assertNull(CodigoLicenca.ler(publica, id, codigo.replace("-20261206-", "-20271206-")))
        assertNull(CodigoLicenca.ler(publica, id, codigo.dropLast(3) + "AAA"))
        assertNull(CodigoLicenca.ler(CodigoLicenca.novoPar().second, id, codigo))
        assertNull(CodigoLicenca.ler(publica, id, "lixo"))
    }

    @Test
    fun planosEPrecos() {
        assertEquals(listOf(1, 6, 12), CodigoLicenca.PLANOS.map { it.meses })
        assertEquals(listOf("10 €", "50 €", "100 €"), CodigoLicenca.PLANOS.map { it.preco })
        assertTrue(Licenca.precos().contains("6 meses 50 €"))
    }

    @Test
    fun copiaDeSegurancaRestauraAsChaves() {
        val (privada, publica) = CodigoLicenca.novoPar()
        assertEquals(privada to publica, CodigoLicenca.lerCopia(CodigoLicenca.copia(privada, publica)))
        assertNull(CodigoLicenca.lerCopia(CodigoLicenca.copia(privada, CodigoLicenca.novoPar().second)))
        assertNull(CodigoLicenca.lerCopia("SCK1:x"))
    }

    @Test
    fun chavePublicaDaAplicacaoEUmaChaveValida() {
        val chave = java.security.KeyFactory.getInstance("EC").generatePublic(
            java.security.spec.X509EncodedKeySpec(java.util.Base64.getDecoder().decode(ChaveLicenca.PUBLICA)),
        ) as java.security.interfaces.ECPublicKey
        assertEquals(256, chave.params.order.bitLength())
    }
}
