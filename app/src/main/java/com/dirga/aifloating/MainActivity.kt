package com.dirga.aifloating

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

object Ui {
    val C1 = Color.parseColor("#1D4ED8") // biru tua
    val C2 = Color.parseColor("#4F46E5") // indigo
    val C3 = Color.parseColor("#7C3AED") // ungu
    val C4 = Color.parseColor("#2563EB") // biru terang
    val C5 = Color.parseColor("#A855F7") // ungu terang

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun gradient(corner: Float = 0f): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(C1, C2, C3)).apply {
            cornerRadius = corner
        }

    // Gradasi yang bergeser pelan dan halus (biru <-> ungu)
    fun animate(bg: GradientDrawable): ValueAnimator {
        val ev = ArgbEvaluator()
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 5000
        a.repeatMode = ValueAnimator.REVERSE
        a.repeatCount = ValueAnimator.INFINITE
        a.interpolator = AccelerateDecelerateInterpolator()
        a.addUpdateListener {
            val t = it.animatedValue as Float
            bg.colors = intArrayOf(
                ev.evaluate(t, C1, C4) as Int,
                ev.evaluate(t, C2, C5) as Int,
                ev.evaluate(t, C3, C1) as Int
            )
        }
        a.start()
        return a
    }
}

// =====================================================================
// Avatar 3D dengan 10 ekspresi (emotion): -1 = netral
// 0 Senang, 1 Sedih, 2 Marah, 3 Kaget, 4 Cinta, 5 Ngantuk,
// 6 Mikir, 7 Malu, 8 Semangat, 9 Tawa
// =====================================================================
class AvatarView(ctx: Context, private val female: Boolean) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var emotion: Int = -1

    private fun col(s: String) = Color.parseColor(s)

    private fun lg(top: Float, bottom: Float, a: String, b: String) =
        LinearGradient(0f, top, 0f, bottom, col(a), col(b), Shader.TileMode.CLAMP)

    private fun heart(c: Canvas, x: Float, y: Float, s: Float, color: Int) {
        val path = Path()
        path.moveTo(x, y + 0.8f * s)
        path.cubicTo(x - 1.1f * s, y - 0.1f * s, x - 0.6f * s, y - 0.9f * s, x, y - 0.35f * s)
        path.cubicTo(x + 0.6f * s, y - 0.9f * s, x + 1.1f * s, y - 0.1f * s, x, y + 0.8f * s)
        path.close()
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = color
        c.drawPath(path, p)
    }

    private fun symbol(c: Canvas, t: String, x: Float, y: Float, size: Float, color: Int) {
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = color
        p.textSize = size
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        c.drawText(t, x, y, p)
    }

    private fun stroke(width: Float, color: Int) {
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = width
        p.strokeCap = Paint.Cap.ROUND
        p.color = color
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        p.style = Paint.Style.FILL

        // bayangan lantai
        p.shader = null
        p.color = Color.argb(70, 0, 0, 0)
        c.drawOval(RectF(w * 0.2f, h * 0.9f, w * 0.8f, h * 0.99f), p)

        // badan
        val body = RectF(w * 0.2f, h * 0.60f, w * 0.8f, h * 0.95f)
        p.shader = if (female) lg(body.top, body.bottom, "#E9D5FF", "#6D28D9")
        else lg(body.top, body.bottom, "#93C5FD", "#1E3A8A")
        c.drawRoundRect(body, w * 0.2f, w * 0.2f, p)

        val hr = w * 0.30f
        val hcy = h * 0.38f

        // rambut belakang (panjang untuk wanita)
        if (female) {
            val back = RectF(cx - hr * 1.2f, hcy - hr * 1.15f, cx + hr * 1.2f, hcy + hr * 1.9f)
            p.shader = lg(back.top, back.bottom, "#A855F7", "#5B21B6")
            c.drawRoundRect(back, hr, hr, p)
        }

        // kepala dengan highlight radial (efek 3D)
        p.shader = RadialGradient(
            cx - hr * 0.35f, hcy - hr * 0.4f, hr * 1.7f,
            intArrayOf(col("#FFE8D4"), col("#F6BD92"), col("#C98860")),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, hcy, hr, p)

        // rambut atas
        p.shader = if (female) lg(hcy - hr * 1.2f, hcy, "#C084FC", "#6D28D9")
        else lg(hcy - hr * 1.2f, hcy, "#3B82F6", "#1E3A8A")
        p.style = Paint.Style.FILL
        c.drawArc(
            RectF(cx - hr * 1.08f, hcy - hr * 1.12f, cx + hr * 1.08f, hcy + hr * 0.78f),
            180f, 180f, true, p
        )

        drawFace(c, cx, hcy, hr)
        p.style = Paint.Style.FILL
        p.shader = null
    }

    private fun drawFace(c: Canvas, cx: Float, hcy: Float, hr: Float) {
        val dark = col("#1E1B4B")
        val e = emotion

        for (s in intArrayOf(-1, 1)) {
            val ex = cx + s * hr * 0.40f
            val ey = hcy + hr * 0.12f

            // ---- mata ----
            p.shader = null
            p.style = Paint.Style.FILL
            when (e) {
                0, 9 -> { // mata senyum ^ ^
                    stroke(hr * 0.07f, dark)
                    c.drawArc(
                        RectF(ex - hr * 0.16f, ey - hr * 0.10f, ex + hr * 0.16f, ey + hr * 0.22f),
                        200f, 140f, false, p
                    )
                }
                4 -> heart(c, ex, ey, hr * 0.17f, col("#F43F5E")) // mata hati
                5 -> { // mata tertutup
                    stroke(hr * 0.07f, dark)
                    c.drawLine(ex - hr * 0.15f, ey, ex + hr * 0.15f, ey, p)
                }
                3 -> { // kaget: mata besar
                    p.color = Color.WHITE
                    c.drawCircle(ex, ey, hr * 0.22f, p)
                    p.color = dark
                    c.drawCircle(ex, ey, hr * 0.05f, p)
                }
                8 -> { // semangat: mata berbinar
                    p.color = Color.WHITE
                    c.drawCircle(ex, ey, hr * 0.20f, p)
                    p.color = dark
                    c.drawCircle(ex, ey, hr * 0.12f, p)
                    p.color = Color.WHITE
                    c.drawCircle(ex - hr * 0.04f, ey - hr * 0.05f, hr * 0.045f, p)
                    c.drawCircle(ex + hr * 0.04f, ey + hr * 0.04f, hr * 0.025f, p)
                }
                else -> {
                    var dx = 0f
                    var dy = 0f
                    if (e == 1) dy = hr * 0.04f           // sedih: lihat ke bawah
                    if (e == 6) { dx = hr * 0.04f; dy = -hr * 0.05f } // mikir: lihat ke atas
                    if (e == 7) dx = hr * 0.05f           // malu: lihat ke samping
                    p.color = Color.WHITE
                    c.drawCircle(ex, ey, hr * 0.17f, p)
                    p.color = dark
                    c.drawCircle(ex + dx, ey + dy, hr * 0.09f, p)
                    p.color = Color.WHITE
                    c.drawCircle(ex + dx - hr * 0.03f, ey + dy - hr * 0.04f, hr * 0.03f, p)
                }
            }

            // ---- alis ----
            if (e == 1 || e == 2 || e == 3 || e == 6) {
                val by = ey - hr * 0.30f
                val inner = ex - s * hr * 0.17f
                val outer = ex + s * hr * 0.17f
                stroke(hr * 0.06f, dark)
                when (e) {
                    2 -> c.drawLine(inner, by + hr * 0.09f, outer, by - hr * 0.06f, p)
                    1 -> c.drawLine(inner, by - hr * 0.07f, outer, by + hr * 0.06f, p)
                    3 -> c.drawLine(inner, by - hr * 0.08f, outer, by - hr * 0.08f, p)
                    else -> {
                        val up = if (s == 1) hr * 0.12f else 0f
                        c.drawLine(inner, by - up, outer, by - up, p)
                    }
                }
            }

            // ---- air mata (sedih) ----
            if (e == 1 && s == 1) {
                p.shader = null
                p.style = Paint.Style.FILL
                p.color = col("#60A5FA")
                c.drawOval(RectF(ex - hr * 0.05f, ey + hr * 0.20f, ex + hr * 0.05f, ey + hr * 0.38f), p)
            }

            // ---- pipi ----
            p.shader = null
            p.style = Paint.Style.FILL
            val strong = e == 7 || e == 4 || e == 2
            p.color = Color.argb(if (strong) 150 else 70, 255, 90, 120)
            c.drawCircle(cx + s * hr * 0.55f, hcy + hr * 0.42f, if (strong) hr * 0.16f else hr * 0.12f, p)
        }

        // ---- mulut ----
        when (e) {
            9 -> { // tawa lebar
                p.shader = null
                p.style = Paint.Style.FILL
                p.color = col("#7F1D1D")
                c.drawArc(
                    RectF(cx - hr * 0.28f, hcy + hr * 0.22f, cx + hr * 0.28f, hcy + hr * 0.72f),
                    0f, 180f, true, p
                )
            }
            1 -> { // cemberut
                stroke(hr * 0.07f, col("#9A3412"))
                c.drawArc(
                    RectF(cx - hr * 0.20f, hcy + hr * 0.46f, cx + hr * 0.20f, hcy + hr * 0.80f),
                    200f, 140f, false, p
                )
            }
            2 -> { // marah
                stroke(hr * 0.07f, col("#9A3412"))
                c.drawLine(cx - hr * 0.18f, hcy + hr * 0.52f, cx + hr * 0.18f, hcy + hr * 0.52f, p)
            }
            3 -> { // kaget: mulut O
                p.shader = null
                p.style = Paint.Style.FILL
                p.color = col("#7F1D1D")
                c.drawOval(RectF(cx - hr * 0.09f, hcy + hr * 0.40f, cx + hr * 0.09f, hcy + hr * 0.66f), p)
            }
            5 -> { // ngantuk: mulut kecil
                p.shader = null
                p.style = Paint.Style.FILL
                p.color = col("#9A3412")
                c.drawOval(RectF(cx - hr * 0.06f, hcy + hr * 0.46f, cx + hr * 0.06f, hcy + hr * 0.58f), p)
            }
            6 -> { // mikir: mulut miring
                stroke(hr * 0.06f, col("#9A3412"))
                c.drawLine(cx - hr * 0.12f, hcy + hr * 0.52f, cx + hr * 0.16f, hcy + hr * 0.46f, p)
            }
            0, 8, 4 -> { // senyum lebar
                stroke(hr * 0.08f, col("#9A3412"))
                c.drawArc(
                    RectF(cx - hr * 0.28f, hcy + hr * 0.22f, cx + hr * 0.28f, hcy + hr * 0.66f),
                    20f, 140f, false, p
                )
            }
            else -> { // netral / malu: senyum kecil
                stroke(hr * 0.07f, col("#9A3412"))
                c.drawArc(
                    RectF(cx - hr * 0.22f, hcy + hr * 0.25f, cx + hr * 0.22f, hcy + hr * 0.62f),
                    20f, 140f, false, p
                )
            }
        }

        // ---- simbol di atas kepala ----
        val sx = cx + hr * 0.95f
        val sy = hcy - hr * 0.75f
        when (e) {
            4 -> {
                heart(c, sx, sy, hr * 0.20f, col("#FB7185"))
                heart(c, sx - hr * 0.35f, sy - hr * 0.30f, hr * 0.13f, col("#F43F5E"))
                heart(c, sx + hr * 0.10f, sy - hr * 0.50f, hr * 0.10f, col("#FDA4AF"))
            }
            5 -> {
                symbol(c, "Z", sx, sy, hr * 0.55f, Color.WHITE)
                symbol(c, "z", sx + hr * 0.30f, sy - hr * 0.40f, hr * 0.35f, Color.argb(200, 255, 255, 255))
            }
            6 -> symbol(c, "?", sx, sy, hr * 0.70f, Color.WHITE)
            2 -> symbol(c, "!", sx, sy, hr * 0.70f, col("#EF4444"))
            3 -> symbol(c, "!", sx, sy, hr * 0.70f, col("#FACC15"))
            8 -> {
                symbol(c, "★", sx, sy, hr * 0.50f, col("#FACC15"))
                symbol(c, "★", cx - hr * 1.0f, sy - hr * 0.1f, hr * 0.35f, col("#FDE68A"))
            }
            else -> {}
        }
    }
}


