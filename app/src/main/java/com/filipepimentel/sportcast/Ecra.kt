package com.filipepimentel.sportcast

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.camera.view.PreviewView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** 70% da opacidade normal (de 0 a 255). */
/** Transparência por defeito do fundo dos botões, em %. */
const val TRANSPARENCIA_DOS_BOTOES = 70

/** O que os botões do ecrã principal pedem à aplicação. */
interface Acoes {
    fun gravar()
    fun som()
    fun parte()
    fun opcoes()
    fun equipas()
    fun comando()
    fun destaque()
    fun verDestaques()
    fun zoom()
    fun golo(lado: Lado, diferenca: Int)
    fun excluir(lado: Lado)
    fun anularExclusao(lado: Lado, indice: Int)
    fun tempo()
    fun reiniciarTempo()
    fun mostrarOuEsconder()
    /** Faltas de equipa (basquetebol, hóquei em patins). */
    fun faltas(lado: Lado, diferenca: Int)
    /** Ténis: troca quem serve. */
    fun servico()
    /** Abre o menu para mudar de desporto. */
    fun desportos()
}

/** O ecrã principal, ao baixo ([deitado]) ou ao alto. */
class Ecra(private val contexto: Context, val deitado: Boolean, private val acoes: Acoes) {
    val raiz = FrameLayout(contexto).apply { setBackgroundColor(Color.BLACK) }
    val imagem = PreviewView(contexto).apply { scaleType = PreviewView.ScaleType.FIT_CENTER }
    private val comandos = FrameLayout(contexto)
    private val escondiveis = mutableListOf<View>()
    private var blocosEquipa: List<View> = emptyList()

    val botaoGravar = contexto.botaoRedondo("REC", "gravar", VERMELHO) { acoes.gravar() }.apply { textSize = 13f }
    val botaoSom = contexto.botao("🎤", "som") { acoes.som() }.apply { quadrado(); pintarNeon() }
    /** Hexágono no canto; fica verde enquanto há um comando remoto ligado. */
    val botaoOpcoes = contexto.botao("", "opcoes") { acoes.opcoes() }.apply {
        quadrado()
        pintarNeon()
        contentDescription = "Opções"
        contexto.getDrawable(R.drawable.ic_opcoes)?.let {
            imagemCentrada(it, 32)
        }
    }
    /** Marca de água com o zoom: só existe no ecrã, o marcador gravado não a desenha. */
    val textoZoom = TextView(contexto).apply {
        tag = "zoom"
        setTextColor(0x66FFFFFF)
        textSize = 40f
        gravity = Gravity.CENTER
        setShadowLayer(8f, 0f, 0f, 0x88000000.toInt())
        isClickable = false
        isFocusable = false
        alpha = 0f
    }
    private val esconderZoom = Runnable { textoZoom.animate().alpha(0f).setDuration(400).start() }

    /** Mostra o zoom como marca de água enquanto se mexe nele e esconde-o logo a seguir. */
    fun mostrarZoom(texto: String) {
        textoZoom.text = texto
        textoZoom.animate().cancel()
        textoZoom.alpha = 1f
        textoZoom.removeCallbacks(esconderZoom)
        textoZoom.postDelayed(esconderZoom, 1200)
    }
    val botaoParte = contexto.botao("", "parte") { acoes.parte() }.apply { pintarNeon(); estiloNeon() }
    val botaoDestaque = contexto.botao("★ DESTAQUE", "destaque", AMARELO) { acoes.destaque() }.apply {
        pintarNeon(ouro = true)
        estiloNeon()
    }
    val botaoDestaques = contexto.botao("", "destaques") { acoes.verDestaques() }.apply { pintarNeon(); estiloNeon() }
    val botaoTempo = contexto.botaoRedondo("▶", "tempo", VERDE) { acoes.tempo() }.apply { textSize = 24f }
    /** Menu de desportos: mostra o ícone e o nome do desporto em curso. */
    val botaoDesporto = contexto.botao("", "desporto") { acoes.desportos() }.apply { quadrado(); pintarNeon() }
    private val botaoServico = contexto.botao("🎾 SERVIÇO", "servico") { acoes.servico() }
    private val botaoReiniciar = contexto.botao("↺", "reiniciar") { acoes.reiniciarTempo() }
    private var desporto = Desporto.ANDEBOL
    private var adaptado = false

