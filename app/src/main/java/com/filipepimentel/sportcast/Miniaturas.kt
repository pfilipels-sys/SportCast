package com.filipepimentel.sportcast

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Pequeno desenho de um tema (do marcador ou do rodapé) para escolher à vista. */
private class Miniatura(contexto: Context, private val rodape: Boolean, private val indice: Int) : View(contexto) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    private fun caixa(c: Canvas, x: Float, y: Float, w: Float, h: Float, cor: Int, raio: Float) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = cor
        r.set(x, y, x + w, y + h); c.drawRoundRect(r, raio, raio, p)
    }

    private fun texto(c: Canvas, t: String, cx: Float, cy: Float, tam: Float, cor: Int) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = cor; p.textSize = tam
        p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
        c.drawText(t, cx, cy - (p.ascent() + p.descent()) / 2, p)
        p.isFakeBoldText = false
    }

    private fun contorno(c: Canvas, w: Float, h: Float, raio: Float, neon: Boolean) {
        p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(2).toFloat()
        if (neon) {
            p.shader = LinearGradient(0f, 0f, w, h, intArrayOf(Color.rgb(255, 154, 31), Color.rgb(255, 79, 160), Color.rgb(106, 92, 255)), null, Shader.TileMode.CLAMP)
        } else {
            p.shader = null; p.color = Color.argb(170, 255, 255, 255)
        }
        r.set(p.strokeWidth, p.strokeWidth, w - p.strokeWidth, h - p.strokeWidth)
        c.drawRoundRect(r, raio, raio, p)
        p.shader = null; p.style = Paint.Style.FILL
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        // Fundo que imita a imagem da câmara
        p.shader = LinearGradient(0f, 0f, w, h, Color.rgb(107, 74, 58), Color.rgb(58, 70, 80), Shader.TileMode.CLAMP)
        r.set(0f, 0f, w, h); c.drawRoundRect(r, context.dp(8).toFloat(), context.dp(8).toFloat(), p)
        p.shader = null
        val t = TemaMarcador.de(indice)
        val bw = w * 0.86f; val bh = h * 0.46f
        val x = (w - bw) / 2; val y = (h - bh) / 2
        val ts = bh * 0.38f
        if (rodape) {
            if (indice == 0) {
                caixa(c, x, y, bw, bh, Color.argb(235, 10, 13, 20), bh / 2)
                c.save(); c.translate(x - (w - bw) / 2, y); contorno(c, w, bh, bh / 2, true); c.restore()
            }
            caixa(c, x + bh * 0.2f, y + bh * 0.2f, bh * 0.6f, bh * 0.6f, Color.rgb(250, 204, 21), bh)
            texto(c, "Patrocinador", x + bw * 0.58f, y + bh / 2, ts, Color.WHITE)
            return
        }
        when (t.estilo) {
            TemaMarcador.ESTILO_NEON -> {
                caixa(c, x, y, bw, bh, Color.argb(235, 10, 13, 20), bh * 0.3f)
                c.save(); c.translate(x - (w - bw) / 2, y); contorno(c, w, bh, bh * 0.3f, true); c.restore()
            }
            TemaMarcador.ESTILO_PILULAS -> {
                caixa(c, x, y, bw * 0.38f, bh, Color.argb(235, 11, 16, 32), bh / 2)
                caixa(c, x + bw * 0.4f, y, bw * 0.2f, bh, Color.rgb(250, 204, 21), bh / 2)
                caixa(c, x + bw * 0.62f, y, bw * 0.38f, bh, Color.argb(235, 11, 16, 32), bh / 2)
            }
            TemaMarcador.ESTILO_TELEVISAO -> {
                caixa(c, x, y, bw, bh, Color.WHITE, bh * 0.15f)
                caixa(c, x + bw * 0.4f, y, bw * 0.2f, bh, Color.rgb(220, 38, 38), 0f)
            }
            TemaMarcador.ESTILO_VIDRO -> {
                caixa(c, x, y, bw, bh, Color.argb(70, 255, 255, 255), bh * 0.3f)
                c.save(); c.translate(x - (w - bw) / 2, y); contorno(c, w, bh, bh * 0.3f, false); c.restore()
            }
            TemaMarcador.ESTILO_EMPILHADO -> {
                caixa(c, x + bw * 0.2f, y - bh * 0.2f, bw * 0.6f, bh * 1.4f, Color.argb(235, 15, 23, 42), bh * 0.2f)
                caixa(c, x + bw * 0.2f, y - bh * 0.2f, bw * 0.6f, bh * 0.45f, t.centro, bh * 0.15f)
            }
            else -> {
                caixa(c, x, y, bw, bh, t.caixa, bh / 2)
                caixa(c, x + bw * 0.38f, y, bw * 0.24f, bh, t.centro, 0f)
                caixa(c, x, y, bw * 0.38f, bh, t.principal, bh / 2)
                caixa(c, x + bw * 0.62f, y, bw * 0.38f, bh, t.secundaria, bh / 2)
            }
        }
        if (t.estilo != TemaMarcador.ESTILO_EMPILHADO) {
            texto(c, "0", x + bw * 0.22f, y + bh / 2, ts, if (t.estilo == TemaMarcador.ESTILO_TELEVISAO) Color.BLACK else Color.WHITE)
            texto(c, "0", x + bw * 0.78f, y + bh / 2, ts, if (t.estilo == TemaMarcador.ESTILO_TELEVISAO) Color.BLACK else Color.WHITE)
            texto(c, "1ª", x + bw * 0.5f, y + bh / 2, ts, if (t.estilo == TemaMarcador.ESTILO_TELEVISAO) Color.WHITE else t.parte)
        } else {
            texto(c, "00:00", x + bw * 0.5f, y + bh * 0.02f, ts * 0.8f, t.parte)
            texto(c, "0 - 0", x + bw * 0.5f, y + bh * 0.72f, ts, Color.WHITE)
        }
    }
}

