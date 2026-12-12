package com.filipepimentel.sportcast

/** As regras do jogo. Não depende do Android, para poder ser testada à parte. */

enum class Lado {
    CASA, FORA;

    val oposto get() = if (this == CASA) FORA else CASA
}

class Equipa(var nome: String, var cor: Int) {
    /** Golos (futebol, andebol, hóquei), pontos (basquetebol, voleibol) ou jogos do set (ténis). */
    var golos = 0
    /** Sets ganhos (voleibol e ténis). */
    var sets = 0
    /** Ténis: pontos já ganhos no jogo (ou no tie-break) em curso, em contagem simples. */
    var pontos = 0
    /** Faltas de equipa na parte atual (basquetebol e hóquei em patins). */
    var faltas = 0
    /** Logótipo em texto ("data:image/png;base64,…") ou vazio. */
    var logo = ""
    /** Segundos que faltam a cada exclusão ativa. */
    var exclusoes: List<Int> = emptyList()
}

/** Cópia imutável do jogo, lida pela linha de execução que desenha o vídeo. */
data class Quadro(
    val nomeCasa: String,
    val nomeFora: String,
    val corCasa: Int,
    val corFora: Int,
    val golosCasa: Int,
    val golosFora: Int,
    val parte: String,
    val tempo: String,
    val exclusoesCasa: List<Int>,
    val exclusoesFora: List<Int>,
    val posicao: Posicao,
    val logoCasa: String = "",
    val logoFora: String = "",
    val mostrarEmblema: Boolean = true,
    /** Jogadores a anunciar ao lado do vídeo, até o jogo começar. */
    val apresentacao: Apresentacao? = null,
    /** Rodapé do patrocinador: texto a rolar e logótipo ao lado (vazios = sem rodapé). */
    val patrocinioTexto: String = "",
    val patrocinioLogo: String = "",
    /** Estilo do marcador no vídeo (ver [TemaMarcador]). */
    val tema: Int = 0,
    /** Os números de cada equipa, da esquerda para a direita (sets, jogos, pontos…). */
    val colunasCasa: List<String> = listOf(golosCasa.toString()),
    val colunasFora: List<String> = listOf(golosFora.toString()),
    /** Falso nos desportos sem cronómetro: no centro aparece o resultado dos sets já jogados. */
    val mostrarRelogio: Boolean = true,
    val historico: String = "",
    /** Faltas de equipa (-1 = o desporto não as conta) e o número a partir do qual ficam a vermelho. */
    val faltasCasa: Int = -1,
    val faltasFora: Int = -1,
    val limiteFaltas: Int = 0,
    /** Texto da ficha de suspensão, por exemplo "2'". */
    val rotuloExclusao: String = "2'",
    /** Treino: só se desenha o relógio, sem equipas nem resultado. */
    val soRelogio: Boolean = false,
    /** Última equipa a marcar (0 = ninguém, 1 = casa, 2 = fora) e quando (SystemClock.elapsedRealtime): o marcador pisca. */
    val golo: Int = 0,
    val goloEm: Long = 0L,
    /** Rodapé do patrocinador: tema (0 néon, 1 transparente) e velocidade (0 lenta, 1 normal, 2 rápida). */
    val patrocinioTema: Int = 0,
    val patrocinioVelocidade: Int = 1,
    /** Marca de água do golo (null = desligada). */
    val marcaGolo: MarcaGolo? = null,
    /** Palavra da marca de água ao centro: GOLO!, CESTO! ou PONTO!. */
    val palavraGolo: String = "GOLO!",
)

/** Posição (0 canto, 1 centro com "GOLO!"), tamanho (0 a 2) e opacidade em % da marca de água do golo. */
data class MarcaGolo(val posicao: Int, val tamanho: Int, val opacidade: Int, val animacao: Int = 0)

/** Os jogadores de cada equipa, mostrados ao lado quando começa a gravação da 1.ª parte. */
data class Apresentacao(val casa: List<Jogador>, val fora: List<Jogador>)

enum class Posicao(val titulo: String) {
    CIMA_ESQUERDA("Em cima, à esquerda"),
    CIMA_CENTRO("Em cima, ao centro"),
    CIMA_DIREITA("Em cima, à direita"),
    BAIXO_ESQUERDA("Em baixo, à esquerda"),
    BAIXO_CENTRO("Em baixo, ao centro");

    val emBaixo get() = this == BAIXO_ESQUERDA || this == BAIXO_CENTRO
}

/** Estatística de um jogador: golos, exclusões, amarelos, vermelhos e faltas. */
class EstatisticaJogador {
    var golos = 0
    var exclusoes = 0
    var amarelos = 0
    var vermelhos = 0
    var faltas = 0
}