    /** Os botões de cada equipa que mudam de um desporto para outro. */
    private class Controlos(
        val mais: TextView, val menos: TextView, val mais2: TextView, val mais3: TextView,
        val excluir: TextView, val faltas: TextView, val lista: LinearLayout,
    )
    private val controlos = mutableMapOf<Lado, Controlos>()

    val golosCasa: TextView get() = controlos.getValue(Lado.CASA).mais
    val golosFora: TextView get() = controlos.getValue(Lado.FORA).mais

    val textoAviso = TextView(contexto).apply {
        tag = "aviso"
        setTextColor(Color.WHITE)
        textSize = 15f
        gravity = Gravity.CENTER
    }
    val botaoVer = contexto.botao("▶ Ver", "ver-video", ACENTO) {}
    val botaoPartilhar = contexto.botao("📤 Partilhar", "partilhar-video", ACENTO) {}
    val accoesDoAviso: LinearLayout = contexto.linha(
        botaoVer, botaoPartilhar, contexto.botao("Fechar", "fechar-aviso") { aviso.visibility = View.GONE },
    )
    val aviso: LinearLayout = contexto.coluna(Gravity.CENTER_HORIZONTAL, textoAviso, accoesDoAviso).apply {
        setPadding(contexto.dp(18), contexto.dp(12), contexto.dp(18), contexto.dp(12))
        pintar(0xF20F172A.toInt())
        visibility = View.GONE
    }

