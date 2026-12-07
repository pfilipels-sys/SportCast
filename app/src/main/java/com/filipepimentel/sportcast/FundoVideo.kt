package com.filipepimentel.sportcast

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import kotlin.math.max

/** Vídeo de fundo em ciclo, sem som, a encher o ecrã, com sombra em cima e em baixo para o texto se ler. */
@SuppressLint("ViewConstructor")
class FundoVideo(contexto: Context, deitado: Boolean) : FrameLayout(contexto) {
    private var leitor: MediaPlayer? = null

    init {
        tag = "fundo-video"
        setBackgroundColor(0xFF090D16.toInt())
        val video = TextureView(contexto)
        addView(video, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addView(object : View(contexto) {
            private val tinta = Paint()
            override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
                tinta.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(0xCC090D16.toInt(), 0x33090D16, 0x33090D16, 0xD9090D16.toInt()),
                    floatArrayOf(0f, 0.26f, 0.5f, 1f), Shader.TileMode.CLAMP,
                )
            }
            override fun onDraw(canvas: Canvas) {
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tinta)
            }
        }, LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val origem = if (deitado) R.raw.abertura_baixo else R.raw.abertura_alto
        video.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(textura: SurfaceTexture, w: Int, h: Int) {
                tocar(video, textura, Uri.parse("android.resource://${contexto.packageName}/$origem"))
            }
            override fun onSurfaceTextureSizeChanged(textura: SurfaceTexture, w: Int, h: Int) {
                leitor?.let { ajustar(video, it.videoWidth, it.videoHeight) }
            }
            override fun onSurfaceTextureDestroyed(textura: SurfaceTexture): Boolean {
                parar()
                return true
            }
            override fun onSurfaceTextureUpdated(textura: SurfaceTexture) {}
        }
    }

    private fun tocar(vista: TextureView, textura: SurfaceTexture, uri: Uri) {
        if (leitor != null) return
        leitor = runCatching {
            MediaPlayer().apply {
                setDataSource(context, uri)
                setSurface(Surface(textura))
                setVolume(0f, 0f)
                isLooping = true
                setOnPreparedListener {
                    ajustar(vista, it.videoWidth, it.videoHeight)
                    it.start()
                }
                // Se o vídeo falhar, fica o fundo escuro
                setOnErrorListener { _, _, _ -> true }
                prepareAsync()
            }
        }.getOrNull()
    }

    private fun ajustar(vista: TextureView, w: Int, h: Int) {
        if (w <= 0 || h <= 0 || vista.width == 0) return
        val escala = max(vista.width.toFloat() / w, vista.height.toFloat() / h)
        vista.setTransform(Matrix().apply {
            setScale(w * escala / vista.width, h * escala / vista.height, vista.width / 2f, vista.height / 2f)
        })
    }

    fun parar() {
        runCatching { leitor?.release() }
        leitor = null
    }
}
