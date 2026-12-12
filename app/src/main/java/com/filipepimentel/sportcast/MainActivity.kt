package com.filipepimentel.sportcast

import android.Manifest
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.util.Rational
import android.view.Display
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.hypot
import kotlin.math.max

private const val ZOOM_INICIAL = 0.6f

class MainActivity : ComponentActivity(), Acoes {
    private val jogo = Jogo()
    private var definicoes = Definicoes()
    private lateinit var memoria: Memoria
    private lateinit var sobreposicao: Sobreposicao
    private lateinit var gravador: Gravador

    // ---------- Câmara ----------
    private var fornecedor: ProcessCameraProvider? = null
    private var camara: Camera? = null
    private var previsao: Preview? = null
    private var video: VideoCapture<Recorder>? = null
    private var zoom = ZOOM_INICIAL
    private var entrega = Entrega()
    private var lentePedida: String? = null
    private var camaras: Camaras? = null
    private var plano: PlanoZoom? = null
    private var naLarga = false
    private var ultimaTroca = 0L
    private var avisouLente = false
    private var aBeliscar = false
    private var distanciaInicial = 0f
    private var zoomInicial = 1f
    /** O ecrã rodou durante uma gravação: a câmara é religada quando esta terminar. */
    private var porReligar = false
    /** Há uma ligação da câmara marcada para daqui a instantes. */
    private var aLigar = false
    private val ligacao = Runnable { ligar() }

    // ---------- Ecrã ----------
    private lateinit var raiz: FrameLayout
    private lateinit var palco: FrameLayout
    private lateinit var ecra: Ecra
    private var comandosVisiveis = true

    // ---------- Equipas, destaques e comando ----------
    private lateinit var equipas: ListaEquipas
    private var ecraEquipas: EcraEquipas? = null
    private lateinit var destaques: Destaques
    /** Destaques pedidos na gravação em curso. */
    private val marcas = mutableListOf<Marca>()
    private var destaquesGuardados = 0
    private val trabalhos = Executors.newSingleThreadExecutor()
    private lateinit var comando: ComandoRemoto
    private var ecraComando: EcraComando? = null

    private val relogio = Handler(Looper.getMainLooper())
    private var segundoDaGravacao = 0L
    private val tique = object : Runnable {
        override fun run() {
            val segundo = gravador.decorridoMs / 1000
            // A contagem do destaque também avança com o cronómetro parado
            val avancou = segundo != segundoDaGravacao
            segundoDaGravacao = segundo
            if (jogo.sincronizar(SystemClock.elapsedRealtime()) || avancou) atualizar()
            relogio.postDelayed(this, 100)
        }
    }
    private val esconderAviso = Runnable { ecra.aviso.visibility = View.GONE }

