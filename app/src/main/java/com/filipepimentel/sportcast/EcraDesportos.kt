package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Menu para escolher o desporto: um cartão com a foto de cada um e o nome em baixo. */
class EcraDesportos(
    private val atividade: Activity,
    private val atual: Desporto,
    private val escolher: (Desporto) -> Unit,
    private val aoFechar: () -> Unit,
) {
    companion object {
        /** A imagem redonda pequena, para o botão do ecrã principal. */
        fun icone(d: Desporto) = when (d) {
            Desporto.FUTEBOL -> R.drawable.icone_desporto_futebol
            Desporto.BASQUETEBOL -> R.drawable.icone_desporto_basquetebol
            Desporto.TENIS -> R.drawable.icone_desporto_tenis
            Desporto.VOLEIBOL -> R.drawable.icone_desporto_voleibol
            Desporto.ANDEBOL -> R.drawable.icone_desporto_andebol
            Desporto.HOQUEI_PATINS -> R.drawable.icone_desporto_hoquei
            Desporto.TREINO -> R.drawable.icone_desporto_treino
        }

        fun foto(d: Desporto) = when (d) {
            Desporto.FUTEBOL -> R.drawable.desporto_futebol
            Desporto.BASQUETEBOL -> R.drawable.desporto_basquetebol
            Desporto.TENIS -> R.drawable.desporto_tenis
            Desporto.VOLEIBOL -> R.drawable.desporto_voleibol
            Desporto.ANDEBOL -> R.drawable.desporto_andebol
            Desporto.HOQUEI_PATINS -> R.drawable.desporto_hoquei
            Desporto.TREINO -> R.drawable.desporto_treino
        }
    }

    fun mostrar() {
        val contexto = atividade.temaDeJanela()
        val aoAlto = atividade.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        val colunas = if (aoAlto) 2 else 3
        val pagina = LinearLayout(contexto).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(contexto.dp(10), contexto.dp(6), contexto.dp(10), contexto.dp(6))
        }
        var janela: AlertDialog? = null
        for (grupo in Desporto.MENU.chunked(colunas)) {
            val linha = LinearLayout(contexto)
            for (i in 0 until colunas) {
                val d = grupo.getOrNull(i)
                if (d == null) {
                    linha.addView(FrameLayout(contexto), LinearLayout.LayoutParams(0, 1, 1f))
                    continue
                }
                linha.addView(cartao(contexto, d) { janela?.dismiss(); escolher(d) },
                    LinearLayout.LayoutParams(0, contexto.dp(if (aoAlto) 120 else 128), 1f).apply {
                        setMargins(contexto.dp(4), contexto.dp(4), contexto.dp(4), contexto.dp(4))
                    })
            }
            pagina.addView(linha, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        janela = AlertDialog.Builder(contexto)
            .setTitle("Escolha o desporto")
            .setView(ScrollView(contexto).apply { addView(pagina) })
            .setNegativeButton("Cancelar", null)
            .setOnDismissListener { aoFechar() }
            .mostrarEcraTodo()
    }

    private fun cartao(contexto: android.content.Context, d: Desporto, aoTocar: () -> Unit): FrameLayout {
        val emUso = d == atual
        return FrameLayout(contexto).apply {
            tag = "desporto-${d.name}"
            isClickable = true
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = GradientDrawable().apply {
                setColor(0xFF0A0E1A.toInt())
                cornerRadius = contexto.dp(16).toFloat()
            }
            setOnClickListener { aoTocar() }
            addView(ImageView(contexto).apply {
                setImageResource(foto(d))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(android.view.View(contexto).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x00050810, 0xEB050810.toInt()),
                )
            }, FrameLayout.LayoutParams(MATCH_PARENT, contexto.dp(56), Gravity.BOTTOM))
            addView(TextView(contexto).apply {
                text = d.titulo.uppercase()
                typeface = resources.getFont(R.font.anton)
                // Mesmo estilo inclinado do nome SportCast
                paint.textSkewX = -0.2f
                letterSpacing = 0.04f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
                setSingleLine()
                setAutoSizeTextTypeUniformWithConfiguration(10, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                setPadding(contexto.dp(6), 0, contexto.dp(6), contexto.dp(6))
            }, FrameLayout.LayoutParams(MATCH_PARENT, contexto.dp(34), Gravity.BOTTOM))
            if (emUso) {
                addView(TextView(contexto).apply {
                    text = "EM USO"
                    textSize = 9.5f
                    setTextColor(0xFF1A0D00.toInt())
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setPadding(contexto.dp(7), contexto.dp(3), contexto.dp(7), contexto.dp(3))
                    background = GradientDrawable().apply {
                        setColor(ACENTO)
                        cornerRadius = contexto.dp(8).toFloat()
                    }
                }, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                    setMargins(0, contexto.dp(7), contexto.dp(7), 0)
                })
                foreground = GradientDrawable().apply {
                    setColor(0x00000000)
                    setStroke(contexto.dp(2), ACENTO)
                    cornerRadius = contexto.dp(16).toFloat()
                }
            }
        }
    }
}
