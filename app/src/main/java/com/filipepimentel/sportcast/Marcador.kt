package com.filipepimentel.sportcast

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Desenha o marcador numa imagem com [largura] x [altura] pontos, já na posição direita. */
/** Cores do marcador gravado: Clássico, TV e Minimalista. */
class TemaMarcador(
    val caixa: Int, val principal: Int, val secundaria: Int, val centro: Int, val parte: Int, val relogio: Int,
    /** 0 = barra clássica; ver as constantes ESTILO_* para os desenhos novos. */
    val estilo: Int = 0,
    val nome: Int = Color.WHITE,
    val numero: Int = Color.WHITE,
) {
    companion object {
        const val ESTILO_NEON = 1
        const val ESTILO_PILULAS = 2
        const val ESTILO_TELEVISAO = 3
        const val ESTILO_VIDRO = 4
        const val ESTILO_EMPILHADO = 5
        val NOMES = listOf(
            "Clássico", "TV", "Minimalista", "Néon SportCast", "Pílulas",
            "Televisão", "Vidro", "Empilhado",
        )
        private val TEMAS = listOf(
            TemaMarcador(
                Color.argb(235, 15, 23, 42), Color.rgb(30, 41, 59), Color.rgb(51, 65, 85),
                Color.rgb(2, 6, 23), Color.rgb(250, 204, 21), Color.rgb(248, 250, 252),
            ),
            TemaMarcador(
                Color.argb(240, 10, 14, 28), Color.rgb(20, 28, 56), Color.rgb(40, 52, 92),
                Color.rgb(255, 122, 26), Color.rgb(26, 13, 0), Color.rgb(26, 13, 0),
            ),
            TemaMarcador(
                Color.argb(120, 0, 0, 0), Color.argb(110, 0, 0, 0), Color.argb(60, 0, 0, 0),
                Color.argb(150, 0, 0, 0), Color.rgb(226, 232, 240), Color.WHITE,
            ),
            TemaMarcador(
                Color.rgb(10, 8, 18), Color.rgb(10, 8, 18), Color.rgb(10, 8, 18),
                Color.rgb(20, 14, 34), Color.rgb(255, 154, 31), Color.WHITE,
                ESTILO_NEON, Color.WHITE, Color.rgb(255, 200, 58),
            ),
            TemaMarcador(
                Color.TRANSPARENT, Color.TRANSPARENT, Color.TRANSPARENT,
                Color.rgb(11, 16, 32), Color.rgb(250, 204, 21), Color.WHITE,
                ESTILO_PILULAS, Color.WHITE, Color.WHITE,
            ),
            TemaMarcador(
                Color.WHITE, Color.rgb(17, 17, 17), Color.rgb(17, 17, 17),
                Color.rgb(250, 204, 21), Color.rgb(17, 17, 17), Color.rgb(17, 17, 17),
                ESTILO_TELEVISAO, Color.rgb(17, 17, 17), Color.WHITE,
            ),
            TemaMarcador(
                Color.argb(70, 255, 255, 255), Color.TRANSPARENT, Color.TRANSPARENT,
                Color.argb(110, 0, 0, 0), Color.rgb(255, 210, 58), Color.WHITE,
                ESTILO_VIDRO, Color.WHITE, Color.WHITE,
            ),
            TemaMarcador(
                Color.argb(240, 10, 14, 28), Color.WHITE, Color.WHITE,
                Color.rgb(250, 204, 21), Color.rgb(17, 17, 17), Color.rgb(17, 17, 17),
                ESTILO_EMPILHADO, Color.WHITE, Color.rgb(17, 17, 17),
            ),
        )
        fun de(indice: Int) = TEMAS[indice.coerceIn(0, TEMAS.lastIndex)]
    }
}