/**
 * Grelha de miniaturas selecionáveis. Cada mosaico tem a etiqueta "$marca-$valor" (para toque e testes).
 * Devolve a função que dá o valor escolhido.
 */
fun Context.grelhaDeTemas(
    pai: LinearLayout, marca: String, itens: List<Pair<String, String>>, atual: String,
    rodape: Boolean, ativo: Boolean = true,
): () -> String {
    var escolhido = atual
    val grelha = GridLayout(this).apply { columnCount = 2 }
    val mosaicos = mutableListOf<Pair<String, LinearLayout>>()
    fun pintarTodos() {
        for ((valor, m) in mosaicos) {
            val sel = valor == escolhido
            m.background = GradientDrawable().apply {
                setColor(SUPERFICIE2)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(2), if (sel) 0xFFFF9A1F.toInt() else 0xFF334155.toInt())
            }
            m.alpha = if (ativo) 1f else 0.5f
        }
    }
    itens.forEachIndexed { i, (valor, nome) ->
        val m = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            tag = "$marca-$valor"
            isEnabled = ativo
            isClickable = ativo
            addView(Miniatura(this@grelhaDeTemas, rodape, if (rodape) i else valor.toIntOrNull() ?: i),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64)))
            addView(TextView(this@grelhaDeTemas).apply {
                text = nome; textSize = 12f; gravity = Gravity.CENTER
                setTextColor(0xFFE2E8F0.toInt())
                setPadding(0, dp(6), 0, 0)
            })
            setOnClickListener { escolhido = valor; pintarTodos() }
        }
        mosaicos.add(valor to m)
        grelha.addView(m, GridLayout.LayoutParams(
            GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f),
        ).apply { width = 0; setMargins(dp(4), dp(4), dp(4), dp(4)) })
    }
    pintarTodos()
    pai.addView(grelha)
    return { escolhido }
}
