package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

/** Cada família de opções abre na sua própria janela. */
enum class Familia(val titulo: String, val icone: String, val resumo: String) {
    JOGO("Jogo", "🏆", "Equipas, cores e tempo inicial"),
    MARCADOR("Marcador", "📊", "Posição, emblema e patrocinador"),
    VIDEO("Vídeo e câmara", "🎥", "Proporção, qualidade, zoom e destaques"),
    PERSONALIZACAO("Personalização", "🎨", "Modo, botões, ícones e estilos"),
    ACESSO("Acesso e segurança", "🔒", "Bloquear, palavra-passe e impressão digital"),
    APLICACAO("Aplicação", "📱", "Atualizações e licença"),
}

/** Janela com as opções de uma [Familia]. */
class EcraOpcoes(
    private val atividade: Activity,
    private val familia: Familia,
    private val jogo: Jogo,
    private val definicoes: Definicoes,
    private val aGravar: Boolean,
    /** Texto sobre o zoom desta câmara, ou null se a câmara não estiver ligada. */
    private val zoom: String?,
    private val mostrarCamaras: () -> Unit,
    private val pedirLogoPatrocinio: () -> Unit,
    private val aoGuardar: (mudouCamara: Boolean) -> Unit,
    private val aoFechar: () -> Unit,
    private val aoVoltar: () -> Unit = {},
) {
    private var logoDoPatrocinio = definicoes.patrocinioLogo
    private var imagemPatrocinio: android.widget.ImageView? = null
    private var estadoPatrocinio: TextView? = null

    private fun desenharLogoPatrocinio() {
        val imagem = Logotipos.foto(logoDoPatrocinio)
        imagemPatrocinio?.setImageBitmap(imagem)
        imagemPatrocinio?.visibility = if (imagem != null) View.VISIBLE else View.GONE
    }

    /** Resultado da escolha do logótipo do patrocinador; null se não foi possível ler a imagem. */
    fun logoPatrocinio(novo: String?) {
        if (novo == null) {
            estadoPatrocinio?.text = "Não foi possível ler essa imagem. Experimente um PNG ou JPG."
        } else {
            estadoPatrocinio?.text = ""
            logoDoPatrocinio = novo
            desenharLogoPatrocinio()
        }
    }

    fun mostrar() {
        val contexto = atividade.temaDeJanela()
        val pagina = LinearLayout(contexto).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(contexto.dp(14), contexto.dp(8), contexto.dp(14), contexto.dp(8))
        }
        var conteudo = pagina

        /** Abre uma caixa de cantos arredondados; o que se acrescentar a seguir fica lá dentro. */
        fun caixa(de: Familia) {
            val c = LinearLayout(contexto).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(contexto.dp(14), contexto.dp(4), contexto.dp(14), contexto.dp(12))
                pintar(SUPERFICIE2, 16)
            }
            // As caixas das outras famílias são construídas mas nunca chegam ao ecrã
            if (de == familia) {
                pagina.addView(c, LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, contexto.dp(6), 0, contexto.dp(6)) })
            }
            conteudo = c
        }

        caixa(Familia.MARCADOR)
        conteudo.addView(contexto.titulo("Tempo inicial (minutos : segundos)"))
        fun numero(valor: Int, marca: String) = EditText(contexto).apply {
            setText(valor.toString())
            tag = marca
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(2))
            minWidth = contexto.dp(64)
        }
        val minutos = numero(jogo.segundos / 60, "minutos")
        val segundos = numero(jogo.segundos % 60, "segundos")
        val minutosAoAbrir = minutos.text.toString()
        val segundosAoAbrir = segundos.text.toString()
        conteudo.addView(contexto.linha(minutos, TextView(contexto).apply { text = ":" }, segundos))

        fun campos(rotulo: String, equipa: Equipa): Pair<EditText, EscolhaDeCor> {
            caixa(Familia.MARCADOR)
            conteudo.addView(contexto.titulo(rotulo))
            val nome = contexto.campo(equipa.nome, "nome-$rotulo", Jogo.MAXIMO_NOME)
            val cor = EscolhaDeCor(contexto, equipa.cor)
            conteudo.addView(nome)
            conteudo.addView(cor.vista)
            return nome to cor
        }
        val casa = campos("Equipa da casa", jogo.casa)
        val fora = campos("Equipa de fora", jogo.fora)

        caixa(Familia.MARCADOR)
        conteudo.addView(contexto.titulo("Posição do marcador"))
        val posicao = Spinner(contexto).apply {
            adapter = ArrayAdapter(
                contexto, android.R.layout.simple_spinner_dropdown_item, Posicao.entries.map { it.titulo },
            )
            setSelection(jogo.posicao.ordinal)
        }
        conteudo.addView(posicao)

        fun grupo(titulo: String, marca: String, valores: List<Pair<String, String>>, atual: String, nova: Boolean = false, ativo: Boolean = !aGravar): () -> String {
            if (nova) caixa(Familia.VIDEO)
            conteudo.addView(contexto.titulo(titulo))
            val grupo = RadioGroup(contexto)
            val botoes = valores.map { (valor, texto) ->
                RadioButton(contexto).apply {
                    id = View.generateViewId()
                    text = texto
                    tag = "$marca-$valor"
                    isEnabled = ativo
                    grupo.addView(this)
                    if (valor == atual) grupo.check(id)
                }
            }
            conteudo.addView(grupo)
            return { valores.getOrNull(botoes.indexOfFirst { it.isChecked })?.first ?: atual }
        }
        // Personalização: o aspeto da aplicação, cada opção com uma prévia
        // Letras: tipo e tamanho (lista principal e dentro das opções)
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Tipo de letra"))
        val tipoLetra = contexto.grelhaDePrevias(
            conteudo, "letra-tipo", TipoDePrevia.FONTE,
            Letra.tipos.mapIndexed { i, t -> i.toString() to t.first }, definicoes.tipoLetra.toString(), 3,
        )
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Tamanho das letras · lista principal"))
        val letraLista = contexto.grelhaDePrevias(
            conteudo, "letra-lista", TipoDePrevia.TAMANHO,
            Letra.tamanhos.mapIndexed { i, t -> i.toString() to t }, definicoes.letraLista.toString(), 4,
        )
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Tamanho das letras · dentro das opções"))
        val letraDentro = contexto.grelhaDePrevias(
            conteudo, "letra-dentro", TipoDePrevia.TAMANHO,
            Letra.tamanhos.mapIndexed { i, t -> i.toString() to t }, definicoes.letraDentro.toString(), 4,
        )
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Modo da aplicação"))
        val modo = contexto.grelhaDePrevias(
            conteudo, "modo", TipoDePrevia.MODO,
            listOf("0" to "Escuro", "1" to "Claro", "2" to "Como o telemóvel"), definicoes.modo.toString(), 3,
        )
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Estilo dos botões do ecrã"))
        val estiloBotoes = contexto.grelhaDePrevias(
            conteudo, "estilo-botoes", TipoDePrevia.BOTOES,
            listOf("0" to "Néon SportCast", "1" to "Sólido", "2" to "Vidro", "3" to "Contorno"), definicoes.estiloBotoes.toString(), 2,
        )
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Ícones na escolha de desportos"))
        val estiloIcones = contexto.grelhaDePrevias(
            conteudo, "estilo-icones", TipoDePrevia.ICONES,
            listOf("0" to "Imagens", "1" to "Linha", "2" to "Planos", "3" to "Cor degradê", "4" to "Néon", "5" to "Só o símbolo, grande", "6" to "Fotografia"),
            definicoes.estiloIcones.toString(), 3,
        )
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Botões de marcar golo / ponto"))
        val golosLogo = contexto.grelhaDePrevias(
            conteudo, "golos-logo", TipoDePrevia.GOLO,
            listOf("0" to "Texto (+1 / PONTO)", "1" to "Logótipo do clube com +1", "2" to "Só o logótipo do clube", "3" to "Logótipo e nome do clube"),
            definicoes.golosLogo.toString(), 2,
        )
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Estilo do marcador no vídeo"))
        val tema = contexto.grelhaDeTemas(
            conteudo, "tema", TemaMarcador.NOMES.mapIndexed { i, nome -> i.toString() to nome },
            definicoes.tema.toString(), rodape = false,
        )
        val proporcao = grupo(
            "Proporção da gravação", "proporcao",
            Proporcao.entries.map { it.name to it.titulo }, definicoes.proporcao.name, nova = true,
        )
        val qualidade = grupo(
            "Qualidade do vídeo", "qualidade",
            listOf("720" to "720p (HD)", "1080" to "1080p (Full HD)"), definicoes.qualidade,
        )

        fun escolha(texto: String, marca: String, ligada: Boolean) = CheckBox(contexto).apply {
            text = texto
            tag = marca
            isChecked = ligada
            conteudo.addView(this)
        }
        caixa(Familia.MARCADOR)
        conteudo.addView(contexto.titulo("Rodapé do patrocinador"))
        val patrocinioTexto = contexto.campo(definicoes.patrocinioTexto, "patrocinio-texto", 200, "Texto a rolar (vazio = só o logótipo)")
            .apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }
        conteudo.addView(patrocinioTexto)
        imagemPatrocinio = android.widget.ImageView(contexto).apply { tag = "patrocinio-logo-imagem" }
        conteudo.addView(imagemPatrocinio, LinearLayout.LayoutParams(contexto.dp(120), contexto.dp(48)))
        estadoPatrocinio = TextView(contexto).apply { setTextColor(0xFFFCA5A5.toInt()) }
        conteudo.addView(contexto.linha(
            contexto.botao("Logótipo do patrocinador", "patrocinio-logo") { if (!aGravar) pedirLogoPatrocinio() }.apply { isEnabled = !aGravar },
            contexto.botao("Remover logótipo", "patrocinio-sem-logo") { logoDoPatrocinio = ""; desenharLogoPatrocinio() },
        ))
        conteudo.addView(estadoPatrocinio)
        desenharLogoPatrocinio()
        caixa(Familia.PERSONALIZACAO)
        conteudo.addView(contexto.titulo("Tema do rodapé do patrocinador"))
        val patrocinioTema = contexto.grelhaDeTemas(
            conteudo, "patrocinio-tema", listOf("0" to "Néon SportCast", "1" to "Transparente (logótipo e texto)"),
            definicoes.patrocinioTema.toString(), rodape = true,
        )
        caixa(Familia.MARCADOR)
        val patrocinioVelocidade = grupo(
            "Velocidade do texto", "patrocinio-vel",
            listOf("0" to "Lenta", "1" to "Normal", "2" to "Rápida"),
            definicoes.patrocinioVelocidade.toString(), ativo = true,
        )
        caixa(Familia.MARCADOR)
        conteudo.addView(contexto.titulo("Marca de água do golo / ponto"))
        val marcaGolo = CheckBox(contexto).apply {
            text = "Mostrar o logótipo da equipa ao marcar (2 segundos)"
            tag = "marca-golo"
            isChecked = definicoes.marcaGolo
            conteudo.addView(this)
        }
        val marcaPosicao = grupo(
            "Posição", "marca-golo-posicao",
            listOf("0" to "Canto", "1" to "Centro com \"GOLO!\" (só sem animação)"), definicoes.marcaGoloPosicao.toString(), ativo = true,
        )
        val marcaTamanho = grupo(
            "Tamanho", "marca-golo-tamanho",
            listOf("0" to "Pequeno", "1" to "Médio", "2" to "Grande"), definicoes.marcaGoloTamanho.toString(), ativo = true,
        )
        conteudo.addView(contexto.titulo("Animação do logótipo"))
        val marcaAnimacao = contexto.grelhaDePrevias(
            conteudo, "marca-golo-animacao", TipoDePrevia.ANIMACAO,
            listOf("0" to "Sem animação", "1" to "Salto", "2" to "Pulso com ondas", "3" to "Entra e gira"),
            definicoes.marcaGoloAnimacao.toString(), 2,
        )
        val textoOpacidade = TextView(contexto).apply { setPadding(0, contexto.dp(10), 0, 0) }
        val marcaOpacidade = android.widget.SeekBar(contexto).apply {
            tag = "marca-golo-opacidade"
            max = 70
            progress = (definicoes.marcaGoloOpacidade - 30).coerceIn(0, 70)
            fun mostrar() { textoOpacidade.text = "Transparência da marca de água: ${progress + 30}%" }
            mostrar()
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: android.widget.SeekBar?, p: Int, deUtilizador: Boolean) = mostrar()
                override fun onStartTrackingTouch(s: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(s: android.widget.SeekBar?) {}
            })
        }
        conteudo.addView(textoOpacidade)
        conteudo.addView(marcaOpacidade)
        caixa(Familia.MARCADOR)
        val emblema = escolha("Mostrar logótipo SportCast no marcador do vídeo", "emblema", jogo.mostrarEmblema)
        val descer = escolha("Treino: contar a descer até 0 (definir o tempo acima)", "treino-descer", jogo.treinoDescer)
        caixa(Familia.VIDEO)
        val destaques = escolha("Botão Destaque (10 s antes e 10 s depois)", "destaques-ligados", definicoes.destaques)
        caixa(Familia.APLICACAO)
        val avisarVersoes = escolha("Avisar quando houver uma versão nova para descarregar", "avisar-versoes", definicoes.avisarVersoes)

        val estadoLicenca = Licenca.estado(atividade)
        if (estadoLicenca !is Licenca.Estado.Desligada) {
            caixa(Familia.APLICACAO)
            conteudo.addView(contexto.titulo("Licença"))
            conteudo.addView(TextView(contexto).apply {
                tag = "licenca-estado"
                text = when (estadoLicenca) {
                    is Licenca.Estado.Ativada ->
                        "Licença de ${estadoLicenca.plano.nome}, ativa.\nVálida até ${Licenca.data(estadoLicenca.plano.ultimoDia)} · " +
                            "faltam ${estadoLicenca.dias} dia(s)."
                    is Licenca.Estado.EmTeste -> "Período de teste: faltam ${estadoLicenca.dias} dia(s)."
                    is Licenca.Estado.Terminada -> "A licença de ${estadoLicenca.plano.nome} terminou a ${Licenca.data(estadoLicenca.plano.ultimoDia)}."
                    else -> "Período de teste terminado."
                }
                setTextColor(TEXTO)
            })
            conteudo.addView(TextView(contexto).apply {
                text = "Planos: " + Licenca.precos()
                setTextColor(TEXTO_SUAVE)
                textSize = 12f
                setPadding(0, contexto.dp(6), 0, contexto.dp(4))
            })
            run {
                conteudo.addView(contexto.botao(if (estadoLicenca is Licenca.Estado.Ativada) "Introduzir novo código" else "Introduzir código de ativação", "licenca-abrir") {
                    var dialogo: AlertDialog? = null
                    dialogo = AlertDialog.Builder(contexto)
                        .setCustomTitle(contexto.cabecalho(R.drawable.menu_acesso, "Ativar a SportCast"))
                        .setView(ScrollView(contexto).apply {
                            addView(atividade.painelLicenca { dialogo?.dismiss() }.apply {
                                setPadding(contexto.dp(18), contexto.dp(4), contexto.dp(18), contexto.dp(8))
                            })
                        })
                        .setNegativeButton("Fechar", null)
                        .mostrarEcraTodo()
                }, contexto.margens())
            }
        }

        caixa(Familia.APLICACAO)
        conteudo.addView(contexto.titulo("Sobre a SportCast"))
        val versao = runCatching { atividade.packageManager.getPackageInfo(atividade.packageName, 0).versionName }.getOrNull()
        conteudo.addView(TextView(contexto).apply {
            tag = "sobre"
            text = "SportCast ${versao.orEmpty()}\nPlacar e gravação de jogos para vários desportos.\n\n" +
                "Privacidade: as equipas, os jogos e os vídeos ficam guardados neste telemóvel. A internet só é usada " +
                "para o comando remoto, a pesquisa de logótipos e a verificação de versões novas.\n\n" +
                "Contacto: pfilipels@gmail.com"
            setTextColor(TEXTO)
            textSize = 13f
        })
        conteudo.addView(
            contexto.linha(
                contexto.botao("Ver o tutorial", "ver-tutorial") { Tutorial(atividade) {}.mostrar() },
                contexto.botao("✉ Contactar", "contactar") {
                    val pedido = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                        data = android.net.Uri.parse("mailto:pfilipels@gmail.com")
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "SportCast")
                    }
                    runCatching { atividade.startActivity(pedido) }
                },
            ),
        )

        caixa(Familia.PERSONALIZACAO)
        val textoTransparencia = TextView(contexto).apply { setPadding(0, contexto.dp(12), 0, 0) }
        val transparencia = android.widget.SeekBar(contexto).apply {
            tag = "transparencia-botoes"
            max = 100
            progress = definicoes.transparenciaBotoes
            fun mostrar() { textoTransparencia.text = "Transparência dos botões: $progress%" }
            mostrar()
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: android.widget.SeekBar?, p: Int, deUtilizador: Boolean) = mostrar()
                override fun onStartTrackingTouch(s: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(s: android.widget.SeekBar?) {}
            })
        }
        conteudo.addView(textoTransparencia)
        conteudo.addView(transparencia)

        caixa(Familia.ACESSO)
        conteudo.addView(contexto.titulo("Acesso"))
        conteudo.addView(
            contexto.linha(
                contexto.botao("🔒 Bloquear agora", "bloquear") {
                    if (!aGravar) {
                        Conta.bloquear()
                        atividade.startActivity(android.content.Intent(atividade, LoginActivity::class.java))
                        atividade.finish()
                    }
                }.apply { isEnabled = !aGravar },
                contexto.botao("Mudar palavra-passe", "mudar-passe") { atividade.alterarPasse() },
            ),
            contexto.margens(),
        )
        if (Biometria.disponivel(atividade)) {
            conteudo.addView(CheckBox(contexto).apply {
                text = "Entrar com a impressão digital"
                tag = "biometria"
                isChecked = Conta.biometriaAtiva(atividade)
                setOnCheckedChangeListener { caixa, ligada ->
                    if (ligada == Conta.biometriaAtiva(atividade)) return@setOnCheckedChangeListener
                    if (!ligada) {
                        Conta.definirBiometria(atividade, false)
                    } else {
                        // Liga-se só depois de a impressão digital ser reconhecida
                        caixa.isChecked = false
                        Biometria.pedir(atividade, "Ativar impressão digital", "Confirme a sua impressão digital") { certo ->
                            if (certo) {
                                Conta.definirBiometria(atividade, true)
                                caixa.isChecked = true
                            }
                        }
                    }
                }
            })
        }

        zoom?.let { texto ->
            caixa(Familia.VIDEO)
            conteudo.addView(TextView(contexto).apply {
                text = texto
                tag = "limites-zoom"
                setPadding(0, contexto.dp(12), 0, contexto.dp(4))
            })
            conteudo.addView(
                contexto.botao("Informação das câmaras", "info-camaras") { mostrarCamaras() },
                contexto.margens(),
            )
        }

        var janela: AlertDialog? = null
        val novo = contexto.botao("Novo jogo (zerar resultado e tempo)", "novo-jogo", VERMELHO) {
            atividade.confirmar(
                "Começar um novo jogo?", "O resultado, o tempo, as partes, as faltas e as exclusões voltam a zero.",
                "Novo jogo", aoFechar,
            ) {
                jogo.novoJogo()
                aoGuardar(false)
                janela?.dismiss()
            }
        }
        // Novo jogo fica no topo da página do marcador
        if (familia == Familia.MARCADOR) pagina.addView(novo, 0, contexto.margens())

        janela = AlertDialog.Builder(contexto)
            .setCustomTitle(contexto.cabecalho(familia.imagem(), familia.titulo))
            .setView(ScrollView(contexto).apply { addView(pagina) })
            .setPositiveButton("Guardar") { _, _ ->
                fun aplicar(equipa: Equipa, c: Pair<EditText, EscolhaDeCor>) {
                    val nome = c.first.text.toString().trim().uppercase()
                    if (nome.isNotEmpty()) {
                        // Outro nome é outra equipa: o logótipo deixa de servir
                        if (nome != equipa.nome) equipa.logo = ""
                        equipa.nome = nome
                    }
                    equipa.cor = c.second.cor
                }
                aplicar(jogo.casa, casa)
                aplicar(jogo.fora, fora)
                val m = minutos.text.toString()
                val s = segundos.text.toString()
                if (m != minutosAoAbrir || s != segundosAoAbrir) {
                    val total = (m.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0).coerceAtMost(59)
                    jogo.definirTempo(total, SystemClock.elapsedRealtime())
                }
                jogo.posicao = Posicao.entries[posicao.selectedItemPosition]
                jogo.mostrarEmblema = emblema.isChecked
                jogo.treinoDescer = descer.isChecked
                definicoes.tema = tema().toIntOrNull() ?: 0
                definicoes.destaques = destaques.isChecked
                definicoes.avisarVersoes = avisarVersoes.isChecked
                definicoes.transparenciaBotoes = transparencia.progress
                definicoes.patrocinioTexto = patrocinioTexto.text.toString().trim()
                definicoes.patrocinioLogo = logoDoPatrocinio
                definicoes.patrocinioTema = patrocinioTema().toIntOrNull() ?: 0
                definicoes.patrocinioVelocidade = patrocinioVelocidade().toIntOrNull() ?: 1
                definicoes.marcaGolo = marcaGolo.isChecked
                definicoes.marcaGoloPosicao = marcaPosicao().toIntOrNull() ?: 0
                definicoes.marcaGoloTamanho = marcaTamanho().toIntOrNull() ?: 1
                definicoes.marcaGoloAnimacao = marcaAnimacao().toIntOrNull() ?: 1
                definicoes.marcaGoloOpacidade = marcaOpacidade.progress + 30
                definicoes.modo = modo().toIntOrNull() ?: 0
                definicoes.estiloBotoes = estiloBotoes().toIntOrNull() ?: 0
                definicoes.estiloIcones = estiloIcones().toIntOrNull() ?: 0
                definicoes.golosLogo = golosLogo().toIntOrNull() ?: 0
                definicoes.tipoLetra = tipoLetra().toIntOrNull() ?: 0
                definicoes.letraLista = letraLista().toIntOrNull() ?: 1
                definicoes.letraDentro = letraDentro().toIntOrNull() ?: 1
                var mudouCamara = false
                if (!aGravar) {
                    val novaQualidade = qualidade()
                    val novaProporcao = Proporcao.valueOf(proporcao())
                    mudouCamara = novaQualidade != definicoes.qualidade || novaProporcao != definicoes.proporcao
                    definicoes.qualidade = novaQualidade
                    definicoes.proporcao = novaProporcao
                }
                aoGuardar(mudouCamara)
            }
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("‹ Definições") { _, _ -> aoVoltar() }
            .setOnDismissListener { aoFechar() }
            .mostrarEcraTodo()
    }
}