class Marcador(private val emblema: Bitmap? = null) {
    private val caixa = Paint(Paint.ANTI_ALIAS_FLAG)
    private val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val retangulo = RectF()
    private val contorno = Path()
    private val desenho = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val negrito = letra(Typeface.SANS_SERIF, 800)
    private val forte = letra(Typeface.SANS_SERIF, 900)
    private val relogio = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    private val italico = if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.SANS_SERIF, 900, true)
    else Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
    private val gradiente = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun letra(base: Typeface, peso: Int): Typeface =
        if (Build.VERSION.SDK_INT >= 28) Typeface.create(base, peso, false)
        else Typeface.create(base, Typeface.BOLD)

    fun desenhar(canvas: Canvas, largura: Int, altura: Int, q: Quadro) {
        val cw = largura.toFloat()
        val ch = altura.toFloat()
        val base = min(cw, ch) / 720f
        // Ao alto o placar fica cerca de 20 % maior, para se ler melhor
        val s = base * max(0.72f, min(1.5f, cw / base / 920f)) * (if (ch > cw) 1.2f else 1f)
        fun px(v: Int) = (v * s).roundToInt().toFloat()

        if (q.soRelogio) {
            desenharRelogio(canvas, cw, ch, s, q)
            return
        }
        val alturaCaixa = px(44)
        texto.typeface = negrito
        texto.textSize = px(16)
        texto.textScaleX = 1f
        fun larguraNome(nome: String) =
            min(140 * s, max(78 * s, texto.measureText(nome) + 14 * s)).roundToInt().toFloat()
        val nomeCasa = larguraNome(q.nomeCasa)
        val nomeFora = larguraNome(q.nomeFora)
        // Uma coluna de números por cada valor do desporto (golos; sets e pontos; sets, jogos e ponto…)
        val colunasCasa = q.colunasCasa
        val colunasFora = q.colunasFora
        val golos = if (colunasCasa.size > 1) px(40) else px(46)
        val tempo = if (q.mostrarRelogio) px(96) else px(120)
        val caixaLogo = px(44)
        val folga = px(3)
        val clube = emblema.takeIf { q.mostrarEmblema }
        val logoCasa = Logotipos.redondo(q.logoCasa)
        val logoFora = Logotipos.redondo(q.logoFora)
        // O placar tem as pontas em meia-lua, com a cor de cada equipa
        val raio = alturaCaixa / 2
        // O emblema fica à parte, num círculo antes do placar
        val espacoEmblema = if (clube != null) alturaCaixa + px(6) else 0f
        val tema = TemaMarcador.de(q.tema)
        val empilhado = tema.estilo == TemaMarcador.ESTILO_EMPILHADO
        val placar = if (empilhado) px(220) else raio * 2 + golos * (colunasCasa.size + colunasFora.size) +
            nomeCasa + nomeFora + tempo + listOfNotNull(logoCasa, logoFora).size * caixaLogo
        // O placar empilhado é mais alto: duas linhas e uma faixa com a parte e o tempo
        val alturaPlaca = if (empilhado) px(86) else alturaCaixa
        val total = espacoEmblema + placar

        val margem = px(20)
        var x = when (q.posicao) {
            Posicao.CIMA_ESQUERDA, Posicao.BAIXO_ESQUERDA -> margem
            Posicao.CIMA_CENTRO, Posicao.BAIXO_CENTRO -> (cw - total) / 2
            Posicao.CIMA_DIREITA -> cw - total - margem
        }
        // Fica afastado dos botões: ao alto estes ocupam mais altura
        val aoAlto = ch > cw
        val deBaixo = if (aoAlto) max(px(112), ch * 0.24f) else px(112)
        // Com a imagem a encher um ecrã comprido, o topo dela fica atrás das duas filas de botões
        val folgaEmCima = if (ch >= cw * 1.9f) 0.16f else 0.10f
        val deCima = if (aoAlto) max(px(40), ch * folgaEmCima) else px(40)
        var y = if (q.posicao.emBaixo) ch - alturaPlaca - deBaixo else deCima
        x = max(8f, x)
        y = max(8f, min(ch - alturaPlaca - px(8), y))
        val inicioEmblema = x
        val inicio = x + espacoEmblema

        // Depois de marcar, o número da equipa pisca a laranja durante dois segundos
        val piscar = q.golo != 0 && SystemClock.elapsedRealtime() - q.goloEm in 0..2_000L
        val corPisca = Color.rgb(255, 122, 26)
        val pilulas = tema.estilo == TemaMarcador.ESTILO_PILULAS
        val neon = tema.estilo == TemaMarcador.ESTILO_NEON
        val tv = tema.estilo == TemaMarcador.ESTILO_TELEVISAO
        val vidro = tema.estilo == TemaMarcador.ESTILO_VIDRO
        val raioCaixa = when {
            empilhado -> px(10)
            tv -> px(6)
            neon -> px(14)
            else -> raio
        }
        caixa.color = if (pilulas) Color.argb(235, 11, 16, 32) else tema.caixa
        caixa.setShadowLayer(12 * s, 0f, 4 * s, Color.argb(115, 0, 0, 0))
        if (clube != null) canvas.drawCircle(inicioEmblema + raio, y + raio, raio, caixa)
        caixa.color = tema.caixa
        if (!pilulas) arredondado(canvas, inicio, y, placar, alturaPlaca, raioCaixa)
        caixa.clearShadowLayer()
        // Contornos: néon com degradê laranja, rosa e roxo; vidro com uma linha branca
        if (neon || vidro) {
            gradiente.style = Paint.Style.STROKE
            gradiente.strokeWidth = 2f * s
            if (neon) {
                gradiente.shader = android.graphics.LinearGradient(
                    inicio, y, inicio + placar, y + alturaPlaca,
                    intArrayOf(Color.rgb(255, 154, 31), Color.rgb(255, 79, 160), Color.rgb(106, 92, 255)),
                    null, Shader.TileMode.CLAMP,
                )
            } else {
                gradiente.shader = null
                gradiente.color = Color.argb(150, 255, 255, 255)
            }
            retangulo.set(inicio + s, y + s, inicio + placar - s, y + alturaPlaca - s)
            canvas.drawRoundRect(retangulo, raioCaixa, raioCaixa, gradiente)
            gradiente.shader = null
        }

        /** Ponta do placar: meia-lua da equipa, faixa (televisão) ou ponto (néon e vidro). */
        fun ponta(cor: Int, esquerda: Boolean) {
            caixa.color = cor
            when {
                tv -> {
                    val r = px(6)
                    val larg = px(8)
                    val xe = if (esquerda) x else x + raio - larg
                    retangulo.set(xe, y, xe + larg, y + alturaCaixa)
                    val cantos = if (esquerda) floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r) else floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                    contorno.rewind()
                    contorno.addRoundRect(retangulo, cantos, Path.Direction.CW)
                    canvas.drawPath(contorno, caixa)
                }
                neon || vidro -> canvas.drawCircle(x + raio, y + alturaCaixa / 2, px(5), caixa)
                else -> {
                    retangulo.set(x, y, x + raio, y + alturaCaixa)
                    val cantos = if (esquerda) {
                        floatArrayOf(raio, raio, 0f, 0f, 0f, 0f, raio, raio)
                    } else {
                        floatArrayOf(0f, 0f, raio, raio, raio, raio, 0f, 0f)
                    }
                    contorno.rewind()
                    contorno.addRoundRect(retangulo, cantos, Path.Direction.CW)
                    canvas.drawPath(contorno, caixa)
                }
            }
            x += raio
        }
        fun bloco(w: Float, cor: Int) {
            caixa.color = cor
            canvas.drawRect(x, y, x + w, y + alturaCaixa, caixa)
        }
        fun escrever(t: String, w: Float, centro: Float, tamanho: Float, fonte: Typeface, cor: Int) {
            texto.typeface = fonte
            texto.textSize = tamanho
            texto.color = cor
            texto.textScaleX = 1f
            val disponivel = w - 6 * s
            val medida = texto.measureText(t)
            if (medida > disponivel) texto.textScaleX = disponivel / medida
            val m = texto.fontMetrics
            canvas.drawText(t, x + w / 2, centro - (m.ascent + m.descent) / 2, texto)
        }
        val meio = y + alturaCaixa / 2
        fun logotipo(imagem: Bitmap) {
            val r = caixaLogo / 2 - folga
            retangulo.set(x + caixaLogo / 2 - r, meio - r, x + caixaLogo / 2 + r, meio + r)
            canvas.drawBitmap(imagem, null, retangulo, desenho)
            x += caixaLogo
        }
        val fonteNome = if (neon) italico else negrito
        val fonteNumero = if (neon) italico else forte
        /** Um número do placar; nas pílulas fica numa caixa branca com a cor da equipa. */
        fun numero(valor: String, cor: Int, principal: Boolean, piscando: Boolean) {
            val corNumero = if (piscando) Color.rgb(26, 13, 0) else if (pilulas) cor else tema.numero
            if (pilulas) {
                bloco(golos, cor)
                caixa.color = if (piscando) corPisca else Color.WHITE
                arredondado(canvas, x + px(4), y + px(7), golos - px(8), alturaCaixa - px(14), px(8))
            } else {
                bloco(golos, if (piscando) corPisca else if (principal) tema.principal else tema.secundaria)
            }
            escrever(valor, golos, meio, if (colunasCasa.size > 1) px(18) else px(21), fonteNumero, corNumero)
            x += golos
        }

        clube?.let {
            retangulo.set(inicioEmblema + folga, y + folga, inicioEmblema + alturaCaixa - folga, y + alturaCaixa - folga)
            canvas.drawBitmap(it, null, retangulo, desenho)
        }
        var inicioCentro = inicio + placar / 2 - tempo / 2
        if (empilhado) {
            val linhaAltura = px(34)
            val rodapeAltura = alturaPlaca - 2 * linhaAltura
            val largNumeros = min(px(34) + (max(colunasCasa.size, colunasFora.size) - 1) * px(26), placar / 2)
            for (i in 0..1) {
                val casa = i == 0
                val yy = y + i * linhaAltura
                val cor = if (casa) q.corCasa else q.corFora
                // Faixa da cor da equipa
                caixa.color = cor
                val r = px(10)
                retangulo.set(inicio, yy, inicio + px(6), yy + linhaAltura)
                contorno.rewind()
                contorno.addRoundRect(
                    retangulo,
                    if (casa) floatArrayOf(r, r, 0f, 0f, 0f, 0f, 0f, 0f) else FloatArray(8),
                    Path.Direction.CW,
                )
                canvas.drawPath(contorno, caixa)
                // Nome à esquerda
                texto.typeface = negrito
                texto.textSize = px(15)
                texto.color = Color.WHITE
                texto.textAlign = Paint.Align.LEFT
                texto.textScaleX = 1f
                val nome = if (casa) q.nomeCasa else q.nomeFora
                val espaco = placar - largNumeros - px(20)
                val medida = texto.measureText(nome)
                if (medida > espaco) texto.textScaleX = espaco / medida
                val m = texto.fontMetrics
                canvas.drawText(nome, inicio + px(14), yy + linhaAltura / 2 - (m.ascent + m.descent) / 2, texto)
                texto.textAlign = Paint.Align.CENTER
                texto.textScaleX = 1f
                // Caixa branca com o número
                val piscando = piscar && q.golo == (if (casa) 1 else 2)
                caixa.color = if (piscando) corPisca else Color.WHITE
                retangulo.set(inicio + placar - largNumeros, yy, inicio + placar, yy + linhaAltura)
                contorno.rewind()
                contorno.addRoundRect(
                    retangulo,
                    if (casa) floatArrayOf(0f, 0f, r, r, 0f, 0f, 0f, 0f) else FloatArray(8),
                    Path.Direction.CW,
                )
                canvas.drawPath(contorno, caixa)
                x = inicio + placar - largNumeros
                val valores = (if (casa) colunasCasa else colunasFora).joinToString(" ")
                escrever(valores, largNumeros, yy + linhaAltura / 2, px(19), forte, Color.rgb(17, 17, 17))
            }
            // Linha entre as equipas e faixa amarela com a parte e o tempo
            caixa.color = Color.argb(50, 255, 255, 255)
            canvas.drawRect(inicio + px(6), y + linhaAltura - 1f, inicio + placar - largNumeros, y + linhaAltura + 1f, caixa)
            caixa.color = tema.centro
            retangulo.set(inicio, y + 2 * linhaAltura, inicio + placar, y + alturaPlaca)
            contorno.rewind()
            val rb = px(10)
            contorno.addRoundRect(retangulo, floatArrayOf(0f, 0f, 0f, 0f, rb, rb, rb, rb), Path.Direction.CW)
            canvas.drawPath(contorno, caixa)
            val centroRodape = y + 2 * linhaAltura + rodapeAltura / 2
            texto.textSize = px(11)
            texto.typeface = negrito
            texto.color = tema.parte
            texto.textScaleX = 1f
            val mf = texto.fontMetrics
            texto.textAlign = Paint.Align.LEFT
            canvas.drawText(q.parte, inicio + px(10), centroRodape - (mf.ascent + mf.descent) / 2, texto)
            texto.typeface = relogio
            texto.textSize = px(12)
            texto.textAlign = Paint.Align.RIGHT
            canvas.drawText(if (q.mostrarRelogio) q.tempo else q.historico, inicio + placar - px(10), centroRodape - (mf.ascent + mf.descent) / 2, texto)
            texto.textAlign = Paint.Align.CENTER
        } else {
            x = inicio
            ponta(q.corCasa, esquerda = true)
            if (pilulas) bloco(nomeCasa + (if (logoCasa != null) caixaLogo else 0f), q.corCasa)
            logoCasa?.let(::logotipo)
            escrever(q.nomeCasa, nomeCasa, meio, px(16), fonteNome, tema.nome)
            x += nomeCasa
            colunasCasa.forEachIndexed { i, valor ->
                // A coluna que fica junto ao centro é a mais escura; as outras (sets, jogos) são mais claras
                numero(valor, q.corCasa, i == colunasCasa.lastIndex, piscar && q.golo == 1 && i == colunasCasa.lastIndex)
            }
            inicioCentro = x
            if (pilulas) {
                caixa.color = tema.centro
                arredondado(canvas, x, y, tempo, alturaCaixa, raio)
                gradiente.style = Paint.Style.STROKE
                gradiente.strokeWidth = 2f * s
                gradiente.color = Color.WHITE
                retangulo.set(x + s, y + s, x + tempo - s, y + alturaCaixa - s)
                canvas.drawRoundRect(retangulo, raio, raio, gradiente)
            } else {
                bloco(tempo, tema.centro)
            }
            escrever(q.parte, tempo, y + alturaCaixa * 0.27f, px(9), negrito, tema.parte)
            if (q.mostrarRelogio) {
                escrever(q.tempo, tempo, y + alturaCaixa * 0.68f, px(16), relogio, tema.relogio)
            } else {
                // Sem cronómetro: por baixo da parte vê-se o resultado dos sets já jogados
                escrever(q.historico, tempo, y + alturaCaixa * 0.68f, px(12), relogio, tema.relogio)
            }
            x += tempo
            // Do lado de fora a ordem inverte-se, para a coluna principal ficar sempre junto ao centro
            colunasFora.asReversed().forEachIndexed { i, valor ->
                numero(valor, q.corFora, i == 0, piscar && q.golo == 2 && i == 0)
            }
            if (pilulas) bloco(nomeFora + (if (logoFora != null) caixaLogo else 0f), q.corFora)
            escrever(q.nomeFora, nomeFora, meio, px(16), fonteNome, tema.nome)
            x += nomeFora
            logoFora?.let(::logotipo)
            ponta(q.corFora, esquerda = false)
        }

        // Exclusões: caixas amarelas do lado da equipa, por baixo (ou por cima) do marcador
        val alturaExcl = px(22)
        val larguraExcl = px(74)
        val yExcl = if (q.posicao.emBaixo) y - alturaExcl - px(4) else y + alturaPlaca + px(4)
        fun exclusao(esquerda: Float, segundos: Int) {
            caixa.color = Color.rgb(250, 204, 21)
            arredondado(canvas, esquerda, yExcl, larguraExcl, alturaExcl, alturaExcl / 2)
            x = esquerda
            escrever("${q.rotuloExclusao} ${Jogo.formatar(segundos)}".trim(), larguraExcl, yExcl + alturaExcl / 2,
                px(12), relogio, Color.rgb(9, 13, 22))
        }
        q.exclusoesCasa.forEachIndexed { i, seg ->
            exclusao(inicio + px(12) + i * (larguraExcl + px(4)), seg)
        }
        q.exclusoesFora.forEachIndexed { i, seg ->
            exclusao(inicio + placar - px(12) - larguraExcl - i * (larguraExcl + px(4)), seg)
        }

        // Faltas de equipa (basquetebol e hóquei em patins): ao lado do centro; ficam vermelhas no limite
        if (q.faltasCasa >= 0 && q.faltasFora >= 0) {
            val larguraFalta = px(70)
            fun faltas(esquerda: Float, n: Int) {
                caixa.color = if (q.limiteFaltas > 0 && n >= q.limiteFaltas) Color.rgb(220, 38, 38) else Color.argb(235, 30, 41, 59)
                arredondado(canvas, esquerda, yExcl, larguraFalta, alturaExcl, alturaExcl / 2)
                x = esquerda
                escrever("FALTAS $n", larguraFalta, yExcl + alturaExcl / 2, px(11), negrito, Color.WHITE)
            }
            faltas(inicioCentro + tempo / 2 - larguraFalta - px(2), q.faltasCasa)
            faltas(inicioCentro + tempo / 2 + px(2), q.faltasFora)
        }

        q.apresentacao?.let {
            val topo = if (q.posicao.emBaixo) px(58) else y + alturaPlaca + px(36)
            val fundo = if (q.posicao.emBaixo) y - alturaExcl - px(16) else ch - deBaixo
            apresentar(canvas, cw, s, topo, fundo, it, q)
        }
        if (q.patrocinioTexto.isNotBlank() || q.patrocinioLogo.isNotEmpty()) rodape(canvas, cw, ch, s, q)
        if (piscar) q.marcaGolo?.let { marcaDeAgua(canvas, cw, ch, s, q, it, emblema) }
    }

    /** Treino: sem equipas nem resultado, só a etiqueta da parte (TREINO) e o tempo, no estilo escolhido. */
    private fun desenharRelogio(canvas: Canvas, cw: Float, ch: Float, s: Float, q: Quadro) {
        fun px(v: Int) = (v * s).roundToInt().toFloat()
        val tema = TemaMarcador.de(q.tema)
        val estilo = tema.estilo
        val empilhado = estilo == TemaMarcador.ESTILO_EMPILHADO
        val altura = if (empilhado) px(72) else px(44)
        val larguraEtiqueta = px(96)
        val larguraTempo = px(112)
        val largura = if (empilhado) px(150) else larguraEtiqueta + larguraTempo
        val aoAlto = ch > cw
        val margem = px(20)
        val x0 = max(8f, when (q.posicao) {
            Posicao.CIMA_ESQUERDA, Posicao.BAIXO_ESQUERDA -> margem
            Posicao.CIMA_CENTRO, Posicao.BAIXO_CENTRO -> (cw - largura) / 2
            Posicao.CIMA_DIREITA -> cw - largura - margem
        })
        val deBaixo = if (aoAlto) max(px(112), ch * 0.24f) else px(112)
        val folgaEmCima = if (ch >= cw * 1.9f) 0.16f else 0.10f
        val deCima = if (aoAlto) max(px(40), ch * folgaEmCima) else px(40)
        val y0 = max(8f, min(ch - altura - px(8), if (q.posicao.emBaixo) ch - altura - deBaixo else deCima))
        val raio = altura / 2
        val neon = estilo == TemaMarcador.ESTILO_NEON
        val pilulas = estilo == TemaMarcador.ESTILO_PILULAS
        val tv = estilo == TemaMarcador.ESTILO_TELEVISAO
        val vidro = estilo == TemaMarcador.ESTILO_VIDRO
        val raioCaixa = when { empilhado -> px(10); tv -> px(6); neon -> px(14); else -> raio }

        fun escrever(t: String, cx: Float, cy: Float, tamanho: Float, fonte: Typeface, cor: Int, maxLarg: Float) {
            texto.typeface = fonte
            texto.textSize = tamanho
            texto.color = cor
            texto.textScaleX = 1f
            val medida = texto.measureText(t)
            if (medida > maxLarg) texto.textScaleX = maxLarg / medida
            val m = texto.fontMetrics
            canvas.drawText(t, cx, cy - (m.ascent + m.descent) / 2, texto)
            texto.textScaleX = 1f
        }
        texto.textAlign = Paint.Align.CENTER
        val fonteEtiqueta = if (neon) italico else negrito
        val fonteTempo = if (neon) italico else relogio

        // Fundo
        caixa.setShadowLayer(12 * s, 0f, 4 * s, Color.argb(115, 0, 0, 0))
        if (pilulas) {
            caixa.color = Color.argb(235, 11, 16, 32)
            arredondado(canvas, x0, y0, largura, altura, raio)
        } else {
            caixa.color = tema.caixa
            arredondado(canvas, x0, y0, largura, altura, raioCaixa)
        }
        caixa.clearShadowLayer()
        if (neon || vidro) {
            gradiente.style = Paint.Style.STROKE
            gradiente.strokeWidth = 2f * s
            if (neon) {
                gradiente.shader = android.graphics.LinearGradient(
                    x0, y0, x0 + largura, y0 + altura,
                    intArrayOf(Color.rgb(255, 154, 31), Color.rgb(255, 79, 160), Color.rgb(106, 92, 255)),
                    null, Shader.TileMode.CLAMP,
                )
            } else {
                gradiente.shader = null
                gradiente.color = Color.argb(150, 255, 255, 255)
            }
            retangulo.set(x0 + s, y0 + s, x0 + largura - s, y0 + altura - s)
            canvas.drawRoundRect(retangulo, raioCaixa, raioCaixa, gradiente)
            gradiente.shader = null
        }

        if (empilhado) {
            val faixa = px(26)
            caixa.color = tema.centro
            retangulo.set(x0, y0, x0 + largura, y0 + faixa)
            contorno.rewind()
            val r = px(10)
            contorno.addRoundRect(retangulo, floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f), Path.Direction.CW)
            canvas.drawPath(contorno, caixa)
            escrever(q.parte, x0 + largura / 2, y0 + faixa / 2, px(13), negrito, tema.parte, largura - px(12))
            escrever(q.tempo, x0 + largura / 2, y0 + faixa + (altura - faixa) / 2, px(26), relogio, tema.relogio, largura - px(12))
        } else {
            // Etiqueta à esquerda e tempo à direita
            val cxEtiqueta = x0 + larguraEtiqueta / 2
            val cxTempo = x0 + larguraEtiqueta + larguraTempo / 2
            when {
                pilulas -> {
                    caixa.color = tema.parte
                    arredondado(canvas, x0 + px(4), y0 + px(4), larguraEtiqueta - px(4), altura - px(8), (altura - px(8)) / 2)
                    caixa.color = Color.WHITE
                    arredondado(canvas, x0 + larguraEtiqueta + px(4), y0 + px(4), larguraTempo - px(8), altura - px(8), (altura - px(8)) / 2)
                    escrever(q.parte, cxEtiqueta + px(2), y0 + altura / 2, px(15), negrito, Color.rgb(11, 16, 32), larguraEtiqueta - px(16))
                    escrever(q.tempo, cxTempo, y0 + altura / 2, px(20), relogio, Color.rgb(11, 16, 32), larguraTempo - px(16))
                }
                neon || vidro -> {
                    escrever(q.parte, cxEtiqueta, y0 + altura / 2, px(15), fonteEtiqueta, tema.parte, larguraEtiqueta - px(14))
                    escrever(q.tempo, cxTempo, y0 + altura / 2, px(22), fonteTempo, tema.relogio, larguraTempo - px(14))
                }
                else -> {
                    // Clássico, TV, Minimalista e Televisão: bloco central com a cor do tema
                    caixa.color = tema.centro
                    if (tv) {
                        retangulo.set(x0, y0, x0 + larguraEtiqueta, y0 + altura)
                        contorno.rewind()
                        val r = px(6)
                        contorno.addRoundRect(retangulo, floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r), Path.Direction.CW)
                        canvas.drawPath(contorno, caixa)
                    } else {
                        retangulo.set(x0, y0, x0 + larguraEtiqueta, y0 + altura)
                        contorno.rewind()
                        contorno.addRoundRect(retangulo, floatArrayOf(raio, raio, 0f, 0f, 0f, 0f, raio, raio), Path.Direction.CW)
                        canvas.drawPath(contorno, caixa)
                    }
                    escrever(q.parte, cxEtiqueta + (if (tv) 0f else px(6)), y0 + altura / 2, px(15), negrito, tema.parte, larguraEtiqueta - px(24))
                    escrever(q.tempo, cxTempo, y0 + altura / 2, px(22), relogio, tema.relogio, larguraTempo - px(14))
                }
            }
        }
        if (q.patrocinioTexto.isNotBlank() || q.patrocinioLogo.isNotEmpty()) rodape(canvas, cw, ch, s, q)
    }

    private fun saltoElastico(t: Float): Float { val k = t - 1f; return k * k * (2.70158f * k + 1.70158f) + 1f }
    private fun molaElastica(t: Float): Float =
        if (t <= 0f) 0f else if (t >= 1f) 1f else (Math.pow(2.0, -10.0 * t) * Math.sin((t * 10.0 - 0.75) * 2.0 * Math.PI / 3.0)).toFloat() + 1f

    /** Marca de água animada (1 salto, 2 pulso com ondas, 3 entra e gira), sempre no canto de baixo do lado de quem marcou. */
    private fun marcaAnimada(canvas: Canvas, cw: Float, ch: Float, s: Float, q: Quadro, m: MarcaGolo, logo: Bitmap) {
        val t = ((SystemClock.elapsedRealtime() - q.goloEm) / 2000f).coerceIn(0f, 1f)
        val lado = (when (m.tamanho) { 0 -> 44f; 2 -> 78f; else -> 58f } * s)
        val esquerda = q.golo == 1
        val sobe = if (q.patrocinioTexto.isNotBlank() || q.patrocinioLogo.isNotEmpty()) 74f * s else 28f * s
        val cx = if (esquerda) 24f * s + lado / 2 else cw - 24f * s - lado / 2
        val cy = ch - sobe - lado / 2
        val saida = ((t - 0.85f) / 0.15f).coerceIn(0f, 1f)
        val base = m.opacidade.coerceIn(0, 100) * 255 / 100
        val alfa = (base * (1f - saida)).toInt()
        var sx = 1f; var sy = 1f; var x = cx
        when (m.animacao) {
            1 -> { sx = saltoElastico((t / 0.2f).coerceAtMost(1f)) * (1f - saida * 0.6f); sy = sx }
            2 -> {
                sx = molaElastica((t / 0.3f).coerceAtMost(1f)) * (1f - saida * 0.5f)
                if (t > 0.3f) sx *= 1f + 0.04f * Math.sin(t * 30.0).toFloat()
                sy = sx
                for (atraso in floatArrayOf(0f, 0.18f)) {
                    val p = (t - atraso) / 0.35f
                    if (p in 0f..1f) {
                        gradiente.style = Paint.Style.STROKE; gradiente.strokeWidth = 2f * s
                        gradiente.shader = null; gradiente.color = Color.WHITE
                        gradiente.alpha = (base * (1f - p) * 0.8f).toInt()
                        canvas.drawCircle(cx, cy, lado / 2 + p * lado * 0.8f, gradiente)
                    }
                }
            }
            else -> {
                val p = (t / 0.3f).coerceAtMost(1f); val e = saltoElastico(p)
                val ini = if (esquerda) -lado else cw + lado
                x = ini + (cx - ini) * e
                sx = if (p < 1f) Math.abs(Math.cos(e * Math.PI * 2.0)).toFloat() else 1f
            }
        }
        val w = lado * sx; val h = lado * sy
        if (w < 1f || h < 1f || alfa <= 0) return
        desenho.alpha = alfa
        retangulo.set(x - w / 2, cy - h / 2, x + w / 2, cy + h / 2)
        canvas.drawBitmap(logo, null, retangulo, desenho)
        gradiente.style = Paint.Style.STROKE; gradiente.strokeWidth = 2f * s
        gradiente.shader = null; gradiente.color = Color.WHITE; gradiente.alpha = alfa
        canvas.drawOval(x - w / 2 + s, cy - h / 2 + s, x + w / 2 - s, cy + h / 2 - s, gradiente)
        desenho.alpha = 255
    }

    /** Logótipo da equipa que marcou, com a mesma transparência durante os 2 segundos. */
    private fun marcaDeAgua(canvas: Canvas, cw: Float, ch: Float, s: Float, q: Quadro, m: MarcaGolo, clube: Bitmap?) {
        val logo = Logotipos.redondo(if (q.golo == 1) q.logoCasa else q.logoFora) ?: clube ?: return
        if (m.animacao in 1..3) { marcaAnimada(canvas, cw, ch, s, q, m, logo); return }
        val lado = (when (m.tamanho) { 0 -> 72f; 2 -> 128f; else -> 96f } * s)
        val centro = m.posicao == 1
        // Canto inferior do lado da equipa que marcou (casa à esquerda, fora à direita), acima do rodapé
        val esquerda = q.golo == 1
        val sobe = if (q.patrocinioTexto.isNotBlank() || q.patrocinioLogo.isNotEmpty()) 74f * s else 28f * s
        val x0 = when {
            centro -> (cw - lado) / 2
            esquerda -> 24f * s
            else -> cw - lado - 24f * s
        }
        val y0 = if (centro) ch * 0.5f - lado * 0.6f else ch - lado - sobe
        val alfa = (m.opacidade.coerceIn(0, 100) * 255 / 100)
        desenho.alpha = alfa
        retangulo.set(x0, y0, x0 + lado, y0 + lado)
        canvas.drawBitmap(logo, null, retangulo, desenho)
        gradiente.style = Paint.Style.STROKE
        gradiente.strokeWidth = 3f * s
        gradiente.shader = null
        gradiente.color = Color.WHITE
        gradiente.alpha = alfa
        canvas.drawCircle(x0 + lado / 2, y0 + lado / 2, lado / 2 - 1.5f * s, gradiente)
        desenho.alpha = 255
        if (centro) {
            texto.typeface = italico
            texto.textSize = 30f * s
            texto.textScaleX = 1f
            texto.color = Color.WHITE
            texto.alpha = alfa
            texto.setShadowLayer(6f * s, 0f, 2f * s, Color.argb(200, 0, 0, 0))
            canvas.drawText(q.palavraGolo.ifBlank { "GOLO!" }, cw / 2, y0 + lado + 36f * s, texto)
            texto.clearShadowLayer()
            texto.alpha = 255
        }
    }

    /**
     * Rodapé do patrocinador: o logótipo redondo fixo à esquerda e o texto a rolar para a esquerda.
     * Tema 0: barra néon; tema 1: sem fundo, só o logótipo e o texto.
     */
    private fun rodape(canvas: Canvas, cw: Float, ch: Float, s: Float, q: Quadro) {
        val neon = q.patrocinioTema == 0
        val altura = 46f * s
        val lado = if (neon) 12f * s else 8f * s
        val fundo = if (neon) 10f * s else 6f * s
        val topoFaixa = ch - altura - fundo
        val baseFaixa = ch - fundo
        val esquerda = lado
        val direita = cw - lado
        if (neon) {
            caixa.color = Color.rgb(10, 8, 18)
            caixa.setShadowLayer(10f * s, 0f, 3f * s, Color.argb(130, 255, 140, 30))
            retangulo.set(esquerda, topoFaixa, direita, baseFaixa)
            canvas.drawRoundRect(retangulo, 14f * s, 14f * s, caixa)
            caixa.clearShadowLayer()
            gradiente.style = Paint.Style.STROKE
            gradiente.strokeWidth = 2f * s
            gradiente.shader = android.graphics.LinearGradient(
                esquerda, topoFaixa, direita, baseFaixa,
                intArrayOf(Color.rgb(255, 154, 31), Color.rgb(255, 79, 160), Color.rgb(106, 92, 255)),
                null, Shader.TileMode.CLAMP,
            )
            retangulo.set(esquerda + s, topoFaixa + s, direita - s, baseFaixa - s)
            canvas.drawRoundRect(retangulo, 14f * s, 14f * s, gradiente)
            gradiente.shader = null
        }
        var inicio = esquerda + 8f * s
        Logotipos.redondo(q.patrocinioLogo)?.let { logo ->
            val d = altura - 8f * s
            val x0 = if (q.patrocinioTexto.isBlank()) (cw - d) / 2 else inicio
            retangulo.set(x0, topoFaixa + 4f * s, x0 + d, baseFaixa - 4f * s)
            canvas.drawBitmap(logo, null, retangulo, desenho)
            gradiente.style = Paint.Style.STROKE
            gradiente.strokeWidth = 2f * s
            gradiente.color = Color.WHITE
            canvas.drawCircle(x0 + d / 2, topoFaixa + altura / 2, d / 2 - s, gradiente)
            inicio = x0 + d + 12f * s
        }
        val mensagem = q.patrocinioTexto.trim()
        if (mensagem.isEmpty()) return
        texto.typeface = italico
        texto.textSize = 18f * s
        texto.textScaleX = 1f
        texto.textAlign = Paint.Align.LEFT
        texto.color = Color.WHITE
        // A sombra mantém o texto legível sobre qualquer imagem
        texto.setShadowLayer(3f * s, 0f, 1f * s, Color.argb(220, 0, 0, 0))
        val unidade = "$mensagem        ★        "
        val passo = texto.measureText(unidade)
        if (passo > 0f) {
            val fator = when (q.patrocinioVelocidade) { 0 -> 0.6f; 2 -> 1.6f; else -> 1f }
            val velocidade = 70f * s * fator // pontos por segundo
            val deslocamento = (System.nanoTime() / 1_000_000_000.0 * velocidade % passo).toFloat()
            val m = texto.fontMetrics
            val linha = topoFaixa + altura / 2 - (m.ascent + m.descent) / 2
            canvas.save()
            canvas.clipRect(inicio, topoFaixa, direita - 8f * s, baseFaixa)
            var x = inicio - deslocamento
            while (x < cw) {
                canvas.drawText(unidade, x, linha, texto)
                x += passo
            }
            canvas.restore()
        }
        texto.clearShadowLayer()
        texto.textAlign = Paint.Align.CENTER
    }

    /** Anuncia os jogadores: uma coluna de cada equipa, uma de cada lado, com a foto, o número e o nome. */
    private fun apresentar(canvas: Canvas, cw: Float, s: Float, topo: Float, fundo: Float, a: Apresentacao, q: Quadro) {
        fun px(v: Int) = (v * s).roundToInt().toFloat()
        val margem = px(14)
        val largura = min(px(236), cw * 0.46f)
        val cabecalho = px(30)
        val minimo = px(22)
        fun coluna(direita: Boolean, nome: String, cor: Int, lista: List<Jogador>) {
            if (lista.isEmpty()) return
            val disponivel = fundo - topo - cabecalho - px(8)
            // Todos os jogadores aparecem: se não couberem numa coluna, o painel passa a duas ou três
            var subcolunas = 1
            while (subcolunas < 3 && disponivel / ceil(lista.size / subcolunas.toFloat()) < minimo) subcolunas++
            val porColuna = ceil(lista.size / subcolunas.toFloat()).toInt()
            val painel = min(largura * subcolunas, cw * 0.48f)
            val sub = painel / subcolunas
            val esquerda = if (direita) cw - margem - painel else margem
            val linha = max(px(8), min(px(54), disponivel / porColuna))
            val altura = cabecalho + porColuna * linha + px(8)
            val larguraNumero = min(px(30), sub * 0.16f)
            caixa.color = Color.argb(150, 107, 114, 128)
            caixa.setShadowLayer(10 * s, 0f, 3 * s, Color.argb(110, 0, 0, 0))
            arredondado(canvas, esquerda, topo, painel, altura, px(14))
            caixa.clearShadowLayer()
            // Cabeçalho com o nome e a cor da equipa
            caixa.color = (cor and 0x00FFFFFF) or (0xE0 shl 24)
            retangulo.set(esquerda, topo, esquerda + painel, topo + cabecalho)
            contorno.rewind()
            contorno.addRoundRect(retangulo, floatArrayOf(px(14), px(14), px(14), px(14), 0f, 0f, 0f, 0f), Path.Direction.CW)
            canvas.drawPath(contorno, caixa)
            esquerdaDe(canvas, nome, esquerda + px(12), topo + cabecalho / 2, px(15), negrito, corDoTexto(cor), painel - px(24))
            lista.forEachIndexed { i, j ->
                val c = i / porColuna
                val e0 = esquerda + c * sub
                val meio = topo + cabecalho + px(4) + (i % porColuna) * linha + linha / 2
                val d = linha * 0.84f
                val cx = e0 + px(10) + d / 2
                val foto = Logotipos.foto(j.foto)
                if (foto != null) {
                    canvas.save()
                    contorno.rewind()
                    contorno.addCircle(cx, meio, d / 2, Path.Direction.CW)
                    canvas.clipPath(contorno)
                    retangulo.set(cx - d / 2, meio - d / 2, cx + d / 2, meio + d / 2)
                    canvas.drawBitmap(foto, null, retangulo, desenho)
                    canvas.restore()
                } else {
                    caixa.color = cor
                    canvas.drawCircle(cx, meio, d / 2, caixa)
                }
                val tamanho = min(px(17), linha * 0.46f)
                val x0 = e0 + px(10) + d + px(8)
                esquerdaDe(canvas, j.numero, x0, meio, tamanho, forte, Color.rgb(250, 204, 21), larguraNumero)
                esquerdaDe(canvas, j.nome, x0 + larguraNumero, meio, tamanho, negrito, Color.WHITE, sub - (x0 + larguraNumero - e0) - px(8))
            }
        }
        coluna(false, q.nomeCasa, q.corCasa, a.casa)
        coluna(true, q.nomeFora, q.corFora, a.fora)
    }

    /** Texto alinhado à esquerda, apertado se não couber em [largura]. */
    private fun esquerdaDe(canvas: Canvas, t: String, x: Float, meio: Float, tamanho: Float, fonte: Typeface, cor: Int, largura: Float) {
        if (t.isEmpty()) return
        texto.typeface = fonte
        texto.textSize = tamanho
        texto.color = cor
        texto.textAlign = Paint.Align.LEFT
        texto.textScaleX = 1f
        // Aperta até 70%; se ainda não couber, usa só o primeiro e o último nome e, no fim, corta com "…"
        fun cabe(s: String) = texto.measureText(s) * 0.7f <= largura
        var escrito = t
        if (!cabe(escrito)) {
            val p = t.trim().split(" ").filter { it.isNotEmpty() }
            if (p.size > 2) escrito = p.first() + " " + p.last()
        }
        while (escrito.length > 1 && !cabe(escrito)) escrito = escrito.dropLast(if (escrito.endsWith("…")) 2 else 1) + "…"
        val medida = texto.measureText(escrito)
        if (medida > largura) texto.textScaleX = max(0.7f, largura / medida)
        val m = texto.fontMetrics
        canvas.drawText(escrito, x, meio - (m.ascent + m.descent) / 2, texto)
        texto.textAlign = Paint.Align.CENTER
        texto.textScaleX = 1f
    }

    private fun arredondado(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, r: Float) {
        retangulo.set(x, y, x + w, y + h)
        canvas.drawRoundRect(retangulo, r, r, caixa)
    }
}