    private val pedirPermissoes =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (temPermissao(Manifest.permission.CAMERA)) ligarCamara() else semCamara()
            atualizar()
        }

    private val escolherLogo =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) ecraEquipas?.logoEscolhido(Logotipos.importar(this, uri))
        }

    /** Os jogadores anunciados ao lado: desde que a 1.ª parte começa a gravar até iniciar o jogo. */
    private var apresentacao: Apresentacao? = null

    private var chavePlantel = ""

    private fun montarPlantel(): Pair<List<Jogador>, List<Jogador>> {
        val guardadas = runCatching { Equipas.ler(File(filesDir, "equipas.json").readText()) }.getOrDefault(emptyList())
        fun de(equipa: Equipa) = guardadas.firstOrNull { it.sigla == equipa.nome }?.jogadores.orEmpty()
        return de(jogo.casa) to de(jogo.fora)
    }

    private fun montarApresentacao(): Apresentacao? {
        val guardadas = runCatching { Equipas.ler(File(filesDir, "equipas.json").readText()) }.getOrDefault(emptyList())
        fun de(equipa: Equipa) = guardadas.firstOrNull { it.sigla == equipa.nome }?.jogadores.orEmpty()
        val casa = de(jogo.casa)
        val fora = de(jogo.fora)
        return if (casa.isEmpty() && fora.isEmpty()) null else Apresentacao(casa, fora)
    }

    private var fotoPedida: Uri? = null

    private val tirarFoto =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { tirada ->
            fotoPedida?.takeIf { tirada }?.let(::lerFoto)
        }

    private val escolherFoto =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let(::lerFoto) }

    private var opcoesAbertas: EcraOpcoes? = null

    private val escolherLogoPatrocinio =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) opcoesAbertas?.logoPatrocinio(Logotipos.importar(this, uri))
        }

    private val escolherFotoDoJogador =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri -> ecraEquipas?.fotoDoJogador(uri) }

    private fun lerFoto(foto: Uri) {
        ecraEquipas?.aLerFoto()
        LeitorFoto.ler(this, foto) { ecraEquipas?.fotoLida(it) }
    }

    private val criarFicheiro =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            val escrito = runCatching {
                contentResolver.openOutputStream(uri, "wt")!!.use {
                    it.write(Equipas.exportar(equipas.equipas).toByteArray())
                }
            }.isSuccess
            ecraEquipas?.estado(
                if (escrito) "Lista exportada (${equipas.equipas.size} equipas)." else "Não foi possível exportar.",
                escrito,
            )
        }

    private val abrirFicheiro =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) ecraEquipas?.importar(lerTexto(uri))
        }

    private val voltar = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = sairDoComando()
    }

    private var aPerguntarSair = false
    private val voltarGravando = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (comando.emModoComando) {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
                return
            }
            if (aPerguntarSair) return
            aPerguntarSair = true
            if (!gravador.aGravar) {
                confirmar(
                    "Sair da SportCast?",
                    "Quer mesmo sair da aplicação?",
                    "Sair",
                    { aPerguntarSair = false },
                    "Ficar",
                ) { finish() }
                return
            }
            confirmar(
                "⏺ Está a gravar",
                "Se sair agora a gravação pára e o vídeo fica guardado. Quer mesmo sair?",
                "Parar e sair",
                { aPerguntarSair = false },
                "Continuar a gravar",
            ) {
                if (gravador.aGravar) gravador.parar(jogo.nomeFicheiro())
                finish()
            }
        }
    }

    private val rodar = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) {
            // Durante a gravação o vídeo mantém a orientação com que começou
            if (gravador.aGravar) return
            val rotacao = rotacaoDoEcra()
            previsao?.targetRotation = rotacao
            video?.targetRotation = rotacao
        }
    }

    /** Sem sessão aberta (ou depois de muito tempo fora) a aplicação volta ao ecrã de entrada. */
    private var recusada = false
    private var avisouLicenca = false

    private fun irParaEntrada() {
        recusada = true
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Conta.sessaoAberta) {
            irParaEntrada()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)

        memoria = Memoria(this)
        definicoes = memoria.carregar(jogo)
        Paleta.aplicar(this, definicoes)
        equipas = ListaEquipas(this)
        destaques = Destaques(applicationContext)
        gravador = Gravador(applicationContext)
        val emblema = BitmapFactory.decodeResource(resources, R.drawable.emblema)
        sobreposicao = Sobreposicao(jogo.quadro(), Logotipos.recortar(emblema))

        raiz = FrameLayout(this)
        palco = FrameLayout(this)
        raiz.addView(palco, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        comando = ComandoRemoto(this, raiz, ::receber, ::comandoMudou, ::sairDoComando) { jogo.desporto.destaques }
        setContentView(raiz)
        if (definicoes.avisarVersoes) Atualizacoes.avisar(this) { Thread(it).start() }
        aplicarProporcao()
        construirEcra(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
        // O tutorial aparece uma só vez, logo a seguir ao login
        if (savedInstanceState == null && !Tutorial.jaVisto(this) && !isFinishing) {
            Tutorial(this) { ecraInteiro() }.mostrar()
        }
        ecraInteiro()
        onBackPressedDispatcher.addCallback(this, voltar)
        onBackPressedDispatcher.addCallback(this, voltarGravando)
        contarDestaques()

        getSystemService(DisplayManager::class.java).registerDisplayListener(rodar, relogio)

        val pedidas = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (pedidas.all(::temPermissao)) ligarCamara() else pedirPermissoes.launch(pedidas)
    }

    override fun onStart() {
        super.onStart()
        if (recusada) return
        if (!Licenca.permitido(this)) {
            recusada = true
            startActivity(Intent(this, LicencaActivity::class.java))
            finish()
            return
        }
        if (!avisouLicenca) {
            avisouLicenca = true
            val estado = Licenca.estado(this)
            val dias = (estado as? Licenca.Estado.Ativada)?.dias ?: (estado as? Licenca.Estado.EmTeste)?.dias
            if (dias != null && dias <= 7) {
                android.widget.Toast.makeText(
                    this, "A licença termina em $dias dia(s). Peça um código de renovação.", android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
        if (Conta.ausenteDemais()) {
            Conta.bloquear()
            irParaEntrada()
            return
        }
        relogio.post(tique)
    }

    override fun onResume() {
        super.onResume()
        if (recusada) return
        // A permissão pode ter sido dada nas definições do telemóvel
        if (camara == null && !comando.emModoComando && temPermissao(Manifest.permission.CAMERA)) ligarCamara()
    }

    override fun onStop() {
        if (recusada) {
            super.onStop()
            return
        }
        Conta.saiu()
        // Ao sair da aplicação a câmara fecha: termina o vídeo já com o nome certo
        if (gravador.aGravar) gravador.parar(jogo.nomeFicheiro())
        relogio.removeCallbacks(tique)
        guardar()
        super.onStop()
    }

    override fun onDestroy() {
        if (recusada) {
            super.onDestroy()
            return
        }
        getSystemService(DisplayManager::class.java).unregisterDisplayListener(rodar)
        relogio.removeCallbacks(ligacao)
        relogio.removeCallbacks(confirmarLente)
        fornecedor?.unbindAll()
        comando.terminar()
        trabalhos.shutdown() // os destaques em curso acabam de ser criados
        sobreposicao.fechar()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (recusada) return
        if (definicoes.modo == 2) Paleta.aplicar(this, definicoes)
        val deitado = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (deitado != ecra.deitado) {
            construirEcra(deitado)
            if (gravador.aGravar) porReligar = true else religarCamara()
        }
        Folhas.reajustar()
        ecraInteiro()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ecraInteiro()
    }

    private fun ecraInteiro() {
        val barras = WindowCompat.getInsetsController(window, window.decorView)
        barras.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        barras.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun temPermissao(nome: String) =
        ContextCompat.checkSelfPermission(this, nome) == PackageManager.PERMISSION_GRANTED

    private fun rotacaoDoEcra(): Int =
        getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.rotation
            ?: Surface.ROTATION_0

    /** Largura a dividir pela altura do espaço onde se vê a câmara. */
    private fun formaDoEcra(): Rational {
        var largura = raiz.width
        var altura = raiz.height
        // Ainda sem medidas, ou com as de antes de o telemóvel rodar: usa as do ecrã
        if (largura == 0 || altura == 0 || (largura > altura) != ecra.deitado) {
            val medidas = DisplayMetrics()
            @Suppress("DEPRECATION")
            getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
                .getRealMetrics(medidas)
            val maior = maxOf(medidas.widthPixels, medidas.heightPixels)
            val menor = minOf(medidas.widthPixels, medidas.heightPixels)
            largura = if (ecra.deitado) maior else menor
            altura = if (ecra.deitado) menor else maior
        }
        return Rational(largura, altura)
    }

    /** Que orientações o ecrã pode ter neste momento. */
    private fun aplicarProporcao() {
        requestedOrientation = when {
            gravador.aGravar -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            comando.emModoComando -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            definicoes.proporcao == Proporcao.HORIZONTAL -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            definicoes.proporcao == Proporcao.VERTICAL -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
    }

    /** Desenha o ecrã principal, ao baixo ou ao alto, mantendo o que estava à vista. */
    private fun construirEcra(deitado: Boolean) {
        val anterior = if (::ecra.isInitialized) ecra else null
        val novo = Ecra(this, deitado, this)
        ecra = novo
        palco.removeAllViews()
        palco.addView(novo.raiz, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        ViewCompat.requestApplyInsets(novo.raiz)
        novo.textoAviso.setOnClickListener { novo.aviso.visibility = View.GONE }
        novo.accoesDoAviso.visibility = View.GONE
        if (anterior != null && anterior.aviso.visibility == View.VISIBLE) {
            relogio.removeCallbacks(esconderAviso)
            mostrarAviso(anterior.textoAviso.text.toString())
        }
        novo.mostrarComandos(comandosVisiveis)
        previsao?.setSurfaceProvider(novo.imagem.surfaceProvider)
        atualizar()
        if (anterior != null && !temPermissao(Manifest.permission.CAMERA)) semCamara()
    }

    // ---------- Câmara ----------

    private fun ligarCamara() {
        val futuro = ProcessCameraProvider.getInstance(this)
        futuro.addListener({
            if (isDestroyed) return@addListener
            try {
                val p = futuro.get()
                fornecedor = p
                val c = Camaras(applicationContext, p)
                camaras = c
                plano = c.planear()
                naLarga = plano?.usaLarga(zoom, false) == true
                religarCamara()
            } catch (e: Exception) {
                Log.e("SportCast", "Não foi possível abrir a câmara", e)
                mostrarAviso("Não foi possível abrir a câmara: ${e.message}", fixo = true)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * Pede para (re)ligar a câmara. Espera um instante, porque ao abrir ou ao rodar chegam
     * vários pedidos seguidos e a câmara não gosta de ser ligada duas vezes de rajada.
     */
    private fun religarCamara() {
        porReligar = false
        aLigar = true
        relogio.removeCallbacks(ligacao)
        relogio.removeCallbacks(confirmarLente)
        relogio.postDelayed(ligacao, 500)
        atualizar()
    }

    private fun ligar() {
        aLigar = false
        if (gravador.aGravar) {
            porReligar = true
            return
        }
        val p = fornecedor ?: return
        if (comando.emModoComando) return
        runCatching { associar(p) }
            .onFailure {
                Log.e("SportCast", "Não foi possível abrir a câmara", it)
                mostrarAviso("Não foi possível abrir a câmara: ${it.message}", fixo = true)
            }
        atualizar()
    }

    /** Desliga o que estiver ligado e liga a lente que corresponde ao zoom atual. */
    private fun associar(p: ProcessCameraProvider) {
        val rotacao = rotacaoDoEcra()
        val formato = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .build()
        val atual = plano
        val larga = atual?.larga?.takeIf { naLarga }
        val construtorDaPrevisao = Preview.Builder()
            .setResolutionSelector(formato)
            .setTargetRotation(rotacao)
        val novaEntrega = Entrega()
        Camera2Interop.Extender(construtorDaPrevisao).setSessionCaptureCallback(novaEntrega)
        val alta = definicoes.qualidade == "1080"
        val pretendida = if (alta) Quality.FHD else Quality.HD
        val gravacao = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(pretendida, FallbackStrategy.lowerQualityOrHigherThan(pretendida))
            )
            .setAspectRatio(AspectRatio.RATIO_16_9)
            .setTargetVideoEncodingBitRate(if (alta) 8_000_000 else 4_500_000)
            .build()
        val construtorDoVideo = VideoCapture.Builder(gravacao)
        // Uma lente interna tem de ser pedida assim: como o placar é desenhado no vídeo,
        // a CameraX junta as duas saídas e ignora a lente indicada no seletor de câmara
        val fisica = larga?.fisica
        if (fisica != null && Build.VERSION.SDK_INT >= 28) {
            Camera2Interop.Extender(construtorDaPrevisao).setPhysicalCameraId(fisica)
            Camera2Interop.Extender(construtorDoVideo).setPhysicalCameraId(fisica)
        }
        val nova = construtorDaPrevisao.build()
        nova.setSurfaceProvider(ecra.imagem.surfaceProvider)
        val saida = construtorDoVideo.build()
        saida.targetRotation = rotacao

        p.unbindAll()
        camara = null
        // Em automático, a imagem tem a forma do ecrã e enche-o todo (como na versão web);
        // em 16:9 ou 9:16 vê-se exatamente o que fica gravado, com barras se sobrar ecrã
        val encher = definicoes.proporcao == Proporcao.AUTOMATICA
        val proporcao = when {
            encher -> formaDoEcra()
            ecra.deitado -> Rational(16, 9)
            else -> Rational(9, 16)
        }
        ecra.imagem.scaleType =
            if (encher) PreviewView.ScaleType.FILL_CENTER else PreviewView.ScaleType.FIT_CENTER
        val usos = UseCaseGroup.Builder()
            .setViewPort(ViewPort.Builder(proporcao, rotacao).build())
            .addUseCase(nova)
            .addUseCase(saida)
            .addEffect(sobreposicao.novoEfeito())
            .build()
        previsao = nova
        video = saida

        camara = if (atual != null && larga != null) {
            try {
                p.bindToLifecycle(this, camaras!!.seletor(larga), usos)
            } catch (e: Exception) {
                // Há telemóveis que anunciam a lente mas não a deixam usar
                Log.e("SportCast", "A grande angular não abriu", e)
                plano = PlanoZoom(atual.principal)
                naLarga = false
                mostrarAviso("Este telemóvel não deixou abrir a grande angular.")
                return associar(p)
            }
        } else {
            p.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, usos)
        }
        entrega = novaEntrega
        lentePedida = fisica
        relogio.removeCallbacks(confirmarLente)
        if (fisica != null) relogio.postDelayed(confirmarLente, 5_000)
        aplicarZoom()
        if (ecra.textoAviso.text.startsWith("A aplicação precisa")) ecra.aviso.visibility = View.GONE
        atualizar()
    }

    /** Há telemóveis que aceitam o pedido da lente interna e depois não entregam imagem. */
    private val confirmarLente = Runnable {
        val atual = plano ?: return@Runnable
        val visivel = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (!naLarga || entrega.imagens > 0 || !visivel || gravador.aGravar || comando.emModoComando) {
            return@Runnable
        }
        plano = PlanoZoom(atual.principal)
        naLarga = false
        mostrarAviso("A grande angular não entregou imagem. Ficou a lente principal.")
        religarCamara()
    }

    /** Muda o zoom; troca de lente quando se atravessa o 1× (nunca durante a gravação). */
    private fun definirZoom(valor: Float) {
        val atual = plano ?: return
        val desejado = valor.coerceIn(atual.min, atual.max)
        val querLarga = atual.usaLarga(desejado, naLarga)
        if (querLarga != naLarga) {
            if (gravador.aGravar) {
                if (querLarga && !avisouLente) {
                    avisouLente = true
                    mostrarAviso(
                        "Durante a gravação não se muda de lente.\n" +
                            "Para usar a grande angular, comece a gravar em ${textoDeZoom(atual.min)}.",
                    )
                }
            } else if (SystemClock.elapsedRealtime() - ultimaTroca > 700) {
                ultimaTroca = SystemClock.elapsedRealtime()
                naLarga = querLarga
                zoom = desejado
                fornecedor?.let { p ->
                    runCatching { associar(p) }
                        .onFailure { mostrarAviso("Não foi possível mudar de lente: ${it.message}") }
                }
                return
            }
        }
        val faixa = atual.faixa(naLarga)
        zoom = desejado.coerceIn(faixa.start, faixa.endInclusive)
        aplicarZoom()
    }

    private fun aplicarZoom() {
        val c = camara ?: return
        val atual = plano ?: return
        val faixa = atual.faixa(naLarga)
        zoom = zoom.coerceIn(faixa.start, faixa.endInclusive)
        c.cameraControl.setZoomRatio(atual.razao(zoom, naLarga))
        ecra.mostrarZoom(textoDeZoom(zoom))
    }

    private fun textoDeZoom(v: Float) = String.format(Locale.US, "%.1f×", v)

    /** Toque no valor do zoom: alterna entre o mais aberto e o 1×. */
    override fun zoom() {
        val atual = plano ?: return
        val aberto = max(ZOOM_INICIAL, atual.min)
        ultimaTroca = 0
        definirZoom(if (zoom > aberto + 0.05f) aberto else 1f)
    }

    /**
     * Zoom com dois dedos, em qualquer ponto do ecrã (mesmo sobre os botões): acompanha a
     * distância entre os dedos desde o primeiro milímetro.
     */
    override fun dispatchTouchEvent(evento: MotionEvent): Boolean {
        val acao = evento.actionMasked
        val semCamaraNoEcra = comando.emModoComando || raiz.findViewWithTag<View>("abertura") != null
        if (evento.pointerCount >= 2 && !aBeliscar && !semCamaraNoEcra) {
            aBeliscar = true
            distanciaInicial = 0f
            // O botão por baixo do primeiro dedo deixa de contar como toque
            val cancelar = MotionEvent.obtain(evento)
            cancelar.action = MotionEvent.ACTION_CANCEL
            super.dispatchTouchEvent(cancelar)
            cancelar.recycle()
        }
        if (!aBeliscar) return super.dispatchTouchEvent(evento)

        if (evento.pointerCount >= 2 && acao == MotionEvent.ACTION_MOVE) {
            val distancia = hypot(evento.getX(0) - evento.getX(1), evento.getY(0) - evento.getY(1))
            if (distanciaInicial <= 0f) {
                distanciaInicial = max(distancia, dp(24).toFloat())
                zoomInicial = zoom
            } else {
                definirZoom(zoomInicial * distancia / distanciaInicial)
            }
        } else if (acao == MotionEvent.ACTION_POINTER_DOWN || acao == MotionEvent.ACTION_POINTER_UP) {
            distanciaInicial = 0f // mudaram os dedos: recomeça a partir do zoom atual
        } else if (acao == MotionEvent.ACTION_UP || acao == MotionEvent.ACTION_CANCEL) {
            aBeliscar = false
        }
        return true
    }

    private fun mostrarCamaras() {
        val relatorio = camaras?.relatorio(plano, lentePedida, entrega) ?: return
        AlertDialog.Builder(this, R.style.SportCast_Dialogo)
            .setTitle("Câmaras deste telemóvel")
            .setMessage(relatorio)
            .setPositiveButton("Partilhar") { _, _ ->
                val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, relatorio)
                abrirFora(Intent.createChooser(envio, "Partilhar"))
            }
            .setNegativeButton("Fechar", null)
            .setOnDismissListener { ecraInteiro() }
            .mostrarEcraTodo()
    }

    private fun semCamara() {
        mostrarAviso(
            "A aplicação precisa da câmara para filmar o jogo.\nToque aqui para dar a permissão.",
            fixo = true,
        )
        ecra.textoAviso.setOnClickListener {
            abrirFora(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }
    }

    // ---------- Gravação ----------

    override fun gravar() {
        if (gravador.aGravar) {
            gravador.parar(jogo.nomeFicheiro())
            return
        }
        val saida = video ?: return
        if (camara == null || aLigar || comando.emModoComando) return
        try {
            marcas.clear()
            ecra.aviso.visibility = View.GONE
            gravador.iniciar(saida, nome = { jogo.nomeFicheiro() }, aoMudar = ::atualizar, aoTerminar = ::terminou)
            aplicarProporcao()
            // Só ao começar a gravar a 1.ª parte, antes de o jogo começar
            apresentacao = if (jogo.parte == 0 && !jogo.aContar && jogo.segundos == 0 && !jogo.podeDesfazer &&
                jogo.casa.golos == 0 && jogo.fora.golos == 0) montarApresentacao() else null
            atualizar()
        } catch (e: Exception) {
            Log.e("SportCast", "Não foi possível gravar", e)
            mostrarAviso("Não foi possível gravar: ${e.message}")
        }
    }

    private fun terminou(r: VideoGuardado) {
        apresentacao = null
        val pedidos = marcas.toList()
        marcas.clear()
        if (isDestroyed) return
        aplicarProporcao()
        if (porReligar) religarCamara()
        val mensagem = if (r.nome == null) {
            r.aviso.orEmpty()
        } else {
            val pasta = if (Build.VERSION.SDK_INT >= 29) "Filmes/SportCast" else "pasta da aplicação"
            val tamanho = r.resolucao?.let { " ($it)" }.orEmpty()
            listOfNotNull(r.aviso, "Vídeo guardado em $pasta$tamanho:", r.nome).joinToString("\n")
        }
        val origem = r.uri
        if (pedidos.isEmpty() || origem == null || r.nome == null) {
            mostrarAviso(mensagem, video = origem.takeIf { r.nome != null })
            return
        }
        mostrarAviso("$mensagem\n⭐ A criar ${pedidos.size} destaque(s)…", fixo = true, video = origem)
        val criador = destaques
        trabalhos.execute {
            val criados = pedidos.count { criador.cortar(origem, it) }
            relogio.post {
                if (isDestroyed) return@post
                val falharam = pedidos.size - criados
                var resultado = "$mensagem\n⭐ $criados destaque(s) guardado(s)"
                if (falharam > 0) resultado += " ($falharam falhou)"
                mostrarAviso(resultado, video = origem)
                contarDestaques()
            }
        }
    }

    /** Abre outra aplicação, sem fazer fechar a janela por engano durante a gravação. */
    private fun abrirFora(intencao: Intent) {
        if (gravador.aGravar) {
            mostrarAviso("Pare primeiro a gravação: abrir outra janela terminava o vídeo.")
            return
        }
        try {
            startActivity(intencao)
        } catch (e: ActivityNotFoundException) {
            mostrarAviso("Não há nenhuma aplicação para abrir isto.")
        }
    }

    private fun verVideo(uri: Uri) {
        if (uri.scheme == "file") {
            mostrarAviso("Abra o vídeo na pasta da aplicação.")
            return
        }
        abrirFora(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    private fun partilharVideo(uri: Uri) {
        if (uri.scheme == "file") {
            mostrarAviso("Partilhe o vídeo a partir da pasta da aplicação.")
            return
        }
        val envio = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        envio.clipData = ClipData.newRawUri("", uri)
        abrirFora(Intent.createChooser(envio, "Partilhar vídeo"))
    }

    private fun mostrarAviso(mensagem: String, fixo: Boolean = false, video: Uri? = null) {
        relogio.removeCallbacks(esconderAviso)
        ecra.textoAviso.setOnClickListener { ecra.aviso.visibility = View.GONE }
        ecra.textoAviso.text = mensagem
        val comBotoes = video != null && video.scheme != "file"
        ecra.accoesDoAviso.visibility = if (comBotoes) View.VISIBLE else View.GONE
        if (video != null) {
            ecra.botaoVer.setOnClickListener { verVideo(video) }
            ecra.botaoPartilhar.setOnClickListener { partilharVideo(video) }
        }
        ecra.aviso.visibility = View.VISIBLE
        if (!fixo) relogio.postDelayed(esconderAviso, if (comBotoes) 15_000 else 6_000)
    }

    // ---------- Destaques ----------

    private fun destaqueADecorrer() = gravador.aGravar &&
        marcas.lastOrNull()?.let { gravador.decorridoMs < it.instanteMs + Marca.DEPOIS } == true

    /** Toque no botão: pergunta o tipo de destaque. O instante e o resultado são os do toque. */
    override fun destaque() {
        if (!definicoes.destaques || destaqueADecorrer()) return
        if (!gravador.aGravar) {
            mostrarAviso("O destaque é cortado do vídeo do jogo: comece primeiro a gravar.")
            return
        }
        val instante = gravador.decorridoMs
        val tipos = jogo.desporto.destaques
        val nomes = tipos.map { jogo.nomeDestaque(it) }
        android.app.AlertDialog.Builder(this, R.style.SportCast_Dialogo)
            .setTitle("⭐ Que tipo de destaque?")
            .setItems(tipos.toTypedArray()) { _, i ->
                if (gravador.aGravar && !destaqueADecorrer()) {
                    marcas.add(Marca(instante, nomes[i]))
                    atualizar()
                }
            }
            .setNegativeButton("Cancelar", null)
            .setOnDismissListener { ecraInteiro() }
            .mostrarEcraTodo()
    }

    /** Pedido do comando remoto: o tipo já vem escolhido no comando (sem tipo fica "Destaque"). */
    private fun destaqueRemoto(tipo: String?) {
        if (!definicoes.destaques || destaqueADecorrer()) return
        if (!gravador.aGravar) {
            mostrarAviso("O destaque é cortado do vídeo do jogo: comece primeiro a gravar.")
            return
        }
        marcas.add(Marca(gravador.decorridoMs, jogo.nomeDestaque(tipo)))
        atualizar()
    }

    private fun contarDestaques() {
        trabalhos.execute {
            val n = runCatching { destaques.listar().size }.getOrDefault(0)
            relogio.post {
                if (isDestroyed) return@post
                destaquesGuardados = n
                atualizar()
            }
        }
    }

    override fun verDestaques() {
        EcraDestaques(
            this, destaques, marcas.size,
            ver = { verVideo(it.uri) },
            partilhar = { partilharVideo(it.uri) },
            aoApagar = ::contarDestaques,
            aoFechar = ::ecraInteiro,
        ).mostrar()
    }

    // ---------- Equipas ----------

    private fun lerTexto(uri: Uri): String? = runCatching {
        contentResolver.openInputStream(uri)!!.use { entrada ->
            // Um ficheiro de equipas nunca é grande
            val dados = java.io.ByteArrayOutputStream()
            val bloco = ByteArray(64 * 1024)
            while (dados.size() < 5_000_000) {
                val lidos = entrada.read(bloco)
                if (lidos < 0) break
                dados.write(bloco, 0, lidos)
            }
            dados.toString("UTF-8")
        }
    }.getOrNull()

    /** As janelas de ficheiros tiram a aplicação da frente, o que terminaria o vídeo. */
    private fun comFicheiros(acao: () -> Unit) {
        if (gravador.aGravar) {
            ecraEquipas?.estado("Pare primeiro a gravação para escolher ficheiros.", false)
            return
        }
        runCatching(acao).onFailure { ecraEquipas?.estado("Não foi possível abrir os ficheiros.", false) }
    }

    override fun equipas() {
        ecraEquipas = EcraEquipas(
            this, equipas, jogo, ::mudou,
            pedirLogo = { comFicheiros { escolherLogo.launch("image/*") } },
            pedirExportacao = { comFicheiros { criarFicheiro.launch("equipas-sportcast.json") } },
            pedirImportacao = {
                comFicheiros {
                    abrirFicheiro.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
            },
            pedirFoto = { tirar ->
                comFicheiros {
                    if (tirar) {
                        val pasta = File(cacheDir, "fotos").apply { mkdirs() }
                        val uri = FileProvider.getUriForFile(this, "$packageName.fotos", File(pasta, "lista.jpg"))
                        fotoPedida = uri
                        tirarFoto.launch(uri)
                    } else {
                        escolherFoto.launch("image/*")
                    }
                }
            },
            pedirFotoDoJogador = { comFicheiros { escolherFotoDoJogador.launch("image/*") } },
            aoFechar = {
                ecraEquipas = null
                ecraInteiro()
            },
        ).also { it.mostrar() }
    }

    // ---------- Comando por outro telemóvel ----------

    override fun comando() {
        comando.receber()
        ecraComando = EcraComando(this, comando, ::comandarOutro, {
            ecraComando = null
            ecraInteiro()
        }, ::demonstracao).also { it.mostrar() }
        atualizar()
    }

    private fun comandoMudou() {
        ecraComando?.atualizar()
        atualizar()
    }

    private fun receber(pedido: Pedido) {
        when (pedido) {
            is Pedido.Golo -> golo(pedido.lado, pedido.diferenca)
            is Pedido.Falta -> faltas(pedido.lado, pedido.diferenca)
            Pedido.Servico -> servico()
            is Pedido.Exclusao -> excluir(pedido.lado)
            Pedido.Tempo -> tempo()
            Pedido.Parte -> parte()
            Pedido.Gravacao -> gravar()
            is Pedido.Destaque -> destaqueRemoto(pedido.tipo)
            is Pedido.Jogador -> acaoDeJogador(pedido.lado, pedido.numero, pedido.tipo)
            Pedido.Anular -> anularAcaoDeJogador()
        }
    }

    /** Demonstração do comando: abre a página do comando com um jogo simulado. */
    private fun demonstracao() = entrarNoComando { comando.demonstrar() }

    private fun comandarOutro(codigo: String) = entrarNoComando { comando.comandar(codigo) }

    private fun entrarNoComando(abrir: () -> Unit) {
        if (gravador.aGravar) {
            mostrarAviso("Pare primeiro a gravação.")
            return
        }
        comando.terminar()
        abrir()
        relogio.removeCallbacks(ligacao)
        aLigar = false
        fornecedor?.unbindAll()
        camara = null
        voltar.isEnabled = true
        aplicarProporcao()
        atualizar()
    }

    private fun sairDoComando() {
        if (!comando.emModoComando) return
        comando.fechar()
        voltar.isEnabled = false
        aplicarProporcao()
        ecraInteiro()
        if (fornecedor == null) ligarCamara() else religarCamara()
        atualizar()
    }

    // ---------- Jogo ----------

    override fun golo(lado: Lado, diferenca: Int) {
        // Sem cronómetro (voleibol, ténis) o jogo começa no primeiro ponto: os jogadores saem do ecrã
        if (!jogo.desporto.temRelogio && diferenca > 0) apresentacao = null
        // Retirar um golo/ponto não leva marca de água
        semFesta = diferenca < 0
        jogo.golo(lado, diferenca)
        mudou()
        semFesta = false
    }

    override fun faltas(lado: Lado, diferenca: Int) {
        jogo.falta(lado, diferenca)
        mudou()
    }

    override fun servico() {
        jogo.trocarServico()
        mudou()
    }

    override fun desportos() {
        if (gravador.aGravar) {
            mostrarAviso("Pare primeiro a gravação para mudar de desporto.")
            return
        }
        EcraDesportos(this, jogo.desporto, ::mudarDesporto, ::ecraInteiro).mostrar()
    }

    private fun mudarDesporto(novo: Desporto) {
        if (novo == jogo.desporto) return
        val aMeio = jogo.segundos > 0 || jogo.casa.golos > 0 || jogo.fora.golos > 0 ||
            jogo.casa.sets > 0 || jogo.fora.sets > 0 || jogo.podeDesfazer
        val mudar = {
            jogo.mudarDesporto(novo)
            apresentacao = null
            mudou()
        }
        if (aMeio) {
            confirmar(
                "Mudar para ${novo.titulo}?",
                "O jogo em curso volta a zero (resultado, tempo, partes, faltas). " +
                    "Os nomes, as cores e os logótipos das equipas mantêm-se.",
                "Mudar", ::ecraInteiro, acao = mudar,
            )
        } else {
            mudar()
        }
    }

    /** Ação de um jogador vinda do comando: conta para o jogador e, se for o caso, para a equipa. */
    private fun acaoDeJogador(lado: Lado, numero: String, tipo: String) {
        if (jogo.desporto.soRelogio) return
        val e = jogo.estatistica(lado, numero)
        var feito = true
        when (tipo) {
            "goal", "goal2", "goal3" -> {
                val pontos = if (tipo == "goal2") 2 else if (tipo == "goal3") 3 else 1
                golo(lado, pontos)
                e.golos += pontos
                jogo.acoesJogadores.addLast(AcaoJogador(lado, numero, tipo, pontos))
                feito = false
            }
            "penalty" -> if (jogo.excluir(lado, SystemClock.elapsedRealtime())) e.exclusoes++ else return
            "foul" -> { jogo.falta(lado, 1); e.faltas++ }
            "yellow" -> e.amarelos++
            "red" -> e.vermelhos++
            else -> return
        }
        if (feito) jogo.acoesJogadores.addLast(AcaoJogador(lado, numero, tipo))
        while (jogo.acoesJogadores.size > 200) jogo.acoesJogadores.removeFirst()
        mudou()
    }

    /** "Anular último" do comando: desfaz a última ação de jogador. */
    private fun anularAcaoDeJogador() {
        val a = jogo.acoesJogadores.removeLastOrNull() ?: return
        val e = jogo.estatistica(a.lado, a.numero)
        when (a.tipo) {
            "goal", "goal2", "goal3" -> { golo(a.lado, -1); e.golos = maxOf(0, e.golos - a.diferenca) }
            "penalty" -> {
                val lista = jogo.equipa(a.lado).exclusoes
                if (lista.isNotEmpty()) jogo.anularExclusao(a.lado, lista.lastIndex)
                e.exclusoes = maxOf(0, e.exclusoes - 1)
            }
            "foul" -> { jogo.falta(a.lado, -1); e.faltas = maxOf(0, e.faltas - 1) }
            "yellow" -> e.amarelos = maxOf(0, e.amarelos - 1)
            "red" -> e.vermelhos = maxOf(0, e.vermelhos - 1)
        }
        mudou()
    }

    override fun excluir(lado: Lado) {
        if (jogo.excluir(lado, SystemClock.elapsedRealtime())) mudou()
    }

    override fun anularExclusao(lado: Lado, indice: Int) {
        jogo.anularExclusao(lado, indice)
        mudou()
    }

    override fun tempo() {
        jogo.alternar(SystemClock.elapsedRealtime())
        if (jogo.aContar) apresentacao = null // o jogo começou: os jogadores saem do ecrã
        mudou()
    }

    override fun parte() {
        jogo.proximaParte()
        mudou()
    }

    override fun reiniciarTempo() {
        confirmar(
            "Reiniciar o tempo?", "O cronómetro volta a 00:00. O resultado mantém-se.",
            "Reiniciar tempo", ::ecraInteiro,
        ) {
            jogo.reiniciarTempo()
            mudou()
        }
    }

    override fun som() {
        gravador.semSom = !gravador.semSom
        atualizar()
    }

    override fun mostrarOuEsconder() {
        comandosVisiveis = !comandosVisiveis
        ecra.mostrarComandos(comandosVisiveis)
    }

    /** O botão ⚙: atalhos e famílias de opções. */
    override fun opcoes() {
        EcraDefinicoes(
            this, comando.ligados > 0, ::equipas, ::comando,
            abrir = { familia -> opcoesDe(familia) },
            aoFechar = { if (opcoesAbertas == null) ecraInteiro() },
        ).mostrar()
    }

    private fun opcoesDe(familia: Familia) {
        val textoDoZoom = plano?.let {
            "Zoom: ${textoDeZoom(it.min)} a ${textoDeZoom(it.max)} (com dois dedos)"
        }
        opcoesAbertas = EcraOpcoes(
            this, familia, jogo, definicoes, gravador.aGravar, textoDoZoom, ::mostrarCamaras,
            pedirLogoPatrocinio = { runCatching { escolherLogoPatrocinio.launch("image/*") } },
            aoGuardar = { mudouCamara ->
                val antes = listOf(Paleta.claro, Paleta.estiloBotoes, Paleta.estiloIcones)
                Paleta.aplicar(this, definicoes)
                val mudouAspeto = antes != listOf(Paleta.claro, Paleta.estiloBotoes, Paleta.estiloIcones)
                if (mudouAspeto && !gravador.aGravar) {
                    construirEcra(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                    religarCamara()
                }
                mudou()
                if (mudouCamara && !gravador.aGravar) {
                    aplicarProporcao()
                    religarCamara()
                }
            },
            aoFechar = {
                opcoesAbertas = null
                ecraInteiro()
            },
            aoVoltar = { window.decorView.post { opcoes() } },
        ).also { it.mostrar() }
    }

    // ---------- Estado ----------

    /** Atualiza o marcador do vídeo, os botões e o comando remoto. */
    private var placarAnterior: String? = null
    private var golo = 0
    private var goloEm = 0L
    private var semFesta = false

    private fun atualizar() {
        val base = jogo.quadro()
        // Mudança no resultado do mesmo desporto = alguém marcou: o marcador gravado pisca
        val placar = "${jogo.desporto.name}|${base.colunasCasa}|${base.colunasFora}"
        val anterior = placarAnterior
        placarAnterior = placar
        if (anterior != null && anterior != placar && anterior.substringBefore('|') == jogo.desporto.name) {
            val antes = anterior.substringAfter('|').split("|")
            val casaMudou = antes.getOrNull(0) != base.colunasCasa.toString()
            // Um novo jogo volta a zeros: aí não há nada a festejar
            if (!semFesta && (if (casaMudou) base.colunasCasa else base.colunasFora).any { it != "0" }) {
                golo = if (casaMudou) 1 else 2
                goloEm = SystemClock.elapsedRealtime()
            }
        }
        sobreposicao.quadro = base.copy(palavraGolo = when { jogo.desporto.porSets -> "PONTO!"; jogo.desporto.placar == TipoPlacar.BASQUETE -> "CESTO!"; else -> "GOLO!" }, golo = golo, goloEm = goloEm, apresentacao = apresentacao, patrocinioTexto = definicoes.patrocinioTexto, patrocinioLogo = definicoes.patrocinioLogo, tema = definicoes.tema, patrocinioTema = definicoes.patrocinioTema, patrocinioVelocidade = definicoes.patrocinioVelocidade, marcaGolo = if (definicoes.marcaGolo) MarcaGolo(definicoes.marcaGoloPosicao, definicoes.marcaGoloTamanho, definicoes.marcaGoloOpacidade, definicoes.marcaGoloAnimacao) else null)
        val e = ecra
        e.apresentar(apresentacao != null)
        e.botaoTempo.text = if (jogo.aContar) "⏸" else "▶"
        e.botaoTempo.contentDescription = when {
            jogo.aContar -> "Pausar"
            jogo.segundos > 0 -> "Retomar"
            else -> "Iniciar"
        }
        e.botaoTempo.pintarRedondo(if (jogo.aContar) LARANJA else VERDE)
        e.adaptar(jogo.desporto)
        e.botaoParte.text = jogo.partes[jogo.parte]
        e.botaoGravar.text =
            if (gravador.aGravar) "● REC\n${Jogo.formatar(gravador.segundos.toInt())}" else "REC"
        e.botaoGravar.pintarRedondo(VERMELHO)
        val pronta = gravador.aGravar || (camara != null && !aLigar)
        e.botaoGravar.isEnabled = pronta
        e.botaoGravar.alpha = if (pronta) 1f else 0.5f
        e.botaoSom.visibility =
            if (temPermissao(Manifest.permission.RECORD_AUDIO)) View.VISIBLE else View.GONE
        e.botaoSom.text = if (gravador.semSom) "🔇" else "🎤"
        e.botaoSom.contentDescription = if (gravador.semSom) "Sem som" else "Microfone"
        e.botaoSom.pintarNeon(if (gravador.semSom) VERMELHO else FUNDO_NEON)
        e.textoZoom.text = textoDeZoom(zoom)

        val aDecorrer = destaqueADecorrer()
        e.botaoDestaque.visibility = if (definicoes.destaques) View.VISIBLE else View.GONE
        e.botaoDestaque.text = if (aDecorrer) {
            val falta = marcas.last().instanteMs + Marca.DEPOIS - gravador.decorridoMs
            "★ A gravar ${(falta + 999) / 1000}s"
        } else {
            "★ DESTAQUE"
        }
        e.botaoDestaque.alpha = if (gravador.aGravar && !aDecorrer) 1f else 0.65f
        val quantos = destaquesGuardados + marcas.size
        e.botaoDestaques.text = "★ $quantos"
        e.botaoDestaques.visibility = if (definicoes.destaques || quantos > 0) View.VISIBLE else View.GONE
        e.botaoOpcoes.pintarNeon(if (comando.ligados > 0) VERDE else FUNDO_NEON)

        for ((botao, equipa) in listOf(e.golosCasa to jogo.casa, e.golosFora to jogo.fora)) {
            botao.golosComLogo(Paleta.golosLogo, equipa, e.textoDePontuar())
            botao.pintar(equipa.cor)
            botao.setTextColor(corDoTexto(equipa.cor))
        }
        e.mostrarExclusoes(Lado.CASA, jogo.casa.exclusoes)
        e.mostrarExclusoes(Lado.FORA, jogo.fora.exclusoes)
        e.suavizar(definicoes.transparenciaBotoes)

        // Logótipos e plantéis só seguem quando mudam (ou quando liga outro comando)
        val chave = "${jogo.casa.nome}|${jogo.fora.nome}|${jogo.casa.logo.length}|${jogo.fora.logo.length}|${comando.ligados}"
        val completo = chave != chavePlantel
        chavePlantel = chave
        val plantel: Pair<List<Jogador>, List<Jogador>> = if (completo) montarPlantel() else Pair(emptyList(), emptyList())
        comando.publicar(
            Protocolo.estado(
                jogo, gravador.aGravar, gravador.aGravar && definicoes.destaques && !aDecorrer, aDecorrer,
                if (completo) plantel else null,
            ),
        )
    }

    private fun mudou() {
        atualizar()
        guardar()
    }

    private fun guardar() = memoria.guardar(jogo, definicoes)
}
