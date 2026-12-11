package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/** Vai ver ao GitHub se há uma versão mais recente do que a instalada. */
object Atualizacoes {
    private const val REPOSITORIO = "pfilipels-sys/SportCast"
    private const val PREFIXO = "sportcast-"

    class Nova(val numero: Int, val link: String)

    /** Devolve a versão mais recente se for maior que [instalada]; null se não houver ou sem internet. */
    fun procurar(instalada: Long): Nova? = runCatching {
        val ligacao = URL("https://api.github.com/repos/$REPOSITORIO/releases?per_page=30").openConnection() as HttpURLConnection
        ligacao.connectTimeout = 6_000
        ligacao.readTimeout = 6_000
        ligacao.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (ligacao.responseCode != 200) return@runCatching null
            val lista = JSONArray(ligacao.inputStream.bufferedReader().use { it.readText() })
            var melhor = 0
            for (i in 0 until lista.length()) {
                val o = lista.getJSONObject(i)
                if (o.optBoolean("draft") || o.optBoolean("prerelease")) continue
                val n = o.optString("tag_name").removePrefix(PREFIXO).toIntOrNull() ?: continue
                if (o.optString("tag_name").startsWith(PREFIXO) && n > melhor) melhor = n
            }
            if (melhor > instalada) Nova(melhor, "https://github.com/$REPOSITORIO/releases/download/$PREFIXO$melhor/SportCast.apk") else null
        } finally {
            ligacao.disconnect()
        }
    }.getOrNull()

    fun versaoInstalada(contexto: Context): Long = runCatching {
        contexto.packageManager.getPackageInfo(contexto.packageName, 0).longVersionCode
    }.getOrDefault(0L)

    /** Em segundo plano: se houver versão nova (e ainda não tiver sido dispensada), pergunta se quer descarregar. */
    fun avisar(atividade: Activity, executar: (Runnable) -> Unit) {
        val preferencias = atividade.getSharedPreferences("atualizacoes", Context.MODE_PRIVATE)
        executar(Runnable {
            val nova = procurar(versaoInstalada(atividade)) ?: return@Runnable
            if (preferencias.getInt("dispensada", 0) >= nova.numero) return@Runnable
            atividade.runOnUiThread {
                if (atividade.isFinishing || atividade.isDestroyed) return@runOnUiThread
                AlertDialog.Builder(atividade, R.style.SportCast_Dialogo)
                    .setTitle("Há uma versão nova")
                    .setMessage("Está disponível a versão ${nova.numero} da SportCast. Quer descarregá-la?")
                    .setPositiveButton("Descarregar") { _, _ -> descarregar(atividade, nova) }
                    .setNegativeButton("Agora não", null)
                    .setNeutralButton("Ignorar esta") { _, _ -> preferencias.edit().putInt("dispensada", nova.numero).apply() }
                    .mostrarFolha()
            }
        })
    }

    /** Caixa com barra de progresso: descarrega o APK e, no fim, oferece a instalação. */
    fun descarregar(atividade: Activity, nova: Nova) {
        val pasta = File(atividade.cacheDir, "atualizacoes").apply { mkdirs() }
        val destino = File(pasta, "SportCast-${nova.numero}.apk")
        val parcial = File(pasta, "SportCast-${nova.numero}.part")
        val cancelado = java.util.concurrent.atomic.AtomicBoolean(false)

        val titulo = TextView(atividade).apply { text = "⬇ A descarregar a versão ${nova.numero}"; textSize = 19f; setTextColor(TEXTO) }
        val texto = TextView(atividade).apply { text = "Não feche a aplicação."; setTextColor(TEXTO2); setPadding(0, atividade.dp(8), 0, atividade.dp(14)) }
        val barra = ProgressBar(atividade, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; isIndeterminate = true }
        val esquerda = TextView(atividade).apply { text = "A ligar…"; setTextColor(TEXTO2); textSize = 12f }
        val direita = TextView(atividade).apply { setTextColor(TEXTO2); textSize = 12f; gravity = Gravity.END }
        val numeros = LinearLayout(atividade).apply {
            addView(esquerda, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(direita, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            setPadding(0, atividade.dp(6), 0, 0)
        }
        val corpo = LinearLayout(atividade).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(atividade.dp(22), atividade.dp(20), atividade.dp(22), atividade.dp(4))
            addView(titulo); addView(texto); addView(barra); addView(numeros)
        }
        val janela = AlertDialog.Builder(atividade, R.style.SportCast_Dialogo)
            .setView(corpo)
            .setCancelable(false)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Instalar", null)
            .mostrarFolha()
        val instalar = janela.getButton(AlertDialog.BUTTON_POSITIVE).apply { visibility = View.GONE }
        val cancelar = janela.getButton(AlertDialog.BUTTON_NEGATIVE)
        cancelar.setOnClickListener {
            cancelado.set(true)
            parcial.delete()
            janela.dismiss()
        }

        fun noEcra(f: () -> Unit) = atividade.runOnUiThread { if (!atividade.isFinishing && !atividade.isDestroyed && janela.isShowing) f() }

        fun falhou() = noEcra {
            titulo.text = "Não foi possível descarregar"
            texto.text = "Verifique a ligação à internet e tente outra vez, ou abra a página de download."
            barra.visibility = View.GONE
            numeros.visibility = View.GONE
            cancelar.text = "Fechar"
            instalar.visibility = View.VISIBLE
            instalar.text = "Abrir página"
            instalar.setOnClickListener {
                runCatching { atividade.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(nova.link))) }
                janela.dismiss()
            }
        }

        fun pronto() = noEcra {
            titulo.text = "✅ Versão ${nova.numero} descarregada"
            texto.text = "Toque em Instalar. O Android pede uma confirmação e a SportCast reinicia."
            barra.isIndeterminate = false
            barra.progress = 100
            cancelar.text = "Mais tarde"
            instalar.visibility = View.VISIBLE
            instalar.setOnClickListener {
                if (!atividade.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(atividade, "Permita à SportCast instalar aplicações e volte a tocar em Instalar.", Toast.LENGTH_LONG).show()
                    runCatching {
                        atividade.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${atividade.packageName}")))
                    }
                    return@setOnClickListener
                }
                runCatching {
                    val uri = FileProvider.getUriForFile(atividade, "${atividade.packageName}.fotos", destino)
                    atividade.startActivity(
                        Intent(Intent.ACTION_VIEW)
                            .setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.onFailure {
                    runCatching { atividade.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(nova.link))) }
                }
            }
        }

        Thread {
            try {
                parcial.delete(); destino.delete()
                val ligacao = URL(nova.link).openConnection() as HttpURLConnection
                ligacao.connectTimeout = 10_000
                ligacao.readTimeout = 15_000
                ligacao.instanceFollowRedirects = true
                try {
                    if (ligacao.responseCode != 200) return@Thread falhou()
                    val total = ligacao.contentLengthLong
                    var lidos = 0L
                    var ultimo = -1
                    ligacao.inputStream.use { entrada ->
                        parcial.outputStream().use { saida ->
                            val bloco = ByteArray(32 * 1024)
                            while (true) {
                                if (cancelado.get()) return@Thread
                                val n = entrada.read(bloco)
                                if (n < 0) break
                                saida.write(bloco, 0, n)
                                lidos += n
                                val percentagem = if (total > 0) (lidos * 100 / total).toInt() else -1
                                if (percentagem != ultimo) {
                                    ultimo = percentagem
                                    val mb = lidos / 1_048_576.0
                                    noEcra {
                                        if (percentagem >= 0) {
                                            barra.isIndeterminate = false
                                            barra.progress = percentagem
                                            esquerda.text = "$percentagem %"
                                            direita.text = "%.1f MB de %.1f MB".format(mb, total / 1_048_576.0)
                                        } else {
                                            esquerda.text = "A descarregar…"
                                            direita.text = "%.1f MB".format(mb)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (lidos < 1_000_000L || (total > 0 && lidos != total) || !parcial.renameTo(destino)) return@Thread falhou()
                    pronto()
                } finally {
                    ligacao.disconnect()
                }
            } catch (e: Exception) {
                if (!cancelado.get()) falhou()
            }
        }.start()
    }
}
