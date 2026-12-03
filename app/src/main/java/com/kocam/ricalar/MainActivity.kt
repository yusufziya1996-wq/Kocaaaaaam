package com.kocam.ricalar

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.telephony.SmsManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

data class Task(var e: String, var n: String, var m: String)

class MainActivity : AppCompatActivity() {

    private val bg = Color.parseColor("#F3EFE6")
    private val ink = Color.parseColor("#1D2A24")
    private val accent = Color.parseColor("#1F4D3A")
    private val line = Color.parseColor("#D9D2C0")
    private val surface = Color.parseColor("#FFFDF8")

    private val prefs by lazy { getSharedPreferences("kocam", MODE_PRIVATE) }
    private var contactName = ""
    private var contactPhone = ""
    private val tasks = mutableListOf<Task>()
    private var pending: Task? = null
    private lateinit var content: LinearLayout

    private fun defaults() = mutableListOf(
        Task("💧", "Su getir", "Merhaba! Senden bir ricam var: su getirir misin? Teşekkürler 💧"),
        Task("🍽️", "Bulaşıkları yıka", "Merhaba! Senden bir ricam var: bulaşıkları yıkar mısın? Teşekkürler 🍽️"),
        Task("🧹", "Süpür", "Merhaba! Senden bir ricam var: evi süpürür müsün? Teşekkürler 🧹"),
        Task("🗑️", "Çöpü at", "Merhaba! Senden bir ricam var: çöpü atar mısın? Teşekkürler 🗑️"),
        Task("☕", "Çay yap", "Merhaba! Senden bir ricam var: çay yapar mısın? Teşekkürler ☕"),
        Task("🛒", "Market alışverişi", "Merhaba! Senden bir ricam var: marketten alışveriş yapar mısın? Teşekkürler 🛒")
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun load() {
        contactName = prefs.getString("name", "") ?: ""
        contactPhone = prefs.getString("phone", "") ?: ""
        tasks.clear()
        val raw = prefs.getString("tasks", null)
        if (raw == null) { tasks.addAll(defaults()); return }
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            tasks.add(Task(o.getString("e"), o.getString("n"), o.getString("m")))
        }
    }

