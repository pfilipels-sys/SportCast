package com.filipepimentel.sportcast

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/** Tipo e tamanho das letras das janelas e menus (o placar no vídeo mantém a sua letra). */
object Letra {
    /** Nome mostrado e recurso de cada tipo; o primeiro é a letra do Android, sem alterar nada. */
    val tipos: List<Pair<String, Int?>> = listOf(
        "Padrão" to null,
        "Inter" to R.font.inter,
        "DM Sans" to R.font.dmsans,
        "Poppins" to R.font.poppins,
        "Montserrat" to R.font.montserrat,
        "Fira Sans" to R.font.firasans,
        "Condensada" to R.font.estreita,
        "Desportiva" to R.font.anton,
        "Impacto" to R.font.archivoblack,
        "Clássica" to R.font.lora,
        "Técnica" to R.font.dejavumono,
    )

    val tamanhos = listOf("Pequeno", "Normal", "Grande", "Muito grande")
    private val escalas = floatArrayOf(0.85f, 1f, 1.2f, 1.4f)

    var tipo = 0
    var lista = 1
    var dentro = 1

    private val guardadas = HashMap<Int, Typeface?>()

    val ativa get() = tipo != 0 || lista != 1 || dentro != 1

    fun tipoDe(c: Context, indice: Int): Typeface? {
        val recurso = tipos.getOrNull(indice)?.second ?: return null
        return guardadas.getOrPut(recurso) { runCatching { c.resources.getFont(recurso) }.getOrNull() }
    }

    fun escala(indice: Int) = escalas.getOrElse(indice) { 1f }

    /** Aplica o tipo e o tamanho a todos os textos ainda não tratados; cada texto só é tratado uma vez. */
    fun aplicar(raiz: View, naLista: Boolean = false) {
        if (!ativa) return
        val lista = naLista || raiz.getTag(R.id.letra_lista) == true
        if (raiz is TextView && raiz.getTag(R.id.letra_base) == null) {
            val base = raiz.textSize
            raiz.setTag(R.id.letra_base, base)
            tipoDe(raiz.context, tipo)?.let { raiz.setTypeface(it, raiz.typeface?.style ?: Typeface.NORMAL) }
            val e = escala(if (lista) Letra.lista else dentro)
            if (e != 1f) raiz.setTextSize(TypedValue.COMPLEX_UNIT_PX, base * e)
        }
        if (raiz is ViewGroup) for (i in 0 until raiz.childCount) aplicar(raiz.getChildAt(i), lista)
    }

    /** Aplica agora e a tudo o que a janela for acrescentando depois. */
    fun seguir(raiz: View) {
        if (!ativa) return
        aplicar(raiz)
        runCatching {
            raiz.viewTreeObserver.addOnGlobalLayoutListener { aplicar(raiz) }
        }
    }
}
