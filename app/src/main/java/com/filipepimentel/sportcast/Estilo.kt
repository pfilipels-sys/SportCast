package com.filipepimentel.sportcast

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max
import kotlin.math.roundToInt

/** Cores e peças de ecrã usadas em toda a aplicação. */

const val FUNDO = 0xFF0B1020.toInt()
const val SUPERFICIE = 0xFF141B2D.toInt()
const val SUPERFICIE2 = 0xFF1C2540.toInt()
const val ACENTO = 0xFFFF7A1A.toInt()
const val TEXTO_SUAVE = 0xFF8A94AD.toInt()
/** Vidro: botões translúcidos sobre a imagem da câmara. */
const val ESCURO = 0x99141B2D.toInt()
const val VERMELHO = 0xFFDC2626.toInt()
const val VERDE = 0xFF16A34A.toInt()
const val LARANJA = 0xFFD97706.toInt()
const val AMARELO = 0xFFFACC15.toInt()
const val AZUL = 0xFF1D4ED8.toInt()

val CORES = listOf(
    0xFF1D4ED8.toInt(), 0xFFDC2626.toInt(), 0xFF16A34A.toInt(), 0xFFFACC15.toInt(),
    0xFFEA580C.toInt(), 0xFF7C3AED.toInt(), 0xFF38BDF8.toInt(), 0xFF000000.toInt(),
    0xFFFFFFFF.toInt(),
)

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

fun View.pintar(cor: Int, raio: Int = 10) {
    background = GradientDrawable().apply {
        setColor(cor)
        cornerRadius = context.dp(raio).toFloat()
        setStroke(context.dp(1), 0x24FFFFFF)
    }
}


/** Botões do topo no estilo do ícone da app: preto com contorno néon laranja, rosa e roxo. */
const val FUNDO_NEON = 0xFF0A0812.toInt()

fun View.pintarNeon(fundo: Int = FUNDO_NEON, ouro: Boolean = false, raio: Int = 14) {
    val r = context.dp(raio).toFloat()
    val borda = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        if (ouro) intArrayOf(0xFFFFF3A0.toInt(), 0xFFFF8A00.toInt())
        else intArrayOf(0xFFFF9A1F.toInt(), 0xFFFF4FA0.toInt(), 0xFF6A5CFF.toInt()),
    ).apply { cornerRadius = r }
    val miolo = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        if (ouro) intArrayOf(0xFFFFD23A.toInt(), 0xFFFF8A00.toInt()) else intArrayOf(fundo, fundo),
    ).apply { cornerRadius = max(0f, r - context.dp(2)) }
    val d = context.dp(2)
    background = LayerDrawable(arrayOf(borda, miolo)).apply { setLayerInset(1, d, d, d, d) }
    (this as? TextView)?.setTextColor(if (ouro) 0xFF1A0E00.toInt() else Color.WHITE)
}

/** Botão quadrado do topo (56 dp), só com um símbolo ou uma imagem. */
fun TextView.quadrado() {
    minWidth = context.dp(56)
    minHeight = context.dp(56)
    width = context.dp(56)
    height = context.dp(56)
    setPadding(0, 0, 0, 0)
    includeFontPadding = false
    textSize = 22f
}

/** Põe uma imagem exatamente ao centro de um botão quadrado, sem texto. */
fun TextView.imagemCentrada(imagem: android.graphics.drawable.Drawable, tamanho: Int) {
    val lado = context.dp(56)
    val camada = android.graphics.drawable.LayerDrawable(arrayOf(imagem)).apply {
        setLayerGravity(0, Gravity.CENTER)
        setLayerSize(0, context.dp(tamanho), context.dp(tamanho))
        setBounds(0, 0, lado, lado)
    }
    setCompoundDrawablesRelative(camada, null, null, null)
    compoundDrawablePadding = 0
    gravity = Gravity.CENTER
}

/** Fundo redondo (círculo), para os botões de gravar e iniciar. */
fun View.pintarRedondo(cor: Int) {
    background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(cor)
        setStroke(context.dp(1), 0x40FFFFFF)
    }
}

/** Botão redondo de 56 dp, com o texto (ou símbolo) ao centro. */
fun Context.botaoRedondo(texto: String, marca: String, cor: Int, acao: () -> Unit) =
    botao(texto, marca, cor, acao).apply {
        minWidth = dp(56)
        minHeight = dp(56)
        width = dp(56)
        height = dp(56)
        setPadding(0, 0, 0, 0)
        includeFontPadding = false
        pintarRedondo(cor)
    }

fun corDoTexto(fundo: Int): Int {
    val luz = 0.299 * Color.red(fundo) + 0.587 * Color.green(fundo) + 0.114 * Color.blue(fundo)
    return if (luz > 145) Color.BLACK else Color.WHITE
}

