package com.filipepimentel.sportcast

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
) {
    companion object {
        val NOMES = listOf("Clássico", "TV", "Minimalista")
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

    private fun letra(base: Typeface, peso: Int): Typeface =
        if (Build.VERSION.SDK_INT >= 28) Typeface.create(base, peso, false)
        else Typeface.create(base, Typeface.BOLD)

    fun desenhar(canvas: Canvas, largura: Int, altura: Int, q: Quadro) {
        val cw = largura.toFloat()
        val ch = altura.toFloat()
        val base = min(cw, ch) / 720f
        val s = base * max(0.72f, min(1.5f, cw / base / 920f))
        fun px(v: Int) = (v * s).roundToInt().toFloat()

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
        val placar = raio * 2 + golos * (colunasCasa.size + colunasFora.size) + nomeCasa + nomeFora + tempo +
            listOfNotNull(logoCasa, logoFora).size * caixaLogo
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
        val folgaEmCima = if (ch >= cw * 1.9f) 0.19f else 0.13f
        val deCima = if (aoAlto) max(px(58), ch * folgaEmCima) else px(58)
        var y = if (q.posicao.emBaixo) ch - alturaCaixa - deBaixo else deCima
        x = max(8f, x)
        y = max(8f, min(ch - alturaCaixa - px(8), y))
        val inicioEmblema = x
        val inicio = x + espacoEmblema

        val tema = TemaMarcador.de(q.tema)
        // Depois de marcar, o número da equipa pisca a laranja durante dois segundos
        val piscar = q.golo != 0 && SystemClock.elapsedRealtime() - q.goloEm in 0..2_000L
        val corPisca = Color.rgb(255, 122, 26)
        caixa.color = tema.caixa
        caixa.setShadowLayer(12 * s, 0f, 4 * s, Color.argb(115, 0, 0, 0))
        if (clube != null) canvas.drawCircle(inicioEmblema + raio, y + raio, raio, caixa)
        arredondado(canvas, inicio, y, placar, alturaCaixa, raio)
        caixa.clearShadowLayer()

        /** Meia-lua de uma das pontas do placar. */
        fun ponta(cor: Int, esquerda: Boolean) {
            caixa.color = cor
            retangulo.set(x, y, x + raio, y + alturaCaixa)
            val cantos = if (esquerda) {
                floatArrayOf(raio, raio, 0f, 0f, 0f, 0f, raio, raio)
            } else {
                floatArrayOf(0f, 0f, raio, raio, raio, raio, 0f, 0f)
            }
            contorno.rewind()
            contorno.addRoundRect(retangulo, cantos, Path.Direction.CW)
            canvas.drawPath(contorno, caixa)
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

        clube?.let {
            retangulo.set(inicioEmblema + folga, y + folga, inicioEmblema + alturaCaixa - folga, y + alturaCaixa - folga)
            canvas.drawBitmap(it, null, retangulo, desenho)
        }
        x = inicio
        ponta(q.corCasa, esquerda = true)
        logoCasa?.let(::logotipo)
        escrever(q.nomeCasa, nomeCasa, meio, px(16), negrito, Color.WHITE)
        x += nomeCasa
        val tamanhoNumero = if (colunasCasa.size > 1) px(18) else px(21)
        colunasCasa.forEachIndexed { i, valor ->
            // A coluna que fica junto ao centro é a mais escura; as outras (sets, jogos) são mais claras
            val a_piscar = piscar && q.golo == 1 && i == colunasCasa.lastIndex
            bloco(golos, if (a_piscar) corPisca else if (i == colunasCasa.lastIndex) tema.principal else tema.secundaria)
            escrever(valor, golos, meio, tamanhoNumero, forte, if (a_piscar) Color.rgb(26, 13, 0) else Color.WHITE)
            x += golos
        }
        val inicioCentro = x
        bloco(tempo, tema.centro)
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
            val a_piscar = piscar && q.golo == 2 && i == 0
            bloco(golos, if (a_piscar) corPisca else if (i == 0) tema.principal else tema.secundaria)
            escrever(valor, golos, meio, tamanhoNumero, forte, if (a_piscar) Color.rgb(26, 13, 0) else Color.WHITE)
            x += golos
        }
        escrever(q.nomeFora, nomeFora, meio, px(16), negrito, Color.WHITE)
        x += nomeFora
        logoFora?.let(::logotipo)
        ponta(q.corFora, esquerda = false)

        // Exclusões: caixas amarelas do lado da equipa, por baixo (ou por cima) do marcador
        val alturaExcl = px(22)
        val larguraExcl = px(74)
        val yExcl = if (q.posicao.emBaixo) y - alturaExcl - px(4) else y + alturaCaixa + px(4)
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
            val topo = if (q.posicao.emBaixo) px(58) else y + alturaCaixa + px(36)
            val fundo = if (q.posicao.emBaixo) y - alturaExcl - px(16) else ch - deBaixo
            apresentar(canvas, cw, s, topo, fundo, it, q)
        }
        if (q.patrocinioTexto.isNotBlank() || q.patrocinioLogo.isNotEmpty()) rodape(canvas, cw, ch, s, q)
    }

    /** Rodapé do patrocinador: faixa por baixo de tudo, com o logótipo fixo à esquerda e o texto a rolar. */
    private fun rodape(canvas: Canvas, cw: Float, ch: Float, s: Float, q: Quadro) {
        val altura = 34f * s
        val topoFaixa = ch - altura
        var inicio = 0f
        Logotipos.foto(q.patrocinioLogo)?.let { logo ->
            val h = altura - 8f * s
            val w = h * logo.width / logo.height
            val x0 = if (q.patrocinioTexto.isBlank()) (cw - w) / 2 else 10f * s
            retangulo.set(x0, topoFaixa + 4f * s, x0 + w, ch - 4f * s)
            canvas.drawBitmap(logo, null, retangulo, desenho)
            inicio = x0 + w + 12f * s
        }
        val mensagem = q.patrocinioTexto.trim()
        if (mensagem.isEmpty()) return
        texto.typeface = negrito
        texto.textSize = 16f * s
        texto.textScaleX = 1f
        texto.textAlign = Paint.Align.LEFT
        texto.color = Color.WHITE
        // Sem fundo: a sombra mantém o texto branco legível sobre qualquer imagem
        texto.setShadowLayer(3f * s, 0f, 1f * s, Color.argb(220, 0, 0, 0))
        val unidade = "$mensagem        •        "
        val passo = texto.measureText(unidade)
        if (passo > 0f) {
            val velocidade = 70f * s // pontos por segundo
            val deslocamento = (System.nanoTime() / 1_000_000_000.0 * velocidade % passo).toFloat()
            val m = texto.fontMetrics
            val linha = ch - altura / 2 - (m.ascent + m.descent) / 2
            canvas.save()
            canvas.clipRect(inicio, topoFaixa, cw, ch)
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
