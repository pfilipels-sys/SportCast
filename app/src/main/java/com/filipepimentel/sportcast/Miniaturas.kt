package com.filipepimentel.sportcast

import android.content.Context
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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

/** Que opção de aparência uma prévia desenha. */
enum class TipoDePrevia { MODO, BOTOES, ICONES, GOLO, FONTE, TAMANHO, ANIMACAO }

/** Pequeno desenho de como fica uma opção de aparência. */
private class PreviaOpcao(contexto: Context, private val tipo: TipoDePrevia, private val indice: Int) : View(contexto) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    private val laranja = Color.rgb(255, 122, 26)

    /** Tempo da animação da prévia, de 0 a 1, a repetir de 2,4 em 2,4 segundos. */
    private var t = 0.55f
    private var aAnimar = false
    private val passo = object : Runnable {
        override fun run() {
            if (!aAnimar) return
            t = (android.os.SystemClock.uptimeMillis() % 2400L) / 2400f
            invalidate()
            postOnAnimation(this)
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Com as animações do sistema desligadas (acessibilidade, testes) a prévia fica parada
        aAnimar = android.animation.ValueAnimator.areAnimatorsEnabled()
        if (aAnimar) postOnAnimation(passo)
    }
    override fun onDetachedFromWindow() { aAnimar = false; removeCallbacks(passo); super.onDetachedFromWindow() }
    private fun onda(fase: Float = 0f) = Math.sin((t + fase) * 2.0 * Math.PI).toFloat()
    private fun salto(x: Float): Float { val k = x - 1f; return k * k * (2.70158f * k + 1.70158f) + 1f }

    private fun caixa(c: Canvas, x: Float, y: Float, w: Float, h: Float, cor: Int, raio: Float) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = cor
        r.set(x, y, x + w, y + h); c.drawRoundRect(r, raio, raio, p)
    }

    private fun linhaFina(c: Canvas, x: Float, y: Float, w: Float, h: Float, cor: Int, raio: Float, largura: Float = context.dp(2).toFloat()) {
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = largura; p.color = cor
        r.set(x + largura / 2, y + largura / 2, x + w - largura / 2, y + h - largura / 2); c.drawRoundRect(r, raio, raio, p)
        p.style = Paint.Style.FILL
    }

    private fun texto(c: Canvas, t: String, cx: Float, cy: Float, tam: Float, cor: Int) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = cor; p.textSize = tam
        p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
        c.drawText(t, cx, cy - (p.ascent() + p.descent()) / 2, p)
        p.isFakeBoldText = false
    }

    private fun circulo(c: Canvas, cx: Float, cy: Float, raio: Float, cor: Int) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = cor
        c.drawCircle(cx, cy, raio, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = raio * 0.14f; p.color = Color.WHITE
        c.drawCircle(cx, cy, raio, p)
        p.style = Paint.Style.FILL
    }

    private fun botaoDe(c: Canvas, x: Float, y: Float, w: Float, h: Float, estilo: Int, rotulo: String, tam: Float, textoEscuro: Boolean = false) {
        val raio = h * 0.32f
        when (estilo) {
            0 -> {
                caixa(c, x, y, w, h, Color.rgb(10, 8, 18), raio)
                p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(2).toFloat()
                p.shader = LinearGradient(x, y, x + w, y + h, intArrayOf(Color.rgb(255, 154, 31), Color.rgb(255, 79, 160), Color.rgb(106, 92, 255)), null, Shader.TileMode.CLAMP)
                r.set(x, y, x + w, y + h); c.drawRoundRect(r, raio, raio, p)
                p.shader = null; p.style = Paint.Style.FILL
            }
            1 -> caixa(c, x, y, w, h, laranja, raio)
            2 -> { caixa(c, x, y, w, h, Color.argb(70, 255, 255, 255), raio); linhaFina(c, x, y, w, h, Color.argb(130, 255, 255, 255), raio, context.dp(1).toFloat()) }
            else -> linhaFina(c, x, y, w, h, Color.WHITE, raio)
        }
        texto(c, rotulo, x + w / 2, y + h / 2, tam, if (estilo == 1 || textoEscuro) Color.rgb(26, 13, 0) else Color.WHITE)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val raioFundo = context.dp(8).toFloat()
        when (tipo) {
            TipoDePrevia.MODO -> {
                val escuro = Color.rgb(10, 16, 32); val claro = Color.rgb(241, 245, 249)
                caixa(c, 0f, 0f, w, h, if (indice == 1) claro else escuro, raioFundo)
                if (indice == 2) {
                    c.save(); c.clipRect(w * (0.5f + 0.4f * onda()), 0f, w, h); caixa(c, 0f, 0f, w, h, claro, raioFundo); c.restore()
                }
                val f = 1f + 0.12f * onda()
                caixa(c, w / 2 - w * 0.2f * f, h / 2 - h * 0.18f * f, w * 0.4f * f, h * 0.36f * f, laranja, h * 0.12f)
            }
            TipoDePrevia.BOTOES -> {
                if (indice == 2) {
                    p.shader = LinearGradient(0f, 0f, w, h, Color.rgb(107, 74, 58), Color.rgb(58, 70, 80), Shader.TileMode.CLAMP)
                    r.set(0f, 0f, w, h); c.drawRoundRect(r, raioFundo, raioFundo, p); p.shader = null
                } else caixa(c, 0f, 0f, w, h, Color.rgb(5, 7, 13), raioFundo)
                val carga = if (t in 0.4f..0.6f) 0.9f else 1f
                c.save(); c.scale(carga, carga, w / 2, h / 2)
                botaoDe(c, w * 0.2f, h * 0.28f, w * 0.6f, h * 0.44f, indice, "GOLO", h * 0.2f)
                c.restore()
            }
            TipoDePrevia.ICONES -> {
                caixa(c, 0f, 0f, w, h, Color.rgb(5, 7, 13), raioFundo)
                if (indice == 6) {
                    val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
                    val b = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.foto_real_futebol, o)
                    if (b != null) {
                        val m = android.graphics.Matrix()
                        val k = maxOf(w / b.width, h / b.height)
                        m.setScale(k, k); m.postTranslate((w - b.width * k) / 2, (h - b.height * k) / 2)
                        val sh = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); sh.setLocalMatrix(m)
                        p.shader = sh; r.set(0f, 0f, w, h); c.drawRoundRect(r, raioFundo, raioFundo, p); p.shader = null
                    }
                    return
                }
                if (indice == 5) {
                    texto(c, "⚽", w / 2, h / 2, h * 0.62f * (1f + 0.1f * onda()), Color.WHITE)
                    return
                }
                val lado = h * 0.5f; val y = (h - lado) / 2
                val xs = floatArrayOf(w * 0.5f - lado * 1.15f, w * 0.5f + lado * 0.15f)
                val simbolos = arrayOf("⚽", "🎾")
                for (k in 0..1) {
                    val x = xs[k]; val raio = lado * 0.3f
                    val sc = 1f + 0.12f * onda(k * 0.5f)
                    c.save(); c.scale(sc, sc, x + lado / 2, y + lado / 2)
                    when (indice) {
                        0 -> caixa(c, x, y, lado, lado, Color.rgb(43, 58, 107), raio)
                        1 -> linhaFina(c, x, y, lado, lado, Color.WHITE, raio, context.dp(1).toFloat() * 1.5f)
                        2 -> caixa(c, x, y, lado, lado, if (k == 0) laranja else Color.rgb(37, 99, 235), raio)
                        3 -> {
                            p.shader = LinearGradient(x, y, x + lado, y + lado,
                                if (k == 0) Color.rgb(255, 176, 32) else Color.rgb(56, 189, 248),
                                if (k == 0) Color.rgb(255, 61, 113) else Color.rgb(99, 102, 241), Shader.TileMode.CLAMP)
                            r.set(x, y, x + lado, y + lado); c.drawRoundRect(r, raio, raio, p); p.shader = null
                        }
                        else -> {
                            val cor = if (k == 0) laranja else Color.rgb(56, 189, 248)
                            linhaFina(c, x - 1f, y - 1f, lado + 2f, lado + 2f, Color.argb(90, Color.red(cor), Color.green(cor), Color.blue(cor)), raio, context.dp(4).toFloat())
                            linhaFina(c, x, y, lado, lado, cor, raio, context.dp(2).toFloat())
                        }
                    }
                    texto(c, simbolos[k], x + lado / 2, y + lado / 2, lado * 0.6f, Color.WHITE)
                    c.restore()
                }
            }
            TipoDePrevia.ANIMACAO -> {
                caixa(c, 0f, 0f, w, h, Color.rgb(20, 60, 35), raioFundo)
                val lado = h * 0.34f; val cx0 = w * 0.2f; val cy = h * 0.68f
                val saida = ((t - 0.85f) / 0.15f).coerceIn(0f, 1f)
                var sx = 1f; var x = cx0
                when (indice) {
                    1 -> sx = salto((t / 0.2f).coerceAtMost(1f)) * (1f - saida * 0.6f)
                    2 -> {
                        val e = (t / 0.3f).coerceAtMost(1f)
                        sx = (if (e >= 1f) 1f else (e * e * (3f - 2f * e)) * 1.1f) * (1f - saida * 0.5f)
                        for (atraso in floatArrayOf(0f, 0.18f)) {
                            val q = (t - atraso) / 0.35f
                            if (q in 0f..1f) {
                                p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(1).toFloat()
                                p.color = Color.argb(((1f - q) * 200).toInt(), 255, 255, 255)
                                c.drawCircle(cx0, cy, lado / 2 + q * lado * 0.7f, p); p.style = Paint.Style.FILL
                            }
                        }
                    }
                    3 -> {
                        val q = (t / 0.3f).coerceAtMost(1f); val e = salto(q)
                        x = -lado + (cx0 + lado) * e
                        sx = if (q < 1f) Math.abs(Math.cos(e * Math.PI * 2.0)).toFloat() else 1f
                    }
                }
                val ww = lado * sx; val hh = if (indice == 3) lado else lado * sx
                if (ww > 1f && hh > 1f) {
                    p.shader = null; p.style = Paint.Style.FILL
                    p.color = Color.argb(((1f - (if (indice == 0) 0f else saida)) * 255).toInt(), 255, 122, 26)
                    c.drawOval(x - ww / 2, cy - hh / 2, x + ww / 2, cy + hh / 2, p)
                }
            }
            TipoDePrevia.FONTE, TipoDePrevia.TAMANHO -> {
                caixa(c, 0f, 0f, w, h, Color.rgb(5, 7, 13), raioFundo)
                val tam = (if (tipo == TipoDePrevia.FONTE) h * 0.62f else h * (0.34f + 0.11f * indice)) * (1f + 0.08f * onda())
                p.typeface = if (tipo == TipoDePrevia.FONTE) Letra.tipoDe(context, indice) ?: Typeface.DEFAULT else Typeface.DEFAULT
                texto(c, "Aa", w / 2, h / 2, tam, Color.WHITE)
                p.typeface = null
            }
            TipoDePrevia.GOLO -> {
                caixa(c, 0f, 0f, w, h, Color.rgb(5, 7, 13), raioFundo)
                val verde = Color.rgb(5, 150, 105)
                val bw = w * 0.74f; val bh = h * 0.5f; val x = (w - bw) / 2; val y = (h - bh) / 2
                val toque = if (t in 0.3f..0.45f) 0.93f else 1f
                c.save(); c.scale(toque, toque, w / 2, h / 2)
                caixa(c, x, y, bw, bh, verde, bh * 0.3f)
                val clube = Color.rgb(255, 122, 26)
                when (indice) {
                    0 -> texto(c, "+1 GOLO", w / 2, h / 2, bh * 0.42f, Color.WHITE)
                    1 -> { circulo(c, x + bh * 0.55f, h / 2, bh * 0.3f, clube); texto(c, "+1", x + bw * 0.62f, h / 2, bh * 0.5f, Color.WHITE) }
                    2 -> circulo(c, w / 2, h / 2, bh * 0.36f, clube)
                    else -> { circulo(c, x + bh * 0.55f, h / 2, bh * 0.3f, clube); texto(c, "SCP", x + bw * 0.62f, h / 2, bh * 0.42f, Color.WHITE) }
                }
                c.restore()
                if (t in 0.3f..0.9f) {
                    val q = (t - 0.3f) / 0.6f
                    texto(c, "+1", w * 0.84f, y - bh * 0.05f - q * bh * 0.35f, bh * 0.38f, Color.argb(((1f - q) * 255).toInt(), 255, 255, 255))
                }
            }
        }
    }
}