    init {
        raiz.addView(imagem, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        raiz.addView(comandos, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        // Afasta os botões do recorte da câmara frontal
        ViewCompat.setOnApplyWindowInsetsListener(comandos) { v, insets ->
            val m = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            v.setPadding(m.left, m.top, m.right, m.bottom)
            insets
        }

        // Em cima, à direita: três botões em coluna (⚙ primeiro) e, à esquerda deles, a linha da parte e dos destaques
        val colunaTopo = contexto.coluna(Gravity.END, botaoOpcoes, botaoDesporto, botaoSom)
        val linhaTopo = contexto.linha(botaoParte, botaoDestaques, botaoDestaque)
        val topo = LinearLayout(contexto).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            addView(linhaTopo, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            addView(colunaTopo, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
        comandos.addView(topo, no(Gravity.TOP or Gravity.END))
        comandos.addView(textoZoom, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))

        val blocoCasa = equipa(Lado.CASA)
        val blocoFora = equipa(Lado.FORA)
        val reiniciar = botaoReiniciar
        val olho = contexto.botao("👁", "olho") { acoes.mostrarOuEsconder() }
        // Numa só linha, para não tapar o marcador quando está em baixo
        val centro = contexto.linha(reiniciar, botaoServico, botaoGravar, botaoTempo, olho)

        if (deitado) {
            comandos.addView(blocoCasa, no(Gravity.BOTTOM or Gravity.START))
            comandos.addView(blocoFora, no(Gravity.BOTTOM or Gravity.END))
            comandos.addView(centro, no(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        } else {
            val lados = FrameLayout(contexto)
            lados.addView(blocoCasa, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.START))
            lados.addView(blocoFora, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.END))
            val baixo = LinearLayout(contexto).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(centro, contexto.margens())
                addView(lados, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
            comandos.addView(
                baixo,
                FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply {
                    setMargins(contexto.dp(8), 0, contexto.dp(8), contexto.dp(8))
                },
            )
        }
        blocosEquipa = listOf(blocoCasa, blocoFora)
        escondiveis.addAll(listOf(topo, blocoCasa, blocoFora, botaoGravar, botaoTempo, reiniciar, botaoServico))
        raiz.addView(
            aviso,
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER).apply {
                setMargins(contexto.dp(16), contexto.dp(16), contexto.dp(16), contexto.dp(16))
            },
        )
    }

    private fun no(local: Int) = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, local).apply {
        val m = contexto.dp(8)
        setMargins(m, m, m, m)
    }

    /** Pontuação, faltas e exclusões de uma equipa; o que se vê depende do desporto (ver [adaptar]). */
    private fun equipa(lado: Lado): View {
        val nome = lado.name.lowercase()
        val casa = lado == Lado.CASA
        val lista = LinearLayout(contexto).apply { orientation = LinearLayout.VERTICAL }
        val excluir = contexto.botao("⏱ +2 MIN", "excluir-$nome", AMARELO) { acoes.excluir(lado) }
        val faltas = contexto.botao("＋ FALTA", "falta-$nome") { acoes.faltas(lado, 1) }.apply {
            setOnLongClickListener { acoes.faltas(lado, -1); true }
        }
        val mais = contexto.botao("+1", "mais-$nome") { acoes.golo(lado, 1) }.apply {
            minWidth = contexto.dp(110)
            minHeight = contexto.dp(64)
        }
        val menos = contexto.botao("-1", "menos-$nome") { acoes.golo(lado, -1) }.apply {
            minHeight = contexto.dp(64)
        }
        // Basquetebol: cestos de 2 e de 3 pontos
        val mais2 = contexto.botao("+2", "mais2-$nome") { acoes.golo(lado, 2) }.apply { minHeight = contexto.dp(48) }
        val mais3 = contexto.botao("+3", "mais3-$nome") { acoes.golo(lado, 3) }.apply { minHeight = contexto.dp(48) }
        val teclas = if (casa) contexto.linha(mais, menos) else contexto.linha(menos, mais)
        val cestos = contexto.linha(mais2, mais3)
        controlos[lado] = Controlos(mais, menos, mais2, mais3, excluir, faltas, lista)
        return contexto.coluna(if (casa) Gravity.START else Gravity.END, lista, excluir, faltas, cestos, teclas)
    }

    /** Põe o ecrã de acordo com as regras do desporto: relógio, exclusões, faltas, cestos, serviço… */
    fun adaptar(novo: Desporto) {
        if (adaptado && novo == desporto) return
        adaptado = true
        desporto = novo
        fun ver(sim: Boolean) = if (sim) View.VISIBLE else View.GONE
        for (c in controlos.values) {
            c.excluir.visibility = ver(novo.temExclusoes)
            if (novo.temExclusoes) c.excluir.text = novo.botaoExclusao
            c.faltas.visibility = ver(novo.temFaltas)
            val cestos = novo.placar == TipoPlacar.BASQUETE
            c.mais2.visibility = ver(cestos)
            c.mais3.visibility = ver(cestos)
            c.lista.visibility = ver(novo.temExclusoes)
            // Voleibol e ténis: um ponto de cada vez, e o "-" desfaz o último
            c.menos.text = if (novo.porSets) "↶" else "-1"
        }
        botaoParte.visibility = ver(!novo.porSets && !novo.soRelogio)
        botaoServico.visibility = ver(novo.placar == TipoPlacar.TENIS)
        // A imagem do desporto no lugar do emoji; ao alto só a imagem, para poupar espaço
        botaoDesporto.text = ""
        botaoDesporto.contentDescription = novo.titulo
        if (Paleta.estiloIcones == 6) {
            // Miniatura da fotografia do desporto, quadrada e de cantos redondos
            val lado = contexto.dp(48)
            val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
            val b = android.graphics.BitmapFactory.decodeResource(contexto.resources, EcraDesportos.fotoReal(novo), o)
            if (b != null) {
                val q = minOf(b.width, b.height)
                val corte = android.graphics.Bitmap.createBitmap(b, (b.width - q) / 2, (b.height - q) / 2, q, q)
                val foto = androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(
                    contexto.resources, android.graphics.Bitmap.createScaledBitmap(corte, lado, lado, true),
                ).apply { cornerRadius = contexto.dp(11).toFloat() }
                botaoDesporto.imagemCentrada(foto, 48)
            }
        } else if (Paleta.estiloIcones == 0) {
            contexto.getDrawable(EcraDesportos.icone(novo))?.let {
                botaoDesporto.imagemCentrada(it, 38)
            }
        } else {
            botaoDesporto.setCompoundDrawablesRelative(null, null, null, null)
            botaoDesporto.text = novo.icone
            botaoDesporto.textSize = if (Paleta.estiloIcones == 5) 30f else 24f
            botaoDesporto.gravity = Gravity.CENTER
        }
        botaoDesporto.compoundDrawablePadding = 0
        aplicarVisibilidade()
    }

    /** O texto do botão de pontuar: "+1", "+1" nos golos, "PONTO" nos desportos por sets. */
    fun textoDePontuar(): String = if (desporto.porSets) "PONTO" else "+1"

    fun mostrarExclusoes(lado: Lado, segundos: List<Int>) {
        val caixa = controlos.getValue(lado).lista
        while (caixa.childCount > segundos.size) caixa.removeViewAt(caixa.childCount - 1)
        while (caixa.childCount < segundos.size) {
            val indice = caixa.childCount
            val ficha = contexto.botao("", "exclusao-${lado.name.lowercase()}-$indice", AMARELO) {
                acoes.anularExclusao(lado, indice)
            }
            ficha.minHeight = contexto.dp(30)
            ficha.textSize = 12f
            caixa.addView(ficha, contexto.margens())
        }
        segundos.forEachIndexed { i, s ->
            (caixa.getChildAt(i) as TextView).text = "${desporto.rotuloExclusao} ${Jogo.formatar(s)}  ✕"
        }
    }

    /**
     * Deixa o fundo dos botões com 70% de transparência, para se ver o jogo por trás; o texto
     * fica como está. Chama-se depois de os pintar, porque pintar cria um fundo novo.
     */
    fun suavizar(transparencia: Int, vista: View = comandos) {
        val fundo = vista.background
        val alfa = ((100 - transparencia.coerceIn(0, 100)) * 255 / 100.0).toInt()
        // Nos botões néon só o miolo fica transparente; o contorno mantém-se
        if (fundo is android.graphics.drawable.LayerDrawable) fundo.getDrawable(1).alpha = alfa else fundo?.alpha = alfa
        if (vista is ViewGroup) for (i in 0 until vista.childCount) suavizar(transparencia, vista.getChildAt(i))
    }

    private var comandosVisiveis = true
    private var apresentando = false

    /** Esconde os botões para se ver a imagem toda; o 👁 volta a mostrá-los. */
    fun mostrarComandos(visiveis: Boolean) {
        comandosVisiveis = visiveis
        aplicarVisibilidade()
    }

    /** Enquanto os jogadores são apresentados ficam só os botões de gravar e iniciar. */
    fun apresentar(sim: Boolean) {
        if (apresentando == sim) return
        apresentando = sim
        aplicarVisibilidade()
    }

    private fun aplicarVisibilidade() {
        for (v in escondiveis) {
            val essencial = v === botaoGravar || v === botaoTempo
            // O que o desporto não usa não ocupa espaço (sem cronómetro, sem serviço)
            val naoUsa = (!desporto.temRelogio && (v === botaoTempo || v === botaoReiniciar)) ||
                (v === botaoServico && desporto.placar != TipoPlacar.TENIS) ||
                (desporto.soRelogio && blocosEquipa.any { it === v })
            v.visibility = when {
                naoUsa -> View.GONE
                comandosVisiveis && (essencial || !apresentando) -> View.VISIBLE
                else -> View.INVISIBLE
            }
        }
    }
}

/** Letra itálica e mais larga dos botões do topo, como no logótipo. */
private fun TextView.estiloNeon() {
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT_BOLD, android.graphics.Typeface.BOLD_ITALIC)
    setPadding(context.dp(12), 0, context.dp(12), 0)
    minHeight = context.dp(56)
}