// =====================================================================
// MESIN 400 ANIMASI = 10 ekspresi x 10 gerakan x 4 gaya
// index 0..399 : index = ekspresi*40 + gerakan*4 + gaya
// =====================================================================
object XeviAnim {
    val EMOTIONS = arrayOf(
        "Senang", "Sedih", "Marah", "Kaget", "Cinta",
        "Ngantuk", "Mikir", "Malu", "Semangat", "Tawa"
    )
    val MOTIONS = arrayOf(
        "Lompat", "Goyang", "Putar", "Anggut", "Geleng",
        "Miring", "Membesar", "Getar", "Ayun", "Salto"
    )
    val STYLES = arrayOf("Lembut", "Normal", "Cepat", "Kuat")
    const val TOTAL = 400

    // gerakan yang cocok untuk tiap ekspresi
    private val PREF = arrayOf(
        intArrayOf(0, 1, 8, 6), // Senang
        intArrayOf(3, 5, 8),    // Sedih
        intArrayOf(7, 4, 6, 0), // Marah
        intArrayOf(0, 6, 7),    // Kaget
        intArrayOf(1, 8, 5, 6), // Cinta
        intArrayOf(5, 3, 8),    // Ngantuk
        intArrayOf(5, 3, 4),    // Mikir
        intArrayOf(5, 1, 4, 7), // Malu
        intArrayOf(0, 9, 2, 6), // Semangat
        intArrayOf(1, 0, 7, 9)  // Tawa
    )