/** Uma ação já feita num jogador, para o botão "Anular último". */
data class AcaoJogador(val lado: Lado, val numero: String, val tipo: String, val diferenca: Int = 1)

class Jogo {
    /** Estatística por jogador do jogo em curso (chave = lado + número da camisola). */
    val estatisticas = mutableMapOf<String, EstatisticaJogador>()
    val acoesJogadores = ArrayDeque<AcaoJogador>()

    fun estatistica(lado: Lado, numero: String) =
        estatisticas.getOrPut("${lado.name}|$numero") { EstatisticaJogador() }

    companion object {
        const val MAXIMO_NOME = 10
        private val PROIBIDOS = Regex("[\\\\/:*?\"<>|\\x00-\\x1f]")

        fun formatar(total: Int): String =
            "${(total / 60).toString().padStart(2, '0')}:${(total % 60).toString().padStart(2, '0')}"

        /** Pontos do ténis dentro de um jogo normal. */
        private val PONTOS_TENIS = listOf("0", "15", "30", "40")
    }

    /** Estado de um ponto, guardado para o poder desfazer (ténis e voleibol). */
    private data class Foto(
        val golos: List<Int>, val sets: List<Int>, val pontos: List<Int>,
        val parte: Int, val historico: List<String>, val tiebreak: Boolean,
        val servidor: Lado, val inicioTb: Lado, val terminado: Lado?,
    )

    val casa = Equipa("CASFM", 0xFF1D4ED8.toInt())
    val fora = Equipa("FORA", 0xFFDC2626.toInt())
    var desporto = Desporto.ANDEBOL
        private set
    var parte = 0
    var segundos = 0
    var posicao = Posicao.CIMA_ESQUERDA
    var mostrarEmblema = true
    /** Treino: o relógio conta a descer até zero (o tempo inicial acerta-se nas Definições). */
    var treinoDescer = false
    var aContar = false
        private set
    private var ultimoMs = 0L
    private var restoMs = 0L

    /** Resultado de cada set já jogado, por exemplo "6-4" ou "25-21" (casa-fora). */
    var historico: List<String> = emptyList()
    /** Ténis: a jogar-se um tie-break. */
    var tiebreak = false
    /** Ténis: quem serve no jogo atual; no tie-break, quem serviu o primeiro ponto está em [inicioTb]. */
    var servidor = Lado.CASA
    var inicioTb = Lado.CASA
    /** Quem ganhou o encontro (ténis e voleibol), ou nulo se ainda está a decorrer. */
    var terminado: Lado? = null
    private val desfazer = ArrayDeque<Foto>()

    val partes get() = desporto.partes

    fun equipa(lado: Lado) = if (lado == Lado.CASA) casa else fora

    private fun equipas() = listOf(casa, fora)

    /** Muda de desporto e começa um jogo novo. Os nomes, as cores e os logótipos das equipas mantêm-se. */
    fun mudarDesporto(novo: Desporto) {
        desporto = novo
        novoJogo()
    }

    /** Só para repor o desporto guardado: não mexe no resto do jogo. */
    fun restaurarDesporto(guardado: Desporto) {
        desporto = guardado
    }

    /** Acerta o cronómetro pelo relógio. Devolve true se passou pelo menos um segundo. */
    fun sincronizar(agora: Long): Boolean {
        if (!aContar) return false
        restoMs += maxOf(0L, agora - ultimoMs)
        ultimoMs = agora
        val passados = (restoMs / 1000).toInt()
        if (passados == 0) return false
        restoMs -= passados * 1000L
        if (treinoDescer && desporto.soRelogio) {
            segundos = maxOf(0, segundos - passados)
            if (segundos == 0) aContar = false
        } else {
            segundos += passados
        }
        for (e in equipas()) {
            e.exclusoes = e.exclusoes.map { it - passados }.filter { it > 0 }
        }
        return true
    }

    fun iniciar(agora: Long) {
        if (aContar || !desporto.temRelogio) return
        ultimoMs = agora
        aContar = true
    }

    fun pausar(agora: Long) {
        sincronizar(agora)
        aContar = false
    }

    fun alternar(agora: Long) = if (aContar) pausar(agora) else iniciar(agora)

    fun reiniciarTempo() {
        aContar = false
        segundos = 0
        restoMs = 0
    }

    /** Acerta o cronómetro à mão (tempo inicial). */
    fun definirTempo(total: Int, agora: Long) {
        segundos = maxOf(0, total)
        restoMs = 0
        ultimoMs = agora
    }

