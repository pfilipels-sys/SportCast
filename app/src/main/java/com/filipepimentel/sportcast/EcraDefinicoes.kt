package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Janela "Definições": atalhos e as famílias de opções, que só abrem quando se toca nelas. */
class EcraDefinicoes(
    private val atividade: Activity,
    private val comandoLigado: Boolean,
    private val equipas: () -> Unit,
    private val comando: () -> Unit,
    private val abrir: (Familia) -> Unit,
    private val aoFechar: () -> Unit,
) {
    private fun imagemDe(f: Familia) = when (f) {
        Familia.JOGO -> R.drawable.menu_jogo
        Familia.MARCADOR -> R.drawable.menu_marcador
        Familia.VIDEO -> R.drawable.menu_video
        Familia.ACESSO -> R.drawable.menu_acesso
        Familia.APLICACAO -> R.drawable.menu_aplicacao
    }

    fun mostrar() {
        val contexto = atividade.temaDeJanela()
        val pagina = LinearLayout(contexto).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(contexto.dp(14), contexto.dp(8), contexto.dp(14), contexto.dp(8))
        }
        var janela: AlertDialog? = null

        fun secao(texto: String) = pagina.addView(TextView(contexto).apply {
            text = texto
            setTextColor(0xFF94A3B8.toInt())
            textSize = 12f
            setPadding(contexto.dp(4), contexto.dp(12), 0, contexto.dp(4))
        })

        fun linha(marca: String, icone: Int, titulo: String, resumo: String, destaque: Boolean = false, acao: () -> Unit) {
            val l = LinearLayout(contexto).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                tag = marca
                isClickable = true
                setPadding(contexto.dp(14), contexto.dp(12), contexto.dp(14), contexto.dp(12))
                pintar(if (destaque) 0xFF14532D.toInt() else SUPERFICIE2, 16)
                setOnClickListener {
                    janela?.dismiss()
                    acao()
                }
            }
            l.addView(
                android.widget.ImageView(contexto).apply {
                    setImageResource(icone)
                    scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(0xFF0A0D14.toInt())
                        cornerRadius = contexto.dp(12).toFloat()
                    }
                },
                LinearLayout.LayoutParams(contexto.dp(52), contexto.dp(52)).apply { setMargins(0, 0, contexto.dp(12), 0) },
            )
            val textos = LinearLayout(contexto).apply { orientation = LinearLayout.VERTICAL }
            textos.addView(TextView(contexto).apply { text = titulo; setTextColor(0xFFFFFFFF.toInt()); textSize = 16f })
            textos.addView(TextView(contexto).apply { text = resumo; setTextColor(0xFF94A3B8.toInt()); textSize = 12f })
            l.addView(textos, LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            l.addView(TextView(contexto).apply { text = "›"; setTextColor(0xFF94A3B8.toInt()); textSize = 22f })
            pagina.addView(l, LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { setMargins(0, contexto.dp(4), 0, contexto.dp(4)) })
        }

        secao("ATALHOS")
        linha("menu-equipas", R.drawable.menu_equipas, "Equipas e jogadores", "Criar e escolher equipas") { equipas() }
        linha(
            "menu-comando", R.drawable.menu_comando, "Comando noutro telemóvel",
            if (comandoLigado) "Ligado" else "Controlar o jogo à distância", comandoLigado,
        ) { comando() }
        secao("OPÇÕES")
        for (f in Familia.entries) linha("menu-${f.name}", imagemDe(f), f.titulo, f.resumo) { abrir(f) }

        janela = AlertDialog.Builder(contexto)
            .setTitle("⚙ Definições")
            .setView(ScrollView(contexto).apply { addView(pagina) })
            .setNegativeButton("Fechar", null)
            .setOnDismissListener { aoFechar() }
            .mostrarFolha()
    }
}