    // kata kunci pemicu ekspresi (huruf kecil)
    private val KEYS = arrayOf(
        arrayOf("makasih", "terima kasih", "terimakasih", "thanks", "thank", "mantap", "keren", "bagus",
            "hebat", "sip", "asik", "yeay", "senang", "bahagia", "berhasil", "juara"),
        arrayOf("sedih", "nangis", "menangis", "kecewa", "maaf", "galau", "huhu", "kesepian", "gagal", "kehilangan"),
        arrayOf("marah", "kesal", "benci", "bodoh", "ngeselin", "sebel", "jengkel", "emosi", "bete"),
        arrayOf("wow", "astaga", "serius", "hah", "kok bisa", "ya ampun", "gila", "masa sih", "tidak mungkin"),
        arrayOf("sayang", "cinta", "love", "cantik", "ganteng", "manis", "kangen", "rindu", "baper"),
        arrayOf("ngantuk", "tidur", "capek", "lelah", "selamat malam", "mimpi", "lemes", "begadang"),
        arrayOf("gimana", "bagaimana", "kenapa", "mengapa", "apa itu", "jelaskan", "hitung", "cara",
            "kira-kira", "menurutmu"),
        arrayOf("malu", "uwu", "duh", "grogi", "salting", "tersipu"),
        arrayOf("semangat", "ayo", "gas", "ayo kita", "belajar", "target", "fokus", "pasti bisa"),
        arrayOf("wkwk", "haha", "hehe", "lucu", "ngakak", "lol", "kocak", "xixi")
    )

