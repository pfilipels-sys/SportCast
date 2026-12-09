package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** Janela "Controlo por outro telemóvel". */
class EcraComando(
    private val atividade: Activity,
    private val comando: ComandoRemoto,
    private val aoLigar: (String) -> Unit,
    private val aoFechar: () -> Unit,
    private val aoDemonstrar: () -> Unit = {},
) {
    private var estado: TextView? = null

    fun atualizar() {
        estado?.text = comando.descricao()
    }

    private fun qr(texto: String): Bitmap {
        val lado = 320
        val pontos = QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, lado, lado, mapOf(EncodeHintType.MARGIN to 2))
        val cores = IntArray(lado * lado) { i -> if (pontos.get(i % lado, i / lado)) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(cores, lado, lado, Bitmap.Config.ARGB_8888)
    }

    fun mostrar() {
        val contexto = atividade.temaDeJanela()
        val conteudo = LinearLayout(contexto).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(contexto.dp(20), contexto.dp(8), contexto.dp(20), contexto.dp(8))
        }
        conteudo.addView(contexto.titulo("Este telemóvel é a CÂMARA"))
        val codigo = comando.codigo.orEmpty()
        conteudo.addView(TextView(contexto).apply {
            text = codigo
            tag = "codigo-camara"
            textSize = 34f
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.2f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        })
        conteudo.addView(TextView(contexto).apply {
            text = "No outro telemóvel, abra a SportCast, toque em 📱 e escreva este código. " +
                "O comando mostra os botões do desporto escolhido nesta câmara."
        })
        estado = TextView(contexto).apply {
            tag = "estado-comando"
            gravity = Gravity.CENTER
            setTextColor(0xFF6EE7B7.toInt())
            conteudo.addView(this)
        }
        atualizar()

        conteudo.addView(contexto.titulo("Este telemóvel vai ser o COMANDO"))
        val outro = contexto.campo("", "codigo-ligar", 6, "Código de 6 letras")
        conteudo.addView(outro)
        var janela: AlertDialog? = null
        conteudo.addView(
            contexto.botao("Ligar", "ligar-comando", ACENTO) {
                val escrito = outro.text.toString().trim()
                if (escrito.length >= 4) {
                    janela?.dismiss()
                    aoLigar(escrito)
                }
            },
            contexto.margens(),
        )
        conteudo.addView(contexto.titulo("Modo de demonstração"))
        conteudo.addView(TextView(contexto).apply {
            text = "Experimente todas as funções do comando sem outro telemóvel e sem gravar."
        })
        conteudo.addView(
            contexto.botao("Entrar na demonstração", "comando-demonstracao", ACENTO) {
                janela?.dismiss()
                aoDemonstrar()
            },
            contexto.margens(),
        )
        janela = AlertDialog.Builder(contexto)
            .setCustomTitle(contexto.cabecalho(R.drawable.menu_comando, "Comando noutro telemóvel"))
            .setView(ScrollView(contexto).apply { addView(conteudo) })
            .setNegativeButton("Fechar", null)
            .setOnDismissListener {
                estado = null
                aoFechar()
            }
            .mostrarEcraTodo()
    }
}
