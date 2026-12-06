package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Apresentação de três passos, mostrada no primeiro arranque (e em Definições › Aplicação). */
class Tutorial(private val atividade: Activity, private val aoFechar: () -> Unit) {
    companion object {
        private const val FICHEIRO = "app"
        private const val CHAVE = "tutorial-visto"

        fun jaVisto(c: Context) = c.getSharedPreferences(FICHEIRO, Context.MODE_PRIVATE).getBoolean(CHAVE, false)

        fun marcarVisto(c: Context) {
            c.getSharedPreferences(FICHEIRO, Context.MODE_PRIVATE).edit().putBoolean(CHAVE, true).apply()
        }

        private val PASSOS = listOf(
            Triple("⚽", "Escolha o desporto", "Toque no nome do desporto, em cima, para mudar. O ecrã e o marcador adaptam-se às regras de cada um."),
            Triple("🎥", "Marque e grave", "Marque golos e pontos nos botões grandes. O marcador entra na gravação e os destaques ficam guardados."),
            Triple("⚙", "Tudo em Definições", "No ⚙ encontra as equipas, o comando noutro telemóvel e todas as opções, organizadas por temas."),
        )
    }

    private val contexto = atividade.temaDeJanela()
    private var passo = 0
    private var janela: AlertDialog? = null
    private val conteudo = LinearLayout(contexto).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(contexto.dp(24), contexto.dp(16), contexto.dp(24), contexto.dp(8))
        tag = "tutorial"
    }

    fun mostrar() {
        desenhar()
        janela = AlertDialog.Builder(contexto)
            .setView(conteudo)
            .setCancelable(false)
            .setOnDismissListener {
                marcarVisto(atividade)
                aoFechar()
            }
            .create()
            .also { it.mostrarFolha() }
    }

    private fun desenhar() {
        conteudo.removeAllViews()
        val (icone, titulo, texto) = PASSOS[passo]
        conteudo.addView(TextView(contexto).apply { text = icone; textSize = 48f; gravity = Gravity.CENTER })
        conteudo.addView(TextView(contexto).apply {
            text = titulo
            textSize = 20f
            setTextColor(0xFFF4F6FB.toInt())
            gravity = Gravity.CENTER
            setPadding(0, contexto.dp(8), 0, contexto.dp(6))
        })
        conteudo.addView(TextView(contexto).apply {
            text = texto
            textSize = 14f
            setTextColor(TEXTO_SUAVE)
            gravity = Gravity.CENTER
        })
        conteudo.addView(TextView(contexto).apply {
            text = PASSOS.indices.joinToString("  ") { if (it == passo) "●" else "○" }
            setTextColor(ACENTO)
            gravity = Gravity.CENTER
            setPadding(0, contexto.dp(14), 0, contexto.dp(6))
        })
        val ultimo = passo == PASSOS.lastIndex
        conteudo.addView(
            contexto.linha(
                contexto.botao("Saltar", "tutorial-saltar") { janela?.dismiss() },
                contexto.botao(if (ultimo) "Começar" else "Seguinte", "tutorial-seguinte", ACENTO) {
                    if (ultimo) janela?.dismiss() else { passo++; desenhar() }
                },
            ).apply { gravity = Gravity.CENTER },
        )
    }
}