    // deteksi ekspresi dari teks; -1 kalau tidak ada yang cocok
    fun detect(text: String): Int {
        val t = text.lowercase()
        var best = -1
        var bestScore = 0.0
        for (e in KEYS.indices) {
            var score = 0.0
            for (k in KEYS[e]) if (t.contains(k)) score += 1.0
            if (e == 6 && t.contains("?")) score += 0.5
            if (score > bestScore) {
                bestScore = score
                best = e
            }
        }
        return if (bestScore > 0.0) best else -1
    }

    // pilih satu dari 400 animasi sesuai ekspresi
    fun pick(e: Int): Int {
        val m = PREF[e].random()
        val s = (0..3).random()
        return e * 40 + m * 4 + s
    }

    fun name(i: Int): String {
        val e = i / 40
        val m = (i % 40) / 4
        val s = i % 4
        return "${EMOTIONS[e]} • ${MOTIONS[m]} • ${STYLES[s]}"
    }

    private var gen = 0

    private fun reset(v: View) {
        v.translationX = 0f
        v.translationY = 0f
        v.rotation = 0f
        v.rotationX = 0f
        v.rotationY = 0f
        v.scaleX = 1f
        v.scaleY = 1f
    }

    // stage = pembungkus avatar yang digerakkan; avatar = wajah yang berganti ekspresi
    fun play(stage: View, avatar: AvatarView, index: Int, label: TextView? = null) {
        val i = ((index % TOTAL) + TOTAL) % TOTAL
        val e = i / 40
        val m = (i % 40) / 4
        val s = i % 4

        gen++
        val my = gen
        (stage.tag as? AnimatorSet)?.cancel()
        reset(stage)

        avatar.emotion = e
        avatar.invalidate()
        label?.text = "#${i + 1}  ${name(i)}"

        val d = stage.resources.displayMetrics.density
        val a = floatArrayOf(0.6f, 1f, 1f, 1.6f)[s]
        val base = longArrayOf(700L, 520L, 360L, 480L)[s]
        val cyc = intArrayOf(2, 3, 4, 3)[s]

        fun f(prop: String, dur: Long, vararg v: Float): ObjectAnimator =
            ObjectAnimator.ofFloat(stage, prop, *v).apply {
                duration = dur
                repeatCount = cyc - 1
                interpolator = AccelerateDecelerateInterpolator()
            }

        val list: List<Animator> = when (m) {
            0 -> listOf(
                f("translationY", base, 0f, -34f * d * a, 0f),
                f("scaleY", base, 1f, 1.06f, 1f)
            )
            1 -> listOf(f("translationX", base, 0f, 16f * d * a, -16f * d * a, 0f))
            2 -> listOf(f("rotationY", base * 2, 0f, 360f))
            3 -> listOf(f("rotationX", base, 0f, 22f * a, 0f))
            4 -> listOf(f("rotationY", base, 0f, 28f * a, -28f * a, 0f))
            5 -> listOf(f("rotation", base, 0f, 16f * a, 0f))
            6 -> listOf(
                f("scaleX", base, 1f, 1f + 0.2f * a, 1f),
                f("scaleY", base, 1f, 1f + 0.2f * a, 1f)
            )
            7 -> listOf(
                f("translationX", base / 2, 0f, 6f * d * a, -6f * d * a, 0f).apply {
                    repeatCount = cyc * 3 - 1
                }
            )
            8 -> listOf(f("rotation", base, 0f, 12f * a, -12f * a, 0f))
            else -> listOf(f("rotationX", base * 2, 0f, 360f))
        }

        val set = AnimatorSet()
        set.playTogether(list)
        set.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                reset(stage)
                // setelah selesai, wajah kembali netral (kalau tidak ada animasi baru)
                stage.postDelayed({
                    if (gen == my) {
                        avatar.emotion = -1
                        avatar.invalidate()
                    }
                }, 1200)
            }
        })
        stage.tag = set
        set.start()
    }
}


class SplashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val bg = Ui.gradient()
        Ui.animate(bg)
        val root = FrameLayout(this).apply { background = bg }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            alpha = 0f
            scaleX = 0.85f
            scaleY = 0.85f
        }
        val title = TextView(this).apply {
            text = "Xevi AI"
            textSize = 44f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
        }
        val sub = TextView(this).apply {
            text = "Asisten AI mengambang"
            textSize = 15f
            setTextColor(Color.argb(200, 255, 255, 255))
            gravity = Gravity.CENTER
        }
        box.addView(title)
        box.addView(sub)
        root.addView(
            box,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)

        box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(1200).start()

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            finish()
        }, 2400)
    }
}


class MainActivity : Activity() {

    private lateinit var permCard: LinearLayout
    private lateinit var mainCard: LinearLayout
    private lateinit var cardM: FrameLayout
    private lateinit var cardF: FrameLayout
    private var female = false

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun cardBg(selected: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(20).toFloat()
        setColor(Color.argb(if (selected) 80 else 30, 255, 255, 255))
        if (selected) setStroke(dp(2), Color.WHITE)
    }

    private fun whiteBtn(t: String) = Button(this).apply {
        text = t
        isAllCaps = false
        textSize = 16f
        setTextColor(Ui.C2)
        setTypeface(typeface, Typeface.BOLD)
        background = GradientDrawable().apply {
            cornerRadius = dp(26).toFloat()
            setColor(Color.WHITE)
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(14) }
    }

