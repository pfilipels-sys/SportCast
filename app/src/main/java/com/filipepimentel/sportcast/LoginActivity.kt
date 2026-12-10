package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.util.concurrent.Executors

/**
 * Ecrã de entrada. No primeiro arranque o utilizador cria o seu utilizador e a palavra-passe;
 * depois disso, a aplicação só abre com eles.
 */
class LoginActivity : Activity() {
    private val trabalho = Executors.newSingleThreadExecutor()
    private lateinit var utilizador: EditText
    private lateinit var passe: EditText
    private var repetir: EditText? = null
    private lateinit var mensagem: TextView
    private lateinit var principal: TextView
    private var aTrabalhar = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Teste de 14 dias terminado: só se entra com o código de ativação
        if (!Licenca.permitido(this)) {
            startActivity(Intent(this, LicencaActivity::class.java))
            finish()
            return
        }
        // Sem capturas de ecrã nem miniaturas com a palavra-passe à vista
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        desenhar()
    }

    override fun onDestroy() {
        fundo?.parar()
        trabalho.shutdown()
        super.onDestroy()
    }

    private fun campo(marca: String, dica: String, secreto: Boolean) = EditText(this).apply {
        tag = marca
        hint = dica
        setHintTextColor(0xFF94A3B8.toInt())
        setTextColor(Color.WHITE)
        textSize = 17f
        isSingleLine = true
        filters = arrayOf(InputFilter.LengthFilter(if (secreto) Cofre.MAX_PASSE else 30))
        inputType = if (secreto) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        setPadding(dp(14), dp(12), dp(14), dp(12))
        pintar(0x8C0E1428.toInt(), 14)
    }

    private var fundo: FundoVideo? = null

    private fun desenhar() {
        val criar = !Conta.existe(this)
        val coluna = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(24), dp(28), dp(24))
        }
        coluna.addView(ImageView(this).apply { setImageResource(R.drawable.icone_redondo) }, LinearLayout.LayoutParams(dp(96), dp(96)))
        coluna.addView(
            ImageView(this).apply {
                setImageResource(R.drawable.nome_app)
                adjustViewBounds = true
                contentDescription = "SportCast"
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, dp(44)).apply { topMargin = dp(10) },
        )
        coluna.addView(TextView(this).apply {
            text = if (criar) "Crie o seu acesso" else "Entrar"
            setTextColor(Color.WHITE)
            textSize = 20f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(4))
        })
        if (criar) {
            coluna.addView(TextView(this).apply {
                text = "Escolha um utilizador e uma palavra-passe. Ficam só neste telemóvel e vão ser pedidos sempre que abrir a aplicação."
                setTextColor(0xFFCBD5E1.toInt())
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(8))
            })
        }

        utilizador = campo("login-utilizador", "Utilizador", false)
        if (!criar) utilizador.setText(Conta.utilizador(this))
        passe = campo("login-passe", "Palavra-passe", true)
        val largura = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) }
        coluna.addView(utilizador, largura)
        coluna.addView(passe, largura)
        if (criar) {
            repetir = campo("login-repetir", "Repita a palavra-passe", true)
            coluna.addView(repetir, largura)
        }
        coluna.addView(CheckBox(this).apply {
            text = "Mostrar palavra-passe"
            tag = "login-mostrar"
            setTextColor(0xFFE2E8F0.toInt())
            setOnCheckedChangeListener { _, ligado ->
                val tipo = if (ligado) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
                for (e in listOfNotNull(passe, repetir)) {
                    e.inputType = InputType.TYPE_CLASS_TEXT or tipo
                    e.setSelection(e.text.length)
                }
            }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(6); gravity = Gravity.START })

        mensagem = TextView(this).apply {
            tag = "login-mensagem"
            setTextColor(0xFFFCA5A5.toInt())
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(4))
        }
        coluna.addView(mensagem)

        principal = botao(if (criar) "CRIAR E ENTRAR" else "ENTRAR", "login-entrar", ACENTO) { confirmar(criar) }
            .apply { pintar(ACENTO, 22) }

        val comBiometria = !criar && Conta.biometriaAtiva(this) && Biometria.disponivel(this)
        // ENTRAR e, se estiver ativa, a impressão digital (só o desenho) na mesma linha
        val acoes = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        acoes.addView(principal, LinearLayout.LayoutParams(0, dp(44), 1f))
        if (comBiometria) {
            val dedo = botao("", "login-biometria", VERDE) { impressaoDigital() }.apply {
                contentDescription = "Usar impressão digital"
                minWidth = dp(44)
                minHeight = dp(44)
                setPadding(0, 0, 0, 0)
                pintarRedondo(VERDE)
                getDrawable(R.drawable.ic_impressao)?.let {
                    val camada = android.graphics.drawable.LayerDrawable(arrayOf(it)).apply {
                        setLayerGravity(0, Gravity.CENTER)
                        setLayerSize(0, dp(26), dp(26))
                        setBounds(0, 0, dp(44), dp(44))
                    }
                    setCompoundDrawablesRelative(camada, null, null, null)
                }
            }
            acoes.addView(dedo, LinearLayout.LayoutParams(dp(44), dp(44)).apply { leftMargin = dp(10) })
        }
        coluna.addView(acoes, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })

        if (!criar) {
            coluna.addView(TextView(this).apply {
                text = "ou"
                setTextColor(0xFF94A3B8.toInt())
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(10))
            })
            val google = botao("Entrar com Google", "login-google", Color.WHITE) { entrarComGoogle() }.apply {
                pintar(Color.WHITE, 23)
                setTextColor(0xFF1F1F1F.toInt())
                textSize = 15f
                setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_google, 0, 0, 0)
                compoundDrawablePadding = dp(10)
                setPadding(dp(16), 0, dp(16), 0)
            }
            coluna.addView(google, LinearLayout.LayoutParams(MATCH_PARENT, dp(46)))
        }

        if (!criar) {
            coluna.addView(TextView(this).apply {
                text = "Esqueci-me da palavra-passe"
                tag = "login-esqueci"
                setTextColor(ACENTO)
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, dp(18), 0, dp(10))
                setOnClickListener { esqueci() }
            })
        }

        val deitado = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        fundo?.parar()
        val video = FundoVideo(this, deitado)
        fundo = video
        val rolagem = ScrollView(this).apply {
            isFillViewport = true
            addView(coluna, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        val raiz = android.widget.FrameLayout(this).apply {
            setBackgroundColor(FUNDO)
            addView(video, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(rolagem, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        // O ecrã vai de ponta a ponta: deixa espaço para a barra do sistema e para o teclado
        ViewCompat.setOnApplyWindowInsetsListener(rolagem) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(raiz)
        // Ao abrir, a impressão digital é pedida logo, sem ser preciso tocar em nada
        if (comBiometria) raiz.post { impressaoDigital() }
    }

    private fun impressaoDigital() {
        if (aTrabalhar) return
        Biometria.pedir(this, "SportCast", "Confirme a sua impressão digital para entrar") { certo ->
            if (certo && Conta.entrarComBiometria(this)) abrirAplicacao()
        }
    }

    private fun entrarComGoogle() {
        if (aTrabalhar) return
        dizer("")
        LoginGoogle.pedir(this) { email, erro ->
            when {
                email == null -> if (erro != null) dizer(erro)
                Conta.entrarComGoogle(this, email) -> abrirAplicacao()
                Conta.googleLigado(this).isEmpty() ->
                    dizer("Ainda não há conta Google ligada. Entre com a palavra-passe e ligue-a quando a aplicação perguntar.")
                else -> dizer("Esta conta Google não é a que está ligada à SportCast.")
            }
        }
    }

    /** Depois de entrar com a palavra-passe, pergunta uma vez se quer ligar a conta Google. */
    private fun oferecerGoogle(seguir: () -> Unit) {
        if (!ConfigGoogle.configurado || Conta.googlePerguntado(this)) {
            seguir()
            return
        }
        AlertDialog.Builder(temaDeJanela())
            .setTitle("Entrar com Google?")
            .setMessage("Ligue a sua conta Google para entrar na SportCast com um toque. A palavra-passe continua a funcionar.")
            .setCancelable(false)
            .setNegativeButton("Agora não") { _, _ ->
                Conta.naoQuerGoogle(this)
                seguir()
            }
            .setPositiveButton("Ligar") { _, _ ->
                LoginGoogle.pedir(this) { email, _ ->
                    if (email != null) Conta.ligarGoogle(this, email) else Conta.naoQuerGoogle(this)
                    seguir()
                }
            }
            .mostrarFolha()
    }

    /** Na primeira entrada com a palavra-passe, pergunta uma vez se quer usar a impressão digital. */
    private fun oferecerBiometria(seguir: () -> Unit) {
        if (!Biometria.disponivel(this) || Conta.biometriaPerguntada(this)) {
            seguir()
            return
        }
        AlertDialog.Builder(temaDeJanela())
            .setTitle("Entrar com a impressão digital?")
            .setMessage("Da próxima vez pode abrir a SportCast só com a sua impressão digital. A palavra-passe continua a funcionar.")
            .setCancelable(false)
            .setNegativeButton("Agora não") { _, _ ->
                Conta.naoQuerBiometria(this)
                seguir()
            }
            .setPositiveButton("Ativar") { _, _ ->
                Biometria.pedir(this, "Ativar impressão digital", "Confirme a sua impressão digital") { certo ->
                    if (certo) Conta.definirBiometria(this, true) else Conta.naoQuerBiometria(this)
                    seguir()
                }
            }
            .mostrarFolha()
    }

    private fun botao(texto: String, marca: String, cor: Int, acao: () -> Unit) =
        (this as android.content.Context).botao(texto, marca, cor, acao)

    private fun dizer(texto: String) {
        mensagem.text = texto
    }

    private fun confirmar(criar: Boolean) {
        if (aTrabalhar) return
        val nome = utilizador.text.toString()
        val senha = passe.text.toString().toCharArray()
        if (criar) {
            val erro = Cofre.erroDoNome(nome) ?: Cofre.erroDaPasse(String(senha))
                ?: if (String(senha) != repetir?.text.toString()) "As duas palavras-passe não são iguais." else null
            if (erro != null) {
                dizer(erro)
                return
            }
        } else if (nome.isBlank() || senha.isEmpty()) {
            dizer("Escreva o utilizador e a palavra-passe.")
            return
        }
        aTrabalhar = true
        principal.isEnabled = false
        dizer("")
        // O cálculo da palavra-passe é de propósito lento: faz-se fora do ecrã
        trabalho.execute {
            val resultado: Resultado = if (criar) {
                if (Conta.criar(this, nome, senha)) Resultado.Certo else Resultado.Espera(0)
            } else {
                Conta.entrar(this, nome, senha)
            }
            senha.fill(' ')
            runOnUiThread {
                aTrabalhar = false
                principal.isEnabled = true
                when (resultado) {
                    Resultado.Certo -> oferecerBiometria { oferecerGoogle { abrirAplicacao() } }
                    is Resultado.Errado -> {
                        passe.setText("")
                        dizer("Utilizador ou palavra-passe errados. Ainda tem ${resultado.restantes} tentativa(s).")
                    }
                    is Resultado.Espera -> {
                        passe.setText("")
                        dizer(
                            if (criar) "Não foi possível guardar o acesso neste telemóvel."
                            else "Demasiadas tentativas. Tente outra vez dentro de ${tempo(resultado.segundos)}.",
                        )
                    }
                }
            }
        }
    }

    private fun tempo(segundos: Int) =
        if (segundos >= 120) "${(segundos + 59) / 60} minutos" else "$segundos segundos"

    private fun abrirAplicacao() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    /** Sem a palavra-passe não há como entrar: a única saída é apagar tudo e começar de novo. */
    private fun esqueci() {
        val confirmacao = EditText(this).apply {
            tag = "login-apagar"
            hint = "APAGAR"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val dialogo = AlertDialog.Builder(temaDeJanela())
            .setTitle("Esqueci-me da palavra-passe")
            .setMessage(
                "Não é possível recuperar a palavra-passe. Pode apagar o acesso e criar um novo, " +
                    "mas isso apaga também as equipas, os logótipos, as fotos dos jogadores e as opções guardadas na aplicação.\n\n" +
                    "Os vídeos gravados não são apagados.\n\nEscreva APAGAR para confirmar.",
            )
            .setView(confirmacao)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Apagar tudo", null)
            .create()
        dialogo.setOnShowListener {
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (confirmacao.text.toString().trim().uppercase() == "APAGAR") {
                    Conta.apagarTudo(this)
                    dialogo.dismiss()
                    desenhar()
                } else {
                    confirmacao.error = "Escreva APAGAR"
                }
            }
        }
        dialogo.mostrarFolha()
    }
}

/** Janela para mudar a palavra-passe (chamada a partir das Opções). */
fun Activity.alterarPasse() {
    val contexto = temaDeJanela()
    fun entrada(dica: String, marca: String) = EditText(contexto).apply {
        tag = marca
        hint = dica
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        filters = arrayOf(InputFilter.LengthFilter(Cofre.MAX_PASSE))
    }
    val atual = entrada("Palavra-passe atual", "passe-atual")
    val nova = entrada("Palavra-passe nova", "passe-nova")
    val repetida = entrada("Repita a palavra-passe nova", "passe-repetida")
    val aviso = TextView(contexto).apply { setTextColor(0xFFDC2626.toInt()) }
    val corpo = LinearLayout(contexto).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(contexto.dp(20), contexto.dp(8), contexto.dp(20), 0)
        addView(atual); addView(nova); addView(repetida); addView(aviso)
    }
    val dialogo = AlertDialog.Builder(contexto)
        .setTitle("Mudar a palavra-passe")
        .setView(corpo)
        .setNegativeButton("Cancelar", null)
        .setPositiveButton("Mudar", null)
        .create()
    dialogo.setOnShowListener {
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val erro = Cofre.erroDaPasse(nova.text.toString())
                ?: if (nova.text.toString() != repetida.text.toString()) "As duas palavras-passe novas não são iguais." else null
            if (erro != null) {
                aviso.text = erro
                return@setOnClickListener
            }
            it.isEnabled = false
            val a = atual.text.toString().toCharArray()
            val n = nova.text.toString().toCharArray()
            Thread {
                val r = Conta.alterar(this, a, n)
                a.fill(' '); n.fill(' ')
                runOnUiThread {
                    it.isEnabled = true
                    when (r) {
                        Resultado.Certo -> {
                            dialogo.dismiss()
                            android.widget.Toast.makeText(this, "Palavra-passe mudada.", android.widget.Toast.LENGTH_LONG).show()
                        }
                        is Resultado.Errado -> aviso.text = "A palavra-passe atual está errada. Ainda tem ${r.restantes} tentativa(s)."
                        is Resultado.Espera -> aviso.text = "Demasiadas tentativas. Tente outra vez dentro de ${r.segundos} segundos."
                    }
                }
            }.start()
        }
    }
    dialogo.mostrarFolha()
}