    /**
     * Pontuação: +1 ou -1 nos golos; +1, +2 ou +3 no basquetebol. No voleibol e no ténis cada
     * ponto ganho passa pelas regras do set (e -1 desfaz o último ponto).
     */
    fun golo(lado: Lado, diferenca: Int) {
        when (desporto.placar) {
            TipoPlacar.GOLOS, TipoPlacar.BASQUETE, TipoPlacar.TREINO -> {
                val e = equipa(lado)
                e.golos = maxOf(0, e.golos + diferenca)
            }
            TipoPlacar.VOLEI, TipoPlacar.TENIS ->
                if (diferenca > 0) ponto(lado) else desfazerPonto()
        }
    }

    /** O número que representa a equipa no nome do vídeo: golos ou, por sets, os sets ganhos. */
    fun resultado(lado: Lado): Int = if (desporto.porSets) equipa(lado).sets else equipa(lado).golos

    // ---------- Faltas de equipa ----------

    fun falta(lado: Lado, diferenca: Int) {
        if (!desporto.temFaltas) return
        val e = equipa(lado)
        e.faltas = maxOf(0, e.faltas + diferenca)
    }

    // ---------- Voleibol e ténis ----------

    private fun guardarFoto() {
        desfazer.addLast(
            Foto(
                equipas().map { it.golos }, equipas().map { it.sets }, equipas().map { it.pontos },
                parte, historico, tiebreak, servidor, inicioTb, terminado,
            ),
        )
        while (desfazer.size > 60) desfazer.removeFirst()
    }

    val podeDesfazer get() = desfazer.isNotEmpty()

    /** Volta ao ponto anterior (o último ponto marcado, mesmo que tenha fechado um jogo ou um set). */
    fun desfazerPonto() {
        val f = desfazer.removeLastOrNull() ?: return
        equipas().forEachIndexed { i, e ->
            e.golos = f.golos[i]
            e.sets = f.sets[i]
            e.pontos = f.pontos[i]
        }
        parte = f.parte
        historico = f.historico
        tiebreak = f.tiebreak
        servidor = f.servidor
        inicioTb = f.inicioTb
        terminado = f.terminado
    }

    /** Marca um ponto para [lado] segundo as regras do voleibol ou do ténis. */
    fun ponto(lado: Lado) {
        if (!desporto.porSets || terminado != null) return
        guardarFoto()
        if (desporto.placar == TipoPlacar.VOLEI) pontoVolei(lado) else pontoTenis(lado)
    }

    /** Pontos que decidem o set: 25 (15 no set decisivo), com 2 de diferença. */
    private fun alvoDoSet() = if (parte >= 2 * desporto.setsParaVencer - 2) 15 else 25

    private fun pontoVolei(lado: Lado) {
        val e = equipa(lado)
        val outra = equipa(lado.oposto)
        e.golos++
        if (e.golos >= alvoDoSet() && e.golos - outra.golos >= 2) fecharSet(lado)
    }

    private fun pontoTenis(lado: Lado) {
        val e = equipa(lado)
        val outra = equipa(lado.oposto)
        e.pontos++
        val ganhou = if (tiebreak) e.pontos >= 7 && e.pontos - outra.pontos >= 2
        else e.pontos >= 4 && e.pontos - outra.pontos >= 2
        if (ganhou) ganharJogo(lado)
    }

    private fun ganharJogo(lado: Lado) {
        val e = equipa(lado)
        val outra = equipa(lado.oposto)
        val eraTiebreak = tiebreak
        e.golos++
        casa.pontos = 0
        fora.pontos = 0
        if (!eraTiebreak) servidor = servidor.oposto
        val setGanho = eraTiebreak || (e.golos >= 6 && e.golos - outra.golos >= 2)
        if (setGanho) {
            fecharSet(lado)
            if (eraTiebreak) {
                tiebreak = false
                // Quem recebeu o primeiro ponto do tie-break serve a seguir
                servidor = inicioTb.oposto
            }
        } else if (casa.golos == 6 && fora.golos == 6) {
            tiebreak = true
            inicioTb = servidor
        }
    }

    /** Fecha o set: guarda o resultado e dá o set a [lado]; se já ganhou o encontro, fica o resultado final. */
    private fun fecharSet(lado: Lado) {
        historico = historico + "${casa.golos}-${fora.golos}"
        val e = equipa(lado)
        e.sets++
        if (e.sets >= desporto.setsParaVencer) {
            terminado = lado
        } else {
            casa.golos = 0
            fora.golos = 0
            if (parte < partes.lastIndex) parte++
        }
    }

    /** Quem serve neste momento (ténis). */
    fun servidorAgora(): Lado {
        if (!tiebreak) return servidor
        val jogados = casa.pontos + fora.pontos
        return if (((jogados + 1) / 2) % 2 == 0) inicioTb else inicioTb.oposto
    }