    private fun floatAnim(v: View, delay: Long) {
        v.cameraDistance = 9000f * resources.displayMetrics.density
        ObjectAnimator.ofFloat(v, "translationY", 0f, -dp(8).toFloat()).apply {
            duration = 1600
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            startDelay = delay
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
        ObjectAnimator.ofFloat(v, "rotationY", -18f, 18f).apply {
            duration = 2800
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            startDelay = delay
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun select(f: Boolean) {
        female = f
        cardM.background = cardBg(!f)
        cardF.background = cardBg(f)
        cardM.animate().scaleX(if (!f) 1.06f else 0.96f).scaleY(if (!f) 1.06f else 0.96f).setDuration(250).start()
        cardF.animate().scaleX(if (f) 1.06f else 0.96f).scaleY(if (f) 1.06f else 0.96f).setDuration(250).start()
    }

    private fun makeCard(isFemale: Boolean, label: String): FrameLayout {
        val card = FrameLayout(this)
        val av = AvatarView(this, isFemale)
        card.addView(
            av,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply { setMargins(dp(10), dp(10), dp(10), dp(36)) }
        )
        card.addView(
            TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
            },
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply { bottomMargin = dp(10) }
        )
        floatAnim(av, if (isFemale) 400L else 0L)
        return card
    }

    private fun permissionsOk(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return Settings.canDrawOverlays(this) && pm.isIgnoringBatteryOptimizations(packageName)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        female = prefs.getBoolean("female", false)

        val bg = Ui.gradient()
        Ui.animate(bg)
        val root = FrameLayout(this).apply { background = bg }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(48), dp(22), dp(32))
        }
        root.addView(ScrollView(this).apply { isFillViewport = true; addView(col) })

        col.addView(TextView(this).apply {
            text = "Xevi AI"
            textSize = 36f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.06f
            gravity = Gravity.CENTER
        })
        col.addView(TextView(this).apply {
            text = "Asisten AI mengambang"
            textSize = 14f
            setTextColor(Color.argb(200, 255, 255, 255))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(24))
        })

        // ---------- Kartu izin latar belakang ----------
        permCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.argb(45, 255, 255, 255))
            }
        }
        permCard.addView(TextView(this).apply {
            text = "Aktifkan izin latar belakang"
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })
        permCard.addView(TextView(this).apply {
            text = "Xevi AI butuh izin tampil di atas aplikasi lain dan boleh berjalan di latar belakang supaya jendelanya tetap muncul."
            textSize = 14f
            setTextColor(Color.argb(220, 255, 255, 255))
            setPadding(0, dp(8), 0, dp(4))
        })
        val permBtn = whiteBtn("Izinkan Latar Belakang")
        permBtn.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            } else {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                )
            }
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
            }
        }
        permCard.addView(permBtn)
        col.addView(permCard)

        // ---------- Kartu utama ----------
        mainCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val key = EditText(this).apply {
            hint = "API key Claude (sk-ant-...)"
            setHintTextColor(Color.argb(150, 255, 255, 255))
            setTextColor(Color.WHITE)
            setText(prefs.getString("key", ""))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(45, 255, 255, 255))
            }
        }
        mainCard.addView(key)

        mainCard.addView(TextView(this).apply {
            text = "Pilih AI kamu"
            textSize = 16f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, dp(10))
        })

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        cardM = makeCard(false, "Pria")
        cardF = makeCard(true, "Wanita")
        val lpCard = { LinearLayout.LayoutParams(0, dp(190), 1f).apply { setMargins(dp(8), 0, dp(8), 0) } }
        row.addView(cardM, lpCard())
        row.addView(cardF, lpCard())
        cardM.setOnClickListener { select(false) }
        cardF.setOnClickListener { select(true) }
        mainCard.addView(row)
        select(female)

        val start = whiteBtn("Aktifkan Xevi AI")
        start.setOnClickListener {
            if (!permissionsOk()) {
                refresh()
                return@setOnClickListener
            }
            prefs.edit()
                .putString("key", key.text.toString().trim())
                .putBoolean("female", female)
                .apply()
            startForegroundService(Intent(this, FloatingService::class.java))
            Toast.makeText(this, "Xevi AI aktif. Bubble akan muncul di atas aplikasi lain.", Toast.LENGTH_LONG).show()
        }
        mainCard.addView(start)

        val stop = whiteBtn("Matikan Xevi AI")
        stop.setOnClickListener { stopService(Intent(this, FloatingService::class.java)) }
        mainCard.addView(stop)

        col.addView(mainCard)
        setContentView(root)
    }

    private fun refresh() {
        val ok = permissionsOk()
        permCard.visibility = if (ok) View.GONE else View.VISIBLE
        mainCard.visibility = if (ok) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }
}


