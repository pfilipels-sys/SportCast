package com.filipepimentel.sportcast.comum

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64

/**
 * Códigos de ativação da SportCast: uma assinatura (ECDSA P-256) do identificador do telemóvel.
 * A SportCast só leva a chave pública; a chave privada fica no gerador de códigos, com quem vende.
 * Este ficheiro é partilhado pela SportCast e pelo gerador.
 */
object CodigoLicenca {
    private const val ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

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

    /** Chave privada (PKCS8) e pública (X.509), em base64. */
    fun novoPar(): Pair<String, String> {
        val gerador = KeyPairGenerator.getInstance("EC")
        gerador.initialize(ECGenParameterSpec("secp256r1"))
        val par = gerador.generateKeyPair()
        val b64 = Base64.getEncoder()
        return b64.encodeToString(par.private.encoded) to b64.encodeToString(par.public.encoded)
    }

    /** Uma duração à venda. */
    class OpcaoPlano(val meses: Int, val nome: String, val euros: Int) {
        val preco get() = "$euros €"
    }

    val PLANOS = listOf(OpcaoPlano(1, "1 mês", 10), OpcaoPlano(6, "6 meses", 50), OpcaoPlano(12, "12 meses", 100))

    /** O que o código diz: durante quantos meses e a partir de que dia (o da emissão). */
    class Plano(val meses: Int, val emissao: LocalDate) {
        /** Último dia em que a licença está válida. */
        val ultimoDia: LocalDate get() = emissao.plusMonths(meses.toLong())
        fun fim(zona: ZoneId = ZoneId.systemDefault()): Long =
            ultimoDia.plusDays(1).atStartOfDay(zona).toInstant().toEpochMilli()
        val nome get() = PLANOS.firstOrNull { it.meses == meses }?.nome ?: "$meses meses"
    }

    private val FORMATO = DateTimeFormatter.BASIC_ISO_DATE
    private val CODIGO = Regex("^SC2-(\\d{1,2})-(\\d{8})-([A-Za-z0-9_-]+)$")

    private fun mensagem(id: String, meses: Int, dia: String) = "SC2|${normalizar(id)}|$meses|$dia".toByteArray()

    /** Cópia de segurança das duas chaves num só texto; [lerCopia] faz o contrário. */
    fun copia(privada: String, publica: String) = "SCK1:$privada:$publica"

    fun lerCopia(texto: String): Pair<String, String>? {
        val partes = texto.trim().split(":")
        if (partes.size != 3 || partes[0] != "SCK1") return null
        // Só aceita se a chave privada assinar de forma que a pública confirme
        return runCatching {
            val teste = assinar(partes[1], "AAAA-AAAA", 1, LocalDate.of(2026, 1, 1))
            if (ler(partes[2], "AAAA-AAAA", teste) != null) partes[1] to partes[2] else null
        }.getOrNull()
    }

    fun assinar(privada: String, id: String, meses: Int, emissao: LocalDate): String {
        require(PLANOS.any { it.meses == meses })
        val dia = emissao.format(FORMATO)
        val chave = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(privada.trim())))
        val assinatura = Signature.getInstance("SHA256withECDSA")
        assinatura.initSign(chave)
        assinatura.update(mensagem(id, meses, dia))
        return "SC2-$meses-$dia-" + Base64.getUrlEncoder().withoutPadding().encodeToString(assinatura.sign())
    }

    /** O plano do código, ou null se não for válido para este identificador. */
    fun ler(publica: String, id: String, codigo: String): Plano? = runCatching {
        val partes = CODIGO.matchEntire(codigo.filter { !it.isWhitespace() }) ?: return null
        val meses = partes.groupValues[1].toInt()
        val dia = partes.groupValues[2]
        if (!idValido(id) || PLANOS.none { it.meses == meses }) return null
        val chave = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publica)))
        val assinatura = Signature.getInstance("SHA256withECDSA")
        assinatura.initVerify(chave)
        assinatura.update(mensagem(id, meses, dia))
        if (!assinatura.verify(Base64.getUrlDecoder().decode(partes.groupValues[3]))) return null
        Plano(meses, LocalDate.parse(dia, FORMATO))
    }.getOrNull()
}
