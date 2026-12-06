package com.filipepimentel.sportcast.comum

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Códigos de ativação da SportCast: uma assinatura (ECDSA P-256) do identificador do telemóvel.
 * A SportCast só leva a chave pública; a chave privada fica no gerador de códigos, com quem vende.
 * Este ficheiro é partilhado pela SportCast e pelo gerador.
 */
object CodigoLicenca {
    private const val ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val PREFIXO = "SC1-"

    /** O identificador que o comprador envia: 8 letras/números, por exemplo "7K2M-9QX4". */
    fun idDoTelemovel(androidId: String, pacote: String): String {
        val h = MessageDigest.getInstance("SHA-256").digest("SC|$androidId|$pacote".toByteArray())
        var v = 0L
        for (i in 0 until 5) v = (v shl 8) or (h[i].toLong() and 0xFF)
        val texto = StringBuilder()
        for (i in 7 downTo 0) texto.append(ALFABETO[((v shr (i * 5)) and 31).toInt()])
        return texto.substring(0, 4) + "-" + texto.substring(4)
    }

    fun normalizar(id: String) = id.uppercase().filter { it.isLetterOrDigit() }

    fun idValido(id: String) = normalizar(id).let { n -> n.length == 8 && n.all { it in ALFABETO } }

    private fun mensagem(id: String) = ("SC1|" + normalizar(id)).toByteArray()

    /** Chave privada (PKCS8) e pública (X.509), em base64. */
    fun novoPar(): Pair<String, String> {
        val gerador = KeyPairGenerator.getInstance("EC")
        gerador.initialize(ECGenParameterSpec("secp256r1"))
        val par = gerador.generateKeyPair()
        val b64 = Base64.getEncoder()
        return b64.encodeToString(par.private.encoded) to b64.encodeToString(par.public.encoded)
    }

    /** Cópia de segurança das duas chaves num só texto; [lerCopia] faz o contrário. */
    fun copia(privada: String, publica: String) = "SCK1:$privada:$publica"

    fun lerCopia(texto: String): Pair<String, String>? {
        val partes = texto.trim().split(":")
        if (partes.size != 3 || partes[0] != "SCK1") return null
        // Só aceita se a chave privada assinar de forma que a pública confirme
        return runCatching {
            val teste = assinar(partes[1], "AAAA-AAAA")
            if (verificar(partes[2], "AAAA-AAAA", teste)) partes[1] to partes[2] else null
        }.getOrNull()
    }

    fun assinar(privada: String, id: String): String {
        val chave = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(privada.trim())))
        val assinatura = Signature.getInstance("SHA256withECDSA")
        assinatura.initSign(chave)
        assinatura.update(mensagem(id))
        return PREFIXO + Base64.getUrlEncoder().withoutPadding().encodeToString(assinatura.sign())
    }

    fun verificar(publica: String, id: String, codigo: String): Boolean = runCatching {
        val limpo = codigo.filter { !it.isWhitespace() }
        if (!limpo.startsWith(PREFIXO) || !idValido(id)) return false
        val chave = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publica)))
        val assinatura = Signature.getInstance("SHA256withECDSA")
        assinatura.initVerify(chave)
        assinatura.update(mensagem(id))
        assinatura.verify(Base64.getUrlDecoder().decode(limpo.removePrefix(PREFIXO)))
    }.getOrDefault(false)
}
