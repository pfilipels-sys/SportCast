package com.filipepimentel.sportcast

import android.content.Context

enum class Proporcao(val titulo: String) {
    AUTOMATICA("Automática (ecrã inteiro)"),
    HORIZONTAL("16:9 ao baixo"),
    VERTICAL("9:16 ao alto"),
}

data class Definicoes(
    var qualidade: String = "720",
    var proporcao: Proporcao = Proporcao.AUTOMATICA,
    var destaques: Boolean = true,
    var avisarVersoes: Boolean = true,
    var transparenciaBotoes: Int = TRANSPARENCIA_DOS_BOTOES,
    var patrocinioTexto: String = "",
    var patrocinioLogo: String = "",
    var tema: Int = 0,
    var patrocinioTema: Int = 0,
    var patrocinioVelocidade: Int = 1,
    var marcaGolo: Boolean = false,
    var marcaGoloPosicao: Int = 0,
    var marcaGoloTamanho: Int = 1,
    var marcaGoloOpacidade: Int = 85,
    /** 0 escuro, 1 claro, 2 como o telemóvel. */
    var modo: Int = 0,
    var estiloBotoes: Int = 0,
    var estiloIcones: Int = 0,
    /** Animação do logótipo ao marcar: 0 nenhuma, 1 salto, 2 pulso com ondas, 3 entra e gira. */
    var marcaGoloAnimacao: Int = 1,
    var golosLogo: Int = 0,
    /** Índice do tipo de letra (0 = padrão) e tamanhos (0 pequeno, 1 normal, 2 grande, 3 muito grande). */
    var tipoLetra: Int = 0,
    var letraLista: Int = 1,
    var letraDentro: Int = 1,
)

/** Guarda o jogo e as opções no telemóvel. */
class Memoria(contexto: Context) {
    private val dados = contexto.getSharedPreferences("jogo", Context.MODE_PRIVATE)

    fun guardar(jogo: Jogo, definicoes: Definicoes) {
        val e = dados.edit()
        for ((chave, equipa) in listOf("casa" to jogo.casa, "fora" to jogo.fora)) {
            e.putString("$chave.nome", equipa.nome)
            e.putInt("$chave.cor", equipa.cor)
            e.putInt("$chave.golos", equipa.golos)
            e.putInt("$chave.sets", equipa.sets)
            e.putInt("$chave.pontos", equipa.pontos)
            e.putInt("$chave.faltas", equipa.faltas)
            e.putString("$chave.logo", equipa.logo)
            e.putString("$chave.exclusoes", equipa.exclusoes.joinToString(","))
        }
        e.putString("desporto", jogo.desporto.name)
        e.putString("historico", jogo.historico.joinToString(","))
        e.putBoolean("tiebreak", jogo.tiebreak)
        e.putString("servidor", jogo.servidor.name)
        e.putString("inicio-tiebreak", jogo.inicioTb.name)
        e.putString("terminado", jogo.terminado?.name.orEmpty())
        e.putInt("parte", jogo.parte)
        e.putInt("segundos", jogo.segundos)
        e.putString("posicao", jogo.posicao.name)
        e.putBoolean("emblema", jogo.mostrarEmblema)
        e.putBoolean("treino-descer", jogo.treinoDescer)
        e.putString("qualidade", definicoes.qualidade)
        e.putString("proporcao", definicoes.proporcao.name)
        e.putBoolean("destaques", definicoes.destaques)
        e.putBoolean("avisar-versoes", definicoes.avisarVersoes)
        e.putInt("tema-marcador", definicoes.tema)
        e.putInt("transparencia-botoes", definicoes.transparenciaBotoes)
        e.putString("patrocinio-texto", definicoes.patrocinioTexto)
        e.putString("patrocinio-logo", definicoes.patrocinioLogo)
        e.putInt("patrocinio-tema", definicoes.patrocinioTema)
        e.putInt("patrocinio-velocidade", definicoes.patrocinioVelocidade)
        e.putBoolean("marca-golo", definicoes.marcaGolo)
        e.putInt("marca-golo-posicao", definicoes.marcaGoloPosicao)
        e.putInt("marca-golo-tamanho", definicoes.marcaGoloTamanho)
        e.putInt("marca-golo-opacidade", definicoes.marcaGoloOpacidade)
        e.putInt("modo", definicoes.modo)
        e.putInt("estilo-botoes", definicoes.estiloBotoes)
        e.putInt("estilo-icones", definicoes.estiloIcones)
        e.putInt("marca-golo-animacao", definicoes.marcaGoloAnimacao)
        e.putInt("golos-logo", definicoes.golosLogo)
        e.putInt("letra-tipo", definicoes.tipoLetra)
        e.putInt("letra-lista", definicoes.letraLista)
        e.putInt("letra-dentro", definicoes.letraDentro)
        e.apply()
    }