/**
 * Grelha de escolhas de aparência, cada uma com uma pequena prévia. Cada mosaico tem a etiqueta "$marca-$valor".
 * Devolve a função que dá o valor escolhido.
 */
fun Context.grelhaDePrevias(
    pai: LinearLayout, marca: String, tipo: TipoDePrevia, itens: List<Pair<String, String>>, atual: String, colunas: Int,
): () -> String {
    var escolhido = atual
    val grelha = GridLayout(this).apply { columnCount = colunas }
    val mosaicos = mutableListOf<Pair<String, LinearLayout>>()
    fun pintarTodos() {
        for ((valor, m) in mosaicos) {
            m.background = GradientDrawable().apply {
                setColor(SUPERFICIE2)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(2), if (valor == escolhido) 0xFFFF9A1F.toInt() else 0xFF334155.toInt())
            }
        }
    }
    itens.forEachIndexed { i, (valor, nome) ->
        val m = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            tag = "$marca-$valor"
            isClickable = true
            addView(PreviaOpcao(this@grelhaDePrevias, tipo, valor.toIntOrNull() ?: i),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)))
            addView(TextView(this@grelhaDePrevias).apply {
                text = nome; textSize = 11f; gravity = Gravity.CENTER
                setTextColor(0xFFE2E8F0.toInt())
                setPadding(0, dp(4), 0, 0)
            })
            setOnClickListener { escolhido = valor; pintarTodos() }
        }
        mosaicos.add(valor to m)
        grelha.addView(m, GridLayout.LayoutParams(
            GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f),
        ).apply { width = 0; setMargins(dp(3), dp(3), dp(3), dp(3)) })
    }
    pintarTodos()
    pai.addView(grelha)
    return { escolhido }
}
