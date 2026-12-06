package com.filipepimentel.sportcast

import com.filipepimentel.sportcast.comum.CodigoLicenca
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicencaTest {
    private val dia = 86_400_000L
    private val inicio = 1_800_000_000_000L

    @Test
    fun contaOsCatorzeDias() {
        assertEquals(Licenca.Estado.EmTeste(14), Licenca.avaliar(inicio, inicio, inicio, false))
        assertEquals(Licenca.Estado.EmTeste(1), Licenca.avaliar(inicio, inicio + 13 * dia, inicio + 13 * dia + 1000, false))
        assertEquals(Licenca.Estado.Expirada, Licenca.avaliar(inicio, inicio + 14 * dia, inicio + 14 * dia, false))
    }

    @Test
    fun relogioParaTrasBloqueia() {
        // Já se tinha usado o telemóvel 5 dias depois do início; agora a data volta atrás
        assertEquals(Licenca.Estado.RelogioAlterado, Licenca.avaliar(inicio, inicio + 5 * dia, inicio + 2 * dia, false))
        // Uma diferença pequena (sincronização da rede) não conta
        assertEquals(Licenca.Estado.EmTeste(10), Licenca.avaliar(inicio, inicio + 5 * dia, inicio + 5 * dia - 60_000, false))
    }

    @Test
    fun ativadaIgnoraOTempo() {
        assertEquals(Licenca.Estado.Ativada, Licenca.avaliar(inicio, inicio + 50 * dia, inicio, true))
    }

    @Test
    fun codigoSoServeParaOTelemovelCerto() {
        val (privada, publica) = CodigoLicenca.novoPar()
        val id = CodigoLicenca.idDoTelemovel("abc123", "com.filipepimentel.sportcast")
        assertTrue(CodigoLicenca.idValido(id))
        val codigo = CodigoLicenca.assinar(privada, id)
        assertTrue(CodigoLicenca.verificar(publica, id, codigo))
        // Maiúsculas, hífen e espaços no identificador não importam; quebras de linha no código também não
        assertTrue(CodigoLicenca.verificar(publica, id.lowercase().replace("-", " "), codigo.chunked(40).joinToString("\n")))
        // Outro telemóvel
        val outro = CodigoLicenca.idDoTelemovel("outro", "com.filipepimentel.sportcast")
        assertFalse(CodigoLicenca.verificar(publica, outro, codigo))
        // Código alterado e chave de outro vendedor
        assertFalse(CodigoLicenca.verificar(publica, id, codigo.dropLast(3) + "AAA"))
        assertFalse(CodigoLicenca.verificar(CodigoLicenca.novoPar().second, id, codigo))
        assertFalse(CodigoLicenca.verificar(publica, id, "lixo"))
    }

    @Test
    fun copiaDeSegurancaRestauraAsChaves() {
        val (privada, publica) = CodigoLicenca.novoPar()
        assertEquals(privada to publica, CodigoLicenca.lerCopia(CodigoLicenca.copia(privada, publica)))
        assertEquals(null, CodigoLicenca.lerCopia(CodigoLicenca.copia(privada, CodigoLicenca.novoPar().second)))
        assertEquals(null, CodigoLicenca.lerCopia("SCK1:x"))
    }

    @Test
    fun chavePublicaDaAplicacaoEUmaChaveValida() {
        val chave = java.security.KeyFactory.getInstance("EC").generatePublic(
            java.security.spec.X509EncodedKeySpec(java.util.Base64.getDecoder().decode(ChaveLicenca.PUBLICA)),
        ) as java.security.interfaces.ECPublicKey
        assertEquals(256, chave.params.order.bitLength())
    }
}