    private fun save() {
        val arr = JSONArray()
        tasks.forEach { arr.put(JSONObject().put("e", it.e).put("n", it.n).put("m", it.m)) }
        prefs.edit()
            .putString("name", contactName)
            .putString("phone", contactPhone)
            .putString("tasks", arr.toString())
            .apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        load()
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(32), dp(16), dp(32))
        }
        scroll.addView(content)
        setContentView(scroll)
        render()
    }

    private fun rounded(fill: Int, stroke: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(22).toFloat()
        setStroke(dp(2), stroke)
    }

    private fun render() {
        content.removeAllViews()

        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titles.addView(TextView(this).apply {
            text = "Kocaaaaaaaaam"; textSize = 28f; setTextColor(ink)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        titles.addView(TextView(this).apply {
            text = if (contactPhone.isBlank()) "Önce Ayarlar'dan bir kişi seç"
            else "SMS şuna gidecek: " + contactName.ifBlank { contactPhone }
            setTextColor(Color.parseColor("#66736C"))
        })
        head.addView(titles)
        head.addView(Button(this).apply {
            text = "Ayarlar"; isAllCaps = false
            setOnClickListener { contactDialog() }
        })
        content.addView(head)

        content.addView(View(this), LinearLayout.LayoutParams(1, dp(16)))

        val tiles: MutableList<Task?> = tasks.toMutableList()
        tiles.add(null)
        tiles.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { t -> row.addView(tile(t)) }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            content.addView(row)
        }

        content.addView(TextView(this).apply {
            text = "Düzenlemek veya silmek için bir göreve uzun bas."
            setTextColor(Color.parseColor("#66736C")); setPadding(0, dp(16), 0, 0)
        })
    }

    private fun tile(t: Task?): Button {
        val b = Button(this)
        b.isAllCaps = false
        b.textSize = 16f
        b.setTextColor(if (t == null) Color.parseColor("#66736C") else ink)
        b.text = if (t == null) "＋\nGörev ekle" else "${t.e}\n${t.n}"
        b.background = rounded(if (t == null) bg else surface, line)
        val lp = LinearLayout.LayoutParams(0, dp(130), 1f)
        lp.setMargins(dp(6), dp(6), dp(6), dp(6))
        b.layoutParams = lp
        if (t == null) {
            b.setOnClickListener { taskDialog(-1) }
        } else {
            b.setOnClickListener { send(t) }
            b.setOnLongClickListener { taskDialog(tasks.indexOf(t)); true }
        }
        return b
    }

    private fun contactDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val n = EditText(this).apply { hint = "Kişinin adı (örn. Ayşe)"; setText(contactName) }
        val p = EditText(this).apply {
            hint = "Telefon (örn. 5xx xxx xx xx)"; setText(contactPhone)
            inputType = InputType.TYPE_CLASS_PHONE
        }
        box.addView(n); box.addView(p)
        AlertDialog.Builder(this).setTitle("Mesajlar kime gitsin?").setView(box)
            .setPositiveButton("Kaydet") { _, _ ->
                if (p.text.toString().count { it.isDigit() } >= 10) {
                    contactName = n.text.toString().trim()
                    contactPhone = p.text.toString().trim()
                    save(); render()
                } else toast("Telefon numarasını eksiksiz yaz")
            }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun taskDialog(idx: Int) {
        val t = if (idx >= 0) tasks[idx] else Task("", "", "")
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val e = EditText(this).apply { hint = "Emoji (örn. 🧺)"; setText(t.e) }
        val n = EditText(this).apply { hint = "Görev adı"; setText(t.n) }
        val m = EditText(this).apply {
            hint = "Gönderilecek mesaj"; setText(t.m); minLines = 3
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        box.addView(e); box.addView(n); box.addView(m)
        box.addView(TextView(this).apply {
            text = "Mesaj boşsa otomatik bir metin gider. Kişinin adı için {isim} yaz."
            setTextColor(Color.parseColor("#66736C"))
        })
        val b = AlertDialog.Builder(this)
            .setTitle(if (idx >= 0) "Görevi düzenle" else "Yeni görev")
            .setView(box)
            .setPositiveButton("Kaydet") { _, _ ->
                val nm = n.text.toString().trim()
                if (nm.isNotEmpty()) {
                    val nt = Task(e.text.toString().trim().ifEmpty { "✅" }, nm, m.text.toString().trim())
                    if (idx >= 0) tasks[idx] = nt else tasks.add(nt)
                    save(); render()
                } else toast("Görev adını yaz")
            }
            .setNegativeButton("Vazgeç", null)
        if (idx >= 0) b.setNeutralButton("Sil") { _, _ -> tasks.removeAt(idx); save(); render() }
        b.show()
    }

    @Suppress("DEPRECATION")
    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java) else SmsManager.getDefault()

    private fun normalize(p: String): String {
        val d = p.filter { it.isDigit() || it == '+' }
        return when {
            d.startsWith("+") -> d
            d.startsWith("00") -> "+" + d.drop(2)
            d.startsWith("0") -> "+90" + d.drop(1)
            d.length == 10 -> "+90$d"
            else -> "+$d"
        }
    }

    private fun send(t: Task) {
        if (contactPhone.isBlank()) { toast("Önce bir kişi ekle"); contactDialog(); return }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            pending = t
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.SEND_SMS), 1)
            return
        }
        val base = if (t.m.isBlank()) "Merhaba! Senden bir ricam var: ${t.n}. Teşekkürler 🙏" else t.m
        val text = base.replace("{isim}", contactName)
        try {
            val sms = smsManager()
            sms.sendMultipartTextMessage(normalize(contactPhone), null, sms.divideMessage(text), null, null)
            toast("SMS gönderiliyor…")
        } catch (ex: Exception) {
            toast("Gönderilemedi: ${ex.message}")
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            pending?.let { send(it) }
        } else toast("SMS izni verilmedi")
        pending = null
    }
}
