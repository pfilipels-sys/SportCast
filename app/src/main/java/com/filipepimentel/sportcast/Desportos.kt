package com.filipepimentel.sportcast

/** Como se conta a pontuação de cada desporto. */
enum class TipoPlacar {
    /** Golos: +1 / -1 (futebol, andebol, hóquei em patins). */
    GOLOS,

    /** Pontos de 1, 2 e 3 (basquetebol). */
    BASQUETE,

    /** Pontos por set, com sets ganhos (voleibol). */
    VOLEI,

    /** Pontos, jogos e sets (ténis). */
    TENIS,

    /** Treino: sem placar, só um relógio para controlar o tempo. */
    TREINO,
}

/**
 * As regras de cada desporto: partes, relógio, castigos, faltas e tipos de destaque.
 * Não depende do Android, para poder ser testada à parte.
 */
enum class Desporto(
    val titulo: String,
    val icone: String,
    val placar: TipoPlacar,
    /** Nome de cada parte no marcador. */
    val partes: List<String>,
    /** Nome de cada parte no nome do ficheiro de vídeo. */
    val partesFicheiro: List<String>,
    /** Segundos de cada suspensão temporária (0 = o desporto não tem). */
    val duracaoExclusao: Int,
    val maximoExclusoes: Int,
    /** Texto da ficha de suspensão, por exemplo "2'". */
    val rotuloExclusao: String,
    /** Texto do botão que marca a suspensão. */
    val botaoExclusao: String,
    /** Faltas de equipa por parte (0 = não se contam). Ao atingir o limite avisa-se a equipa. */
    val limiteFaltas: Int,
    val destaques: List<String>,
    /** Vencer N sets para ganhar (só ténis e voleibol). */
    val setsParaVencer: Int = 0,
) {
    FUTEBOL(
        "Futebol", "⚽", TipoPlacar.GOLOS,
        partes = listOf("1ª PARTE", "2ª PARTE", "PROL. 1", "PROL. 2"),
        partesFicheiro = listOf("1ª parte", "2ª parte", "prolongamento 1", "prolongamento 2"),
        duracaoExclusao = 0, maximoExclusoes = 0, rotuloExclusao = "", botaoExclusao = "",
        limiteFaltas = 0,
        destaques = listOf("Golo", "Defesa", "Jogada bonita", "Penálti", "Falta perigosa", "Contra ataque"),
    ),
    ANDEBOL(
        "Andebol", "🤾", TipoPlacar.GOLOS,
        partes = listOf("1ª PARTE", "2ª PARTE", "PROL. 1", "PROL. 2"),
        partesFicheiro = listOf("1ª parte", "2ª parte", "prolongamento 1", "prolongamento 2"),
        duracaoExclusao = 120, maximoExclusoes = 3, rotuloExclusao = "2'", botaoExclusao = "⏱ +2 MIN",
        limiteFaltas = 0,
        destaques = listOf("Contra ataque", "Falha técnica", "Jogada bonita", "7 metros", "Falta perigosa"),
    ),
    HOQUEI_PATINS(
        "Hóquei em patins", "🏒", TipoPlacar.GOLOS,
        partes = listOf("1ª PARTE", "2ª PARTE", "PROL. 1", "PROL. 2"),
        partesFicheiro = listOf("1ª parte", "2ª parte", "prolongamento 1", "prolongamento 2"),
        // Cartão azul: 2 minutos de suspensão
        duracaoExclusao = 120, maximoExclusoes = 3, rotuloExclusao = "2'", botaoExclusao = "🟦 AZUL 2 MIN",
        // A partir da 10.ª falta de equipa em cada parte há livre direto
        limiteFaltas = 10,
        destaques = listOf("Golo", "Defesa", "Jogada bonita", "Livre direto", "Penálti", "Contra ataque"),
    ),
    BASQUETEBOL(
        "Basquetebol", "🏀", TipoPlacar.BASQUETE,
        partes = listOf("1º Q", "2º Q", "3º Q", "4º Q", "PROL. 1", "PROL. 2", "PROL. 3"),
        partesFicheiro = listOf("1 quarto", "2 quarto", "3 quarto", "4 quarto", "prolongamento 1", "prolongamento 2", "prolongamento 3"),
        duracaoExclusao = 0, maximoExclusoes = 0, rotuloExclusao = "", botaoExclusao = "",
        // A partir da 5.ª falta de equipa em cada quarto há lances livres
        limiteFaltas = 5,
        destaques = listOf("Afundanço", "Triplo", "Roubo de bola", "Desarme", "Jogada bonita", "Contra ataque"),
    ),
    VOLEIBOL(
        "Voleibol", "🏐", TipoPlacar.VOLEI,
        partes = listOf("SET 1", "SET 2", "SET 3", "SET 4", "SET 5"),
        partesFicheiro = listOf("set 1", "set 2", "set 3", "set 4", "set 5"),
        duracaoExclusao = 0, maximoExclusoes = 0, rotuloExclusao = "", botaoExclusao = "",
        limiteFaltas = 0,
        destaques = listOf("Ataque", "Bloco", "Ás", "Defesa", "Jogada bonita"),
        setsParaVencer = 3,
    ),
    TENIS(
        "Ténis", "🎾", TipoPlacar.TENIS,
        partes = listOf("SET 1", "SET 2", "SET 3", "SET 4", "SET 5"),
        partesFicheiro = listOf("set 1", "set 2", "set 3", "set 4", "set 5"),
        duracaoExclusao = 0, maximoExclusoes = 0, rotuloExclusao = "", botaoExclusao = "",
        limiteFaltas = 0,
        destaques = listOf("Ás", "Winner", "Troca longa", "Break", "Jogada bonita"),
        setsParaVencer = 2,
    ),
    TREINO(
        "Treino", "🏋", TipoPlacar.TREINO,
        partes = listOf("TREINO"),
        partesFicheiro = listOf("treino"),
        duracaoExclusao = 0, maximoExclusoes = 0, rotuloExclusao = "", botaoExclusao = "",
        limiteFaltas = 0,
        destaques = listOf("Boa execução", "Correção", "Esforço", "Exercício", "Jogada bonita"),
    );

    /** Só os desportos de golos e de pontos corridos têm cronómetro. */
    val temRelogio get() = placar == TipoPlacar.GOLOS || placar == TipoPlacar.BASQUETE || placar == TipoPlacar.TREINO

    /** No treino não há equipas nem placar: só o relógio. */
    val soRelogio get() = placar == TipoPlacar.TREINO
    val temExclusoes get() = duracaoExclusao > 0
    val temFaltas get() = limiteFaltas > 0
    val porSets get() = placar == TipoPlacar.VOLEI || placar == TipoPlacar.TENIS

    /** Número do set (ou da parte) para onde se passa depois de um set. */
    val ultimaParte get() = partes.lastIndex

    companion object {
        /** A ordem em que os desportos aparecem no menu. */
        val MENU = listOf(TENIS, FUTEBOL, ANDEBOL, VOLEIBOL, HOQUEI_PATINS, BASQUETEBOL, TREINO)

        fun porNome(nome: String?): Desporto = entries.firstOrNull { it.name == nome } ?: ANDEBOL
    }
}