class FloatingService : Service() {

    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: LinearLayout? = null
    private lateinit var chat: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var stage: FrameLayout
    private lateinit var bigAvatar: AvatarView
    private lateinit var animLabel: TextView

    private val history = JSONArray()
    private val ui = Handler(Looper.getMainLooper())
    @Volatile private var busy = false
    private var female = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        if (bubble == null) {
            female = getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("female", false)
            wm = getSystemService(WINDOW_SERVICE) as WindowManager
            buildPanel()
            buildBubble()
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("xevi_ai", "Xevi AI", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "xevi_ai")
            .setContentTitle("Xevi AI aktif")
            .setContentText("Ketuk bubble untuk mulai chat")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    // ---------------- Bubble (bisa digeser) ----------------
    private fun buildBubble() {
        val lp = WindowManager.LayoutParams(
            dp(62), dp(62),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(10); y = dp(200)
        }
        val b = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR, intArrayOf(Ui.C4, Ui.C3)
            ).apply { shape = GradientDrawable.OVAL }
            setPadding(dp(6), dp(6), dp(6), dp(6))
            addView(
                AvatarView(this@FloatingService, female),
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f; var moved = false
        b.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - tx).toInt()
                    val dy = (e.rawY - ty).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    lp.x = sx + dx; lp.y = sy + dy
                    wm.updateViewLayout(v, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) showPanel(true)
                    true
                }
                else -> false
            }
        }
        bubble = b
        wm.addView(b, lp)
    }

    // ---------------- Jendela chat + panggung avatar 3D ----------------
    private fun buildPanel() {
        val w = (resources.displayMetrics.widthPixels * 0.92).toInt()
        val lp = WindowManager.LayoutParams(
            w, dp(520),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(40)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        }

        val p = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = Ui.gradient(dp(22).toFloat()).apply { alpha = 245 }
            clipChildren = false
            visibility = View.GONE
        }

        // Header: nama + tombol
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "Xevi AI"
            setTextColor(Color.WHITE)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(Button(this).apply {
            text = "–"
            setOnClickListener { showPanel(false) }
        })
        header.addView(Button(this).apply {
            text = "✕"
            setOnClickListener { stopSelf() }
        })

        // Panggung avatar 3D (stage digerakkan oleh animasi, avatar melayang pelan)
        val stageBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
        }
        stage = FrameLayout(this).apply { clipChildren = false }
        bigAvatar = AvatarView(this, female)
        stage.addView(
            bigAvatar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val cam = 9000f * resources.displayMetrics.density
        stage.cameraDistance = cam
        bigAvatar.cameraDistance = cam
        stageBox.addView(stage, LinearLayout.LayoutParams(dp(130), dp(130)))
        animLabel = TextView(this).apply {
            text = "Coba ketik \"makasih ya\" atau /anim 1-400"
            setTextColor(Color.argb(210, 255, 255, 255))
            textSize = 11f
            gravity = Gravity.CENTER
        }
        stageBox.addView(animLabel)

        // animasi diam (idle): melayang + berputar pelan
        ObjectAnimator.ofFloat(bigAvatar, "translationY", 0f, -dp(5).toFloat()).apply {
            duration = 1800
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
        ObjectAnimator.ofFloat(bigAvatar, "rotationY", -12f, 12f).apply {
            duration = 3200
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        // Area chat
        chat = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            setTextIsSelectable(true)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addView(chat)
        }

        // Input
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        input = EditText(this).apply {
            hint = "Tulis pesan..."
            setHintTextColor(Color.argb(150, 255, 255, 255))
            setTextColor(Color.WHITE)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 3
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.argb(50, 255, 255, 255))
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val sendBtn = Button(this).apply {
            text = "Kirim"
            isAllCaps = false
            setOnClickListener {
                val t = input.text.toString().trim()
                if (t.isNotEmpty() && !busy) {
                    input.setText("")
                    send(t)
                }
            }
        }
        row.addView(input)
        row.addView(sendBtn)

        p.addView(header)
        p.addView(stageBox)
        p.addView(scroll)
        p.addView(row)
        panel = p
        wm.addView(p, lp)
    }

    private fun showPanel(show: Boolean) {
        panel?.visibility = if (show) View.VISIBLE else View.GONE
        bubble?.visibility = if (show) View.GONE else View.VISIBLE
    }

    private fun append(s: String) {
        chat.append(s)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    // ---------------- Perintah tes animasi: /anim  atau  /anim 123 ----------------
    private fun handleAnim(text: String) {
        append("Kamu: $text\n\n")
        val n = text.removePrefix("/anim").trim().toIntOrNull()
        val idx = if (n != null) (n - 1).coerceIn(0, XeviAnim.TOTAL - 1)
        else (0 until XeviAnim.TOTAL).random()
        XeviAnim.play(stage, bigAvatar, idx, animLabel)
        append("Xevi: Animasi #${idx + 1} (${XeviAnim.name(idx)})\n\n")
    }

    // ---------------- Panggil Claude API ----------------
    private fun send(text: String) {
        if (text.startsWith("/anim")) {
            handleAnim(text)
            return
        }
        busy = true
        append("Kamu: $text\n\n")
        history.put(JSONObject().put("role", "user").put("content", text))
        val key = getSharedPreferences("cfg", MODE_PRIVATE).getString("key", "") ?: ""

        // reaksi avatar ke pesan pengguna ("makasih ya" -> senang); kalau tidak ada, avatar berpikir
        val userEmotion = XeviAnim.detect(text).let { if (it < 0) 6 else it }
        XeviAnim.play(stage, bigAvatar, XeviAnim.pick(userEmotion), animLabel)

        Thread {
            var answer: String? = null
            var error: String? = null
            try {
                answer = callClaude(key)
            } catch (e: Exception) {
                error = e.message ?: "Gagal terhubung"
            }
            ui.post {
                if (answer != null) {
                    history.put(JSONObject().put("role", "assistant").put("content", answer))
                    append("Xevi: $answer\n\n")
                    // reaksi avatar ke jawaban; kalau netral, anggukan senang yang lembut
                    val re = XeviAnim.detect(answer)
                    val idx = if (re >= 0) XeviAnim.pick(re) else 12
                    XeviAnim.play(stage, bigAvatar, idx, animLabel)
                } else {
                    history.remove(history.length() - 1)
                    append("⚠ $error\n\n")
                    XeviAnim.play(stage, bigAvatar, XeviAnim.pick(1), animLabel) // sedih
                }
                busy = false
            }
        }.start()
    }

    private fun callClaude(key: String): String {
        if (key.isEmpty()) throw Exception("API key kosong. Isi dulu di halaman utama aplikasi.")
        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.connectTimeout = 15000
        c.readTimeout = 60000
        c.setRequestProperty("x-api-key", key)
        c.setRequestProperty("anthropic-version", "2023-06-01")
        c.setRequestProperty("content-type", "application/json")

        val persona = if (female) "perempuan" else "laki-laki"
        val body = JSONObject()
            .put("model", "claude-sonnet-5-5")
            .put("max_tokens", 1024)
            .put(
                "system",
                "Kamu bernama Xevi, asisten AI $persona yang ramah di jendela mengambang Android. " +
                    "Jawab singkat, jelas, dan dalam bahasa pengguna."
            )
            .put("messages", history)
        c.outputStream.use { it.write(body.toString().toByteArray()) }

        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val txt = stream.bufferedReader().readText()
        if (code !in 200..299) throw Exception("HTTP $code: $txt")

        val arr = JSONObject(txt).getJSONArray("content")
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            val blk = arr.getJSONObject(i)
            if (blk.optString("type") == "text") sb.append(blk.getString("text"))
        }
        return sb.toString()
    }

    override fun onDestroy() {
        bubble?.let { wm.removeView(it) }
        panel?.let { wm.removeView(it) }
        bubble = null; panel = null
        super.onDestroy()
    }
}