fun Context.botao(texto: String, marca: String, corPedida: Int = ESCURO, acao: () -> Unit) =
    TextView(this).apply {
        // Dentro das janelas o "vidro" passa a ser a superfície dos cartões
        val cor = if (corPedida == ESCURO && this@botao is ContextoDeJanela) SUPERFICIE2 else corPedida
        text = texto
        tag = marca
        setTextColor(corDoTexto(cor or 0xFF000000.toInt()))
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minWidth = dp(44)
        minHeight = dp(44)
        setPadding(dp(12), dp(4), dp(12), dp(4))
        pintar(cor)
        isClickable = true
        isFocusable = true
        setOnClickListener { acao() }
    }

fun Context.margens(w: Int = WRAP_CONTENT, h: Int = WRAP_CONTENT) =
    LinearLayout.LayoutParams(w, h).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }

fun Context.linha(vararg filhos: View) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    for (f in filhos) addView(f, margens())
}

fun Context.coluna(alinhamento: Int, vararg filhos: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    gravity = alinhamento
    for (f in filhos) addView(f, margens())
}

/** Aspeto das janelas de opções. */
class ContextoDeJanela(base: Context) : ContextThemeWrapper(base, R.style.SportCast_Dialogo)

fun Context.temaDeJanela() = ContextoDeJanela(this)

/** Janela grande (listas, formulários): quase o ecrã todo, com os mesmos cantos das outras. */
fun android.app.Dialog.ocuparEcra() {
    val m = context.resources.displayMetrics
    window?.setLayout((m.widthPixels * 0.94f).toInt(), (m.heightPixels * 0.92f).toInt())
    Folhas.ocupamEcra.add(this)
}

/** Janelas abertas: ao rodar o telemóvel voltam a ser dimensionadas para o novo ecrã. */
object Folhas {
    private val abertas = mutableListOf<java.lang.ref.WeakReference<android.app.Dialog>>()
    val ecraTodo: MutableSet<android.app.Dialog> =
        java.util.Collections.newSetFromMap(java.util.WeakHashMap<android.app.Dialog, Boolean>())
    val ocupamEcra: MutableSet<android.app.Dialog> =
        java.util.Collections.newSetFromMap(java.util.WeakHashMap<android.app.Dialog, Boolean>())

    fun registar(d: android.app.Dialog) {
        abertas.removeAll { it.get() == null }
        abertas.add(java.lang.ref.WeakReference(d))
    }

    fun reajustar() {
        for (d in abertas.toList().mapNotNull { it.get() }) {
            if (!d.isShowing) continue
            val w = d.window ?: continue
            if (!w.decorView.isAttachedToWindow) continue
            runCatching { reajustarUma(d, w) }
        }
    }

    private fun reajustarUma(d: android.app.Dialog, w: android.view.Window) {
        run {
            if (d in ecraTodo) {
                d.ecraTodo()
            } else if (d in ocupamEcra) {
                d.ocuparEcra()
            } else {
                w.setLayout(w.attributes.width.takeIf { it == android.view.ViewGroup.LayoutParams.MATCH_PARENT }
                    ?: android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            w.decorView.post { runCatching { d.limitarAltura() } }
        }
    }
}

private fun android.app.Dialog.limitarAltura() {
    if (this in Folhas.ecraTodo) return
    val limite = (context.resources.displayMetrics.heightPixels * 0.9f).toInt()
    val w = window ?: return
    if (w.decorView.height > limite) w.setLayout(w.decorView.width, limite)
}

fun Context.titulo(texto: String) = TextView(this).apply {
    text = texto
    setTextColor(TEXTO_SUAVE)
    textSize = 12f
    typeface = Typeface.DEFAULT_BOLD
    letterSpacing = 0.06f
    isAllCaps = true
    setPadding(0, dp(12), 0, dp(4))
}

fun Context.campo(valor: String, marca: String, maximo: Int, dica: String = "") = EditText(this).apply {
    setText(valor)
    hint = dica
    tag = marca
    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
    imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
    filters = arrayOf(android.text.InputFilter.LengthFilter(maximo))
    setSingleLine()
}

fun Activity.confirmar(titulo: String, texto: String, sim: String, aoFechar: () -> Unit, acao: () -> Unit) {
    AlertDialog.Builder(this, R.style.SportCast_Dialogo)
        .setTitle(titulo)
        .setMessage(texto)
        .setPositiveButton(sim) { _, _ -> acao() }
        .setNegativeButton("Cancelar", null)
        .setOnDismissListener { aoFechar() }
        .mostrarFolha()
}

/** Escolha de cor: amostras redondas e, se [comCodigo], um campo "#RRGGBB". */
class EscolhaDeCor(contexto: Context, inicial: Int, comCodigo: Boolean = false) {
    var cor = inicial
        private set
    val vista = LinearLayout(contexto).apply { orientation = LinearLayout.VERTICAL }
    private val amostras = LinearLayout(contexto)
    private val codigo: EditText? = if (comCodigo) {
        contexto.campo("", "cor-codigo", 7, "Outra cor: #RRGGBB")
    } else {
        null
    }
    private var cores = if (inicial in CORES) CORES else listOf(inicial) + CORES

    init {
        vista.addView(HorizontalScrollView(contexto).apply { addView(amostras) })
        desenhar()
        codigo?.let { c ->
            vista.addView(c)
            c.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    Equipas.corDeTexto(s.toString().trim())?.let { escolher(it) }
                }
            })
        }
    }

    fun escolher(nova: Int) {
        cor = nova
        if (nova !in cores) cores = listOf(nova) + CORES
        desenhar()
    }

    private fun desenhar() {
        val contexto = vista.context
        amostras.removeAllViews()
        for (c in cores) {
            val amostra = View(contexto).apply {
                tag = "cor-" + Equipas.corParaTexto(c)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(c)
                    setStroke(contexto.dp(if (c == cor) 3 else 1), if (c == cor) Color.WHITE else 0x40FFFFFF)
                }
                setOnClickListener { escolher(c) }
            }
            amostras.addView(amostra, contexto.margens(contexto.dp(32), contexto.dp(32)))
        }
    }
}