    /** Escolha manual de quem serve (ténis). */
    fun trocarServico() {
        servidor = servidor.oposto
        if (tiebreak) inicioTb = inicioTb.oposto
    }

    /** O que se vê nos pontos do jogo em curso: 0, 15, 30, 40, AD; no tie-break, o número. */
    private fun textoDoPonto(lado: Lado): String {
        val e = equipa(lado)
        val outra = equipa(lado.oposto)
        if (tiebreak) return e.pontos.toString()
        if (e.pontos >= 3 && outra.pontos >= 3) return if (e.pontos > outra.pontos) "AD" else "40"
        return PONTOS_TENIS[minOf(e.pontos, 3)]
    }

    private fun colunas(lado: Lado): List<String> {
        val e = equipa(lado)
        return when (desporto.placar) {
            TipoPlacar.GOLOS, TipoPlacar.BASQUETE, TipoPlacar.TREINO -> listOf(e.golos.toString())
            TipoPlacar.VOLEI -> listOf(e.sets.toString(), e.golos.toString())
            TipoPlacar.TENIS -> listOf(e.sets.toString(), e.golos.toString(), textoDoPonto(lado))
        }
    }

    // ---------- Exclusões ----------

    /** Marca uma exclusão e para o cronómetro: só volta a contar com "Retomar". */
    fun excluir(lado: Lado, agora: Long): Boolean {
        if (!desporto.temExclusoes) return false
        sincronizar(agora) // o tempo já decorrido não conta para a nova exclusão
        val e = equipa(lado)
        if (e.exclusoes.size >= desporto.maximoExclusoes) return false
        e.exclusoes = e.exclusoes + desporto.duracaoExclusao
        pausar(agora)
        return true
    }

    fun anularExclusao(lado: Lado, indice: Int) {
        val e = equipa(lado)
        e.exclusoes = e.exclusoes.filterIndexed { i, _ -> i != indice }
    }

    // ---------- Partes e jogo novo ----------

    fun proximaParte() {
        parte = (parte + 1) % partes.size
        // As faltas de equipa contam-se por parte
        for (e in equipas()) e.faltas = 0
    }

    fun novoJogo() {
        estatisticas.clear()
        acoesJogadores.clear()
        reiniciarTempo()
        parte = 0
        for (e in equipas()) {
            e.golos = 0
            e.sets = 0
            e.pontos = 0
            e.faltas = 0
            e.exclusoes = emptyList()
        }
        historico = emptyList()
        tiebreak = false
        servidor = Lado.CASA
        inicioTb = Lado.CASA
        terminado = null
        desfazer.clear()
    }

    /** Nome do vídeo, por exemplo "CASFM 23 - GARRETT 20 1ª parte". */
    private fun limpar(nome: String) = nome.replace(PROIBIDOS, "").trimStart('.').trim()

    fun nomeFicheiro(): String {
        return "${limpar(casa.nome)} ${resultado(Lado.CASA)} - ${limpar(fora.nome)} ${resultado(Lado.FORA)} ${desporto.partesFicheiro[parte]}".trim()
    }

    /** O texto que está em cima do cronómetro no centro do marcador. */
    private fun etiquetaDaParte(): String = when {
        terminado != null -> "FIM"
        tiebreak -> partes[parte] + " TB"
        else -> partes[parte]
    }

    fun quadro(): Quadro {
        val dono = servidorAgora().takeIf { desporto.placar == TipoPlacar.TENIS && terminado == null }
        fun nome(lado: Lado) = (if (dono == lado) "● " else "") + equipa(lado).nome
        val faltas = desporto.temFaltas
        return Quadro(
            nome(Lado.CASA), nome(Lado.FORA), casa.cor, fora.cor, casa.golos, fora.golos,
            etiquetaDaParte(), formatar(segundos), casa.exclusoes, fora.exclusoes, posicao,
            casa.logo, fora.logo, mostrarEmblema,
            colunasCasa = colunas(Lado.CASA),
            colunasFora = colunas(Lado.FORA),
            mostrarRelogio = desporto.temRelogio,
            historico = historico.joinToString("  "),
            faltasCasa = if (faltas) casa.faltas else -1,
            faltasFora = if (faltas) fora.faltas else -1,
            limiteFaltas = desporto.limiteFaltas,
            rotuloExclusao = desporto.rotuloExclusao,
            soRelogio = desporto.soRelogio,
        )
    }

    /** Nome do vídeo de um destaque, por exemplo "Lusitanos vs CASFM 12-10 Contra ataque". */
    fun nomeDestaque(tipo: String? = null): String =
        "${limpar(casa.nome)} vs ${limpar(fora.nome)} ${resultado(Lado.CASA)}-${resultado(Lado.FORA)} ${tipo ?: "Destaque"}".trim()
}
