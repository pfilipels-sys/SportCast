package com.filipepimentel.sportcast.gerador

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.filipepimentel.sportcast.comum.CodigoLicenca

/** Gerador de códigos de ativação da SportCast. A chave privada é criada aqui, na primeira vez, e nunca sai do telemóvel. */
class GeradorActivity : Activity() {
    private companion object {
        const val FUNDO = 0xFF0B1020.toInt()
        const val SUPERFICIE = 0xFF141B2D.toInt()
        const val SUPERFICIE2 = 0xFF1C2540.toInt()
        const val ACENTO = 0xFFFF7A1A.toInt()
        const val SUAVE = 0xFF8A94AD.toInt()
    }

    private val dados by lazy { getSharedPreferences("chaves", Context.MODE_PRIVATE) }
    private lateinit var conteudo: LinearLayout

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (dados.getString("privada", null) == null) {
            val (privada, publica) = CodigoLicenca.novoPar()
            dados.edit().putString("privada", privada).putString("publica", publica).commit()
        }
        conteudo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(24))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(FUNDO)
            isFillViewport = true
            addView(conteudo, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        })
        desenhar()
    }

    private fun texto(t: String, tamanho: Float = 14f, cor: Int = Color.WHITE, negrito: Boolean = false) = TextView(this).apply {
        text = t
        textSize = tamanho
        setTextColor(cor)
        if (negrito) typeface = Typeface.DEFAULT_BOLD
    }

    private fun caixa(titulo: String, vararg filhos: android.view.View) {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(SUPERFICIE)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFF26304D.toInt())
            }
        }
        c.addView(texto(titulo.uppercase(), 11f, SUAVE, true).apply { letterSpacing = 0.08f; setPadding(0, 0, 0, dp(8)) })
        for (f in filhos) c.addView(f)
        conteudo.addView(c, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, dp(8), 0, dp(8)) })
    }

    private fun botao(t: String, principal: Boolean = false, acao: () -> Unit) = TextView(this).apply {
        text = t
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (principal) 0xFF1A0D00.toInt() else Color.WHITE)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = GradientDrawable().apply {
            setColor(if (principal) ACENTO else SUPERFICIE2)
            cornerRadius = dp(14).toFloat()
        }
        setOnClickListener { acao() }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, dp(8), 0, 0) }
    }

    private fun campo(dica: String, linhas: Int = 1) = EditText(this).apply {
        hint = dica
        setHintTextColor(0xFF5B6580.toInt())
        setTextColor(Color.WHITE)
        textSize = 16f
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            (if (linhas > 1) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
        if (linhas > 1) minLines = linhas
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = GradientDrawable().apply {
            setColor(SUPERFICIE2)
            cornerRadius = dp(12).toFloat()
        }
    }

    private fun copiar(rotulo: String, t: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(rotulo, t))
        Toast.makeText(this, "Copiado.", Toast.LENGTH_SHORT).show()
    }

    private fun partilhar(t: String) {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, t)
        }, "Enviar"))
    }

    private fun desenhar() {
        conteudo.removeAllViews()
        val privada = dados.getString("privada", "").orEmpty()
        val publica = dados.getString("publica", "").orEmpty()

        conteudo.addView(texto("SportCast Códigos", 24f, Color.WHITE, true))
        conteudo.addView(texto("Gera o código que desbloqueia a SportCast num telemóvel.", 13f, SUAVE))

        // 1 · Gerar
        val id = campo("Identificador do telemóvel (ex.: 7K2M-9QX4)").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val resultado = texto("", 12f, Color.WHITE).apply { setTextIsSelectable(true); setPadding(0, dp(10), 0, 0) }
        val aviso = texto("", 13f, 0xFFFCA5A5.toInt())
        val acoes = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = android.view.View.GONE }
        var ultimo = ""
        acoes.addView(botao("Copiar código") { copiar("Código", ultimo) })
        acoes.addView(botao("Enviar (WhatsApp, e-mail…)") { partilhar(ultimo) })
        caixa(
            "1 · Gerar código", id,
            botao("GERAR CÓDIGO", true) {
                if (!CodigoLicenca.idValido(id.text.toString())) {
                    aviso.text = "O identificador tem 8 letras ou números, como 7K2M-9QX4."
                    acoes.visibility = android.view.View.GONE
                    resultado.text = ""
                } else {
                    aviso.text = ""
                    ultimo = CodigoLicenca.assinar(privada, id.text.toString())
                    resultado.text = ultimo
                    acoes.visibility = android.view.View.VISIBLE
                }
            },
            aviso, resultado, acoes,
        )

        // 2 · Chave pública
        caixa(
            "2 · Chave pública (para a SportCast)",
            texto("Envie este texto a quem compila a SportCast. Não é secreto.", 12f, SUAVE),
            texto(publica, 11f, Color.WHITE).apply { setTextIsSelectable(true); setPadding(0, dp(8), 0, 0) },
            botao("Copiar chave pública") { copiar("Chave pública", publica) },
            botao("Enviar chave pública") { partilhar(publica) },
        )

        // 3 · Cópia de segurança
        val colada = campo("Colar aqui uma cópia de segurança", 3)
        val estado = texto("", 13f, 0xFFFCA5A5.toInt())
        caixa(
            "3 · Cópia de segurança",
            texto(
                "Se perder este telemóvel ou desinstalar a app, perde a chave e deixa de poder gerar códigos. " +
                    "Guarde a cópia num sítio seguro e NUNCA a partilhe: quem a tiver gera códigos como você.",
                12f, SUAVE,
            ),
            botao("Copiar cópia de segurança") { copiar("Cópia de segurança", CodigoLicenca.copia(privada, publica)) },
            colada,
            estado,
            botao("Restaurar a partir da cópia") {
                val par = CodigoLicenca.lerCopia(colada.text.toString())
                if (par == null) {
                    estado.text = "Essa cópia não é válida."
                } else {
                    dados.edit().putString("privada", par.first).putString("publica", par.second).commit()
                    Toast.makeText(this, "Chave restaurada.", Toast.LENGTH_LONG).show()
                    desenhar()
                }
            },
        )
    }
}