/** Abre a janela a subir de baixo, como uma folha. */
fun android.app.Dialog.mostrarFolha() {
    window?.let { w ->
        w.setGravity(Gravity.BOTTOM)
        w.attributes = w.attributes.apply { y = context.dp(12) }
    }
    Folhas.registar(this)
    show()
    // Com o ecrã deitado a janela fica tão alta como o ecrã e a barra de baixo corta-se:
    // deixa uma folga e o conteúdo rola
    window?.decorView?.post {
        if (this in Folhas.ecraTodo) return@post
        val limite = (context.resources.displayMetrics.heightPixels * 0.9f).toInt()
        val w = window ?: return@post
        if (w.decorView.height > limite) w.setLayout(w.decorView.width, limite)
    }
}

fun AlertDialog.Builder.mostrarFolha(): AlertDialog = create().also { it.mostrarFolha() }

fun Familia.imagem() = when (this) {
    Familia.JOGO -> R.drawable.menu_jogo
    Familia.MARCADOR -> R.drawable.menu_marcador
    Familia.VIDEO -> R.drawable.menu_video
    Familia.ACESSO -> R.drawable.menu_acesso
    Familia.APLICACAO -> R.drawable.menu_aplicacao
}

/** Título de janela com a ilustração do menu à esquerda. */
fun Context.cabecalho(icone: Int, texto: String) = LinearLayout(this).apply {
    gravity = Gravity.CENTER_VERTICAL
    setPadding(dp(20), dp(16), dp(20), dp(4))
    addView(
        android.widget.ImageView(context).apply {
            setImageResource(icone)
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = GradientDrawable().apply {
                setColor(0xFF0A0D14.toInt())
                cornerRadius = dp(10).toFloat()
            }
        },
        LinearLayout.LayoutParams(dp(40), dp(40)).apply { setMargins(0, 0, dp(12), 0) },
    )
    addView(TextView(context).apply {
        text = texto
        textSize = 20f
        setTextColor(0xFFF4F6FB.toInt())
    })
}

/** A janela ocupa o ecrã todo, com fundo opaco, para nada do ecrã de gravação aparecer por trás. */
fun android.app.Dialog.ecraTodo() {
    Folhas.ecraTodo.add(this)
    window?.let { w ->
        w.setGravity(Gravity.TOP)
        w.attributes = w.attributes.apply {
            y = 0
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        w.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        w.statusBarColor = android.graphics.Color.TRANSPARENT
        w.navigationBarColor = android.graphics.Color.TRANSPARENT
        w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0x9E141B2D.toInt()))
        w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
        // O conteúdo não fica por baixo da câmara/entalhe nem da barra de estado (era o recorte no topo)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(w.decorView) { v, insets ->
            val b = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                    androidx.core.view.WindowInsetsCompat.Type.displayCutout(),
            )
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        w.decorView.requestApplyInsets()
    }
}

/** Mostra a janela já a ocupar o ecrã todo. */
fun android.app.Dialog.mostrarEcraTodo() {
    Folhas.ecraTodo.add(this)
    mostrarFolha()
    ecraTodo()
}

fun AlertDialog.Builder.mostrarEcraTodo(): AlertDialog = create().also { it.mostrarEcraTodo() }