    /** O cronómetro recomeça sempre em pausa. */
    fun carregar(jogo: Jogo): Definicoes {
        // O desporto primeiro: as partes e as regras dependem dele
        jogo.restaurarDesporto(Desporto.porNome(dados.getString("desporto", null)))
        for ((chave, equipa) in listOf("casa" to jogo.casa, "fora" to jogo.fora)) {
            equipa.nome = dados.getString("$chave.nome", null) ?: equipa.nome
            equipa.cor = dados.getInt("$chave.cor", equipa.cor)
            equipa.golos = dados.getInt("$chave.golos", 0)
            equipa.sets = dados.getInt("$chave.sets", 0)
            equipa.pontos = dados.getInt("$chave.pontos", 0)
            equipa.faltas = dados.getInt("$chave.faltas", 0)
            equipa.logo = dados.getString("$chave.logo", "").orEmpty()
            equipa.exclusoes = dados.getString("$chave.exclusoes", "").orEmpty()
                .split(",").mapNotNull { it.toIntOrNull() }
        }
        jogo.historico = dados.getString("historico", "").orEmpty().split(",").filter { it.isNotEmpty() }
        jogo.tiebreak = dados.getBoolean("tiebreak", false)
        jogo.servidor = Lado.entries.firstOrNull { it.name == dados.getString("servidor", null) } ?: Lado.CASA
        jogo.inicioTb = Lado.entries.firstOrNull { it.name == dados.getString("inicio-tiebreak", null) } ?: Lado.CASA
        jogo.terminado = Lado.entries.firstOrNull { it.name == dados.getString("terminado", null) }
        jogo.parte = dados.getInt("parte", 0).coerceIn(0, jogo.partes.lastIndex)
        jogo.segundos = dados.getInt("segundos", 0)
        jogo.posicao = Posicao.entries.firstOrNull { it.name == dados.getString("posicao", null) }
            ?: Posicao.CIMA_ESQUERDA
        jogo.mostrarEmblema = dados.getBoolean("emblema", true)
        jogo.treinoDescer = dados.getBoolean("treino-descer", false)
        return Definicoes(
            qualidade = dados.getString("qualidade", null) ?: "720",
            proporcao = Proporcao.entries.firstOrNull { it.name == dados.getString("proporcao", null) }
                ?: Proporcao.AUTOMATICA,
            destaques = dados.getBoolean("destaques", true),
            avisarVersoes = dados.getBoolean("avisar-versoes", true),
            tema = dados.getInt("tema-marcador", 0),
            transparenciaBotoes = dados.getInt("transparencia-botoes", TRANSPARENCIA_DOS_BOTOES).coerceIn(0, 100),
            patrocinioTexto = dados.getString("patrocinio-texto", "").orEmpty(),
            patrocinioLogo = dados.getString("patrocinio-logo", "").orEmpty(),
            patrocinioTema = dados.getInt("patrocinio-tema", 0).coerceIn(0, 1),
            patrocinioVelocidade = dados.getInt("patrocinio-velocidade", 1).coerceIn(0, 2),
            marcaGolo = dados.getBoolean("marca-golo", false),
            marcaGoloPosicao = dados.getInt("marca-golo-posicao", 0).coerceIn(0, 1),
            marcaGoloTamanho = dados.getInt("marca-golo-tamanho", 1).coerceIn(0, 2),
            modo = dados.getInt("modo", 0).coerceIn(0, 2),
            estiloBotoes = dados.getInt("estilo-botoes", 0).coerceIn(0, 3),
            estiloIcones = dados.getInt("estilo-icones", 0).coerceIn(0, 6),
            marcaGoloAnimacao = dados.getInt("marca-golo-animacao", 1).coerceIn(0, 3),
            golosLogo = dados.getInt("golos-logo", 0).coerceIn(0, 3),
            tipoLetra = dados.getInt("letra-tipo", 0).coerceIn(0, Letra.tipos.size - 1),
            letraLista = dados.getInt("letra-lista", 1).coerceIn(0, 3),
            letraDentro = dados.getInt("letra-dentro", 1).coerceIn(0, 3),
            marcaGoloOpacidade = dados.getInt("marca-golo-opacidade", 85).coerceIn(30, 100),
        )
    }
}
