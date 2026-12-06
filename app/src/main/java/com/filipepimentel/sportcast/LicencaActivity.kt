package com.filipepimentel.sportcast

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** O identificador do telemóvel, o campo do código e os botões de ativar: usado no ecrã de bloqueio e na janela de Definições. */
fun Activity.painelLicenca(aoAtivar: () -> Unit): LinearLayout {
    val contexto = temaDeJanela()
    val painel = LinearLayout(contexto).apply {
        orientation = LinearLayout.VERTICAL
        tag = "painel-licenca"
    }
    val id = Licenca.id(this)
    painel.addView(contexto.titulo("1 · O seu identificador"))
    painel.addView(TextView(contexto).apply {
        text = id
        tag = "licenca-id"
        textSize = 22f
        letterSpacing = 0.12f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(0xFFF4F6FB.toInt())
        setPadding(contexto.dp(12), contexto.dp(10), contexto.dp(12), contexto.dp(10))
        pintar(SUPERFICIE2, 14)
    })
    painel.addView(contexto.botao("Copiar identificador", "licenca-copiar") {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Identificador", id))
    }, contexto.margens(MATCH_PARENT))
    painel.addView(contexto.titulo("2 · Código de ativação"))
    val codigo = EditText(contexto).apply {
        tag = "licenca-codigo"
        hint = "Cole aqui o código recebido"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        minLines = 3
        textSize = 13f
        setTextColor(0xFFF4F6FB.toInt())
        setHintTextColor(0xFF5B6580.toInt())
        setPadding(contexto.dp(12), contexto.dp(10), contexto.dp(12), contexto.dp(10))
        pintar(SUPERFICIE2, 14)
    }
    painel.addView(codigo, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    val aviso = TextView(contexto).apply { tag = "licenca-aviso"; setTextColor(0xFFFCA5A5.toInt()); setPadding(0, contexto.dp(6), 0, 0) }
    painel.addView(aviso)
    painel.addView(contexto.linha(
        contexto.botao("Colar", "licenca-colar") {
            val texto = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text
            if (texto != null) codigo.setText(texto)
        },
        contexto.botao("ATIVAR", "licenca-ativar", ACENTO) {
            if (Licenca.ativar(this, codigo.text.toString())) {
                aoAtivar()
            } else {
                aviso.text = "Esse código não é válido para este telemóvel."
            }
        },
    ).apply { gravity = Gravity.CENTER })
    painel.addView(contexto.botao("✉ Pedir código por e-mail", "licenca-email") {
        val pedido = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:pfilipels@gmail.com")
            putExtra(Intent.EXTRA_SUBJECT, "Código de ativação SportCast")
            putExtra(Intent.EXTRA_TEXT, "O meu identificador SportCast: $id")
        }
        runCatching { startActivity(pedido) }
    }, contexto.margens(MATCH_PARENT))
    return painel
}

/** Ecrã de bloqueio: aparece quando o teste de 14 dias acaba (ou a data do telemóvel foi alterada). */
class LicencaActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val contexto = temaDeJanela()
        // Vindo da app de códigos neste mesmo telemóvel: ativa logo
        intent.getStringExtra("codigo")?.let { Licenca.ativar(this, it) }
        val estado = Licenca.estado(this)
        val relogio = estado is Licenca.Estado.RelogioAlterado
        val coluna = LinearLayout(contexto).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(contexto.dp(22), contexto.dp(36), contexto.dp(22), contexto.dp(24))
        }
        coluna.addView(TextView(contexto).apply { text = "🔒"; textSize = 48f; gravity = Gravity.CENTER })
        coluna.addView(TextView(contexto).apply {
            text = when {
                relogio -> "Data do telemóvel alterada"
                estado is Licenca.Estado.Terminada -> "Licença terminada"
                else -> "Período de teste terminado"
            }
            tag = "licenca-titulo"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFF4F6FB.toInt())
            gravity = Gravity.CENTER
            setPadding(0, contexto.dp(10), 0, contexto.dp(6))
        })
        coluna.addView(TextView(contexto).apply {
            text = when {
                relogio -> "A data do telemóvel está anterior à última utilização. Corrija a data ou introduza um código de ativação."
                estado is Licenca.Estado.Terminada ->
                    "A sua licença de ${estado.plano.nome} terminou a ${Licenca.data(estado.plano.ultimoDia)}. Para continuar, peça um código de renovação."
                else -> "Os ${Licenca.DIAS} dias de teste acabaram. Para continuar, peça o código de ativação."
            }
            textSize = 14f
            setTextColor(TEXTO_SUAVE)
            gravity = Gravity.CENTER
        })
        coluna.addView(TextView(contexto).apply {
            text = "Planos: " + Licenca.precos()
            tag = "licenca-planos"
            textSize = 13f
            setTextColor(0xFFFF7A1A.toInt())
            gravity = Gravity.CENTER
            setPadding(0, contexto.dp(12), 0, 0)
        })
        val caixa = LinearLayout(contexto).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(contexto.dp(14), contexto.dp(4), contexto.dp(14), contexto.dp(14))
            pintar(SUPERFICIE, 20)
        }
        caixa.addView(painelLicenca {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        })
        coluna.addView(caixa, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, contexto.dp(20), 0, 0) })
        setContentView(ScrollView(contexto).apply {
            setBackgroundColor(FUNDO)
            isFillViewport = true
            addView(coluna, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        })
    }

    override fun onResume() {
        super.onResume()
        // Se entretanto o código ou a data ficaram certos, segue para a entrada
        if (Licenca.permitido(this)) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}
