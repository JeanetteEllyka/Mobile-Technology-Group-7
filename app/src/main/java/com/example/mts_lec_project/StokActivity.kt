package com.example.mts_lec_project

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.activity.result.contract.ActivityResultContracts
import kotlin.text.get
import kotlin.text.set
import android.graphics.Color

class StokActivity : AppCompatActivity() {

    private lateinit var etSearch: EditText
    private lateinit var llItems: android.widget.LinearLayout
    private lateinit var chips: Map<String, TextView>
    private var filter = "semua"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stok)

        // Keep the bottom bar above the phone's navigation bar / gesture area
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val basePadding = bottomNav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadding + bars.bottom)
            insets
        }

        etSearch = findViewById(R.id.etSearch)
        llItems = findViewById(R.id.llItems)

        // Banner: first sentence in bold
        findViewById<TextView>(R.id.tvBanner).text = HtmlCompat.fromHtml(
            "<b>2 bahan di bawah batas minimum.</b> Segera restock agar produksi tidak terhenti " +
                    "\u2014 pesanan #PR-0241 butuh Kain Polyester.",
            HtmlCompat.FROM_HTML_MODE_COMPACT
        )

        // Filter chips
        chips = mapOf(
            "semua" to findViewById<TextView>(R.id.chipAll),
            "menipis" to findViewById<TextView>(R.id.chipLow),
            "habis" to findViewById<TextView>(R.id.chipOut),
            "aman" to findViewById<TextView>(R.id.chipSafe)
        )
        chips.forEach { (key, chip) ->
            chip.setOnClickListener {
                filter = key
                updateChips()
                applyFilter()
            }
        }

        // Search
        findViewById<View>(R.id.btnSearch).setOnClickListener {
            etSearch.requestFocus()
        }
        etSearch.doAfterTextChanged { applyFilter() }

        // + button -> "Tambah Bahan Baku" bottom sheet
        findViewById<View>(R.id.fabAdd).setOnClickListener {
            TambahBahanSheet().show(supportFragmentManager, "tambah_bahan")
        }

        // Tap a stock card -> Update Stok page for that material
        for (i in 0 until llItems.childCount) {
            val item = llItems.getChildAt(i)
            val name = (item.tag as String).split("|")[0]
            item.setOnClickListener {
                bahanList.find { it.name == name }?.let { openUpdate(it) }
            }
        }

        // Bottom navigation (Stok is the current page)
        findViewById<View>(R.id.navHome).setOnClickListener {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        findViewById<View>(R.id.navProduction).setOnClickListener {
            startActivity(
                Intent(this, ProduksiActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        findViewById<View>(R.id.navFinance).setOnClickListener {
            startActivity(
                Intent(this, KeuanganActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    private fun updateChips() {
        chips.forEach { (key, chip) ->
            if (key == filter) {
                chip.setBackgroundResource(R.drawable.bg_chip_selected)
                chip.setTextColor(android.graphics.Color.WHITE)
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_outline)
                chip.setTextColor(ContextCompat.getColor(this, R.color.sd_text))
            }
        }
    }

    // Each item card has android:tag="Name|status" (status = aman / menipis / habis)
    private fun applyFilter() {
        val query = etSearch.text.toString().trim().lowercase()
        for (i in 0 until llItems.childCount) {
            val item = llItems.getChildAt(i)
            val (name, status) = (item.tag as String).split("|")

            val matchesFilter = when (filter) {
                "menipis" -> status == "menipis" || status == "habis" // below minimum
                "habis" -> status == "habis"
                "aman" -> status == "aman"
                else -> true
            }
            val matchesSearch = name.lowercase().contains(query)

            item.visibility = if (matchesFilter && matchesSearch) View.VISIBLE else View.GONE
        }
    }

    // Sample data (replace with real data later). Keep names the same as the card tags in the XML.
    private data class Bahan(
        val name: String,
        val initials: String,
        val stock: Int,
        val unit: String,
        val min: Int,
        val location: String,
        val avatarBg: Int,
        val avatarColor: String
    )

    private val bahanList = mutableListOf(
        Bahan("Kain Katun 24s", "KK", 120, "m", 30, "Gudang A", R.drawable.bg_chip_purple, "#8B85E3"),
        Bahan("Kain Polyester", "KP", 8, "m", 20, "Gudang A", R.drawable.bg_soft_orange, "#D97706"),
        Bahan("Benang Merah", "BM", 0, "pcs", 12, "Rak 3", R.drawable.bg_soft_red, "#DC2626"),
        Bahan("Kancing 12mm", "KJ", 540, "pcs", 100, "Rak 1", R.drawable.bg_chip_purple, "#8B85E3")
    )

    private fun openUpdate(b: Bahan) {
        updateStokLauncher.launch(
            Intent(this, StokUpdateActivity::class.java)
                .putExtra(StokUpdateActivity.EXTRA_NAME, b.name)
                .putExtra(StokUpdateActivity.EXTRA_INITIALS, b.initials)
                .putExtra(StokUpdateActivity.EXTRA_STOCK, b.stock)
                .putExtra(StokUpdateActivity.EXTRA_UNIT, b.unit)
                .putExtra(StokUpdateActivity.EXTRA_MIN, b.min)
                .putExtra(StokUpdateActivity.EXTRA_LOCATION, b.location)
                .putExtra(StokUpdateActivity.EXTRA_AVATAR_BG, b.avatarBg)
                .putExtra(StokUpdateActivity.EXTRA_AVATAR_COLOR, Color.parseColor(b.avatarColor))
        )
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private val updateStokLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data ?: return@registerForActivityResult
            val name = data.getStringExtra(StokUpdateActivity.EXTRA_NAME) ?: return@registerForActivityResult
            val newStock = data.getIntExtra(StokUpdateActivity.EXTRA_STOCK, 0)

            val idx = bahanList.indexOfFirst { it.name == name }
            if (idx != -1) {
                val updated = bahanList[idx].copy(stock = newStock)
                bahanList[idx] = updated

                // Refresh tampilan list & angka summary
                val status = getStatus(updated.stock, updated.min)
                for (i in 0 until llItems.childCount) {
                    val child = llItems.getChildAt(i)
                    if ((child.tag as String).split("|")[0] == name) {
                        llItems.removeViewAt(i)
                        llItems.addView(createBahanCard(updated, status), i)
                        break
                    }
                }
                updateSummary()
                applyFilter()
            }
        }
    }

    private fun getStatus(stock: Int, min: Int): String = when {
        stock <= 0 -> "habis"
        stock < min -> "menipis"
        else -> "aman"
    }

    private fun updateSummary() {
        val total = bahanList.size
        val habis = bahanList.count { getStatus(it.stock, it.min) == "habis" }
        val menipisOnly = bahanList.count { getStatus(it.stock, it.min) == "menipis" }
        val aman = bahanList.count { getStatus(it.stock, it.min) == "aman" }
        val belowMin = menipisOnly + habis

        chips["semua"]?.text = "Semua ($total)"
        chips["menipis"]?.text = "Menipis ($belowMin)"
        chips["habis"]?.text = "Habis ($habis)"
        chips["aman"]?.text = "Aman ($aman)"

        findViewById<TextView>(R.id.tvBanner).text = HtmlCompat.fromHtml(
            "<b>$belowMin bahan di bawah batas minimum.</b> Segera restock agar produksi tidak terhenti.",
            HtmlCompat.FROM_HTML_MODE_COMPACT
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun createBahanCard(b: Bahan, status: String): View {
        val (badgeText, badgeBg, badgeColor, barBg) = when (status) {
            "habis" -> arrayOf("Habis", R.drawable.bg_soft_red, "#DC2626", R.drawable.bg_bar_red)
            "menipis" -> arrayOf("Menipis", R.drawable.bg_soft_orange, "#D97706", R.drawable.bg_bar_orange)
            else -> arrayOf("Aman", R.drawable.bg_soft_green, "#059669", R.drawable.bg_bar_purple)
        }

        val barWeight = when {
            b.stock <= 0 -> 3f
            b.min <= 0 -> 100f
            else -> ((b.stock.toFloat() / (b.min * 2f)) * 100f).coerceIn(3f, 100f)
        }

        val card = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundResource(R.drawable.bg_card)
            tag = "${b.name}|$status"
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener { openUpdate(b) }
        }

        val tvAvatar = TextView(this).apply {
            text = b.initials
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = android.view.Gravity.CENTER
            setTextColor(android.graphics.Color.parseColor(b.avatarColor))
            setBackgroundResource(b.avatarBg)
            layoutParams = android.widget.LinearLayout.LayoutParams(dp(44), dp(44))
        }

        val middleCol = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            ).apply {
                marginStart = dp(12)
                marginEnd = dp(12)
            }
        }

        val tvName = TextView(this).apply {
            text = b.name
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(ContextCompat.getColor(this@StokActivity, R.color.sd_text))
        }

        val tvSub = TextView(this).apply {
            text = "${b.stock} ${b.unit} · min. ${b.min} ${b.unit} · ${b.location}"
            textSize = 11f
            setTextColor(ContextCompat.getColor(this@StokActivity, R.color.sd_muted))
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }

        val track = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            weightSum = 100f
            setBackgroundResource(R.drawable.bg_track)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, dp(6)
            ).apply { topMargin = dp(8) }
        }

        track.addView(View(this).apply {
            setBackgroundResource(barBg as Int)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.MATCH_PARENT, barWeight
            )
        })

        middleCol.addView(tvName)
        middleCol.addView(tvSub)
        middleCol.addView(track)

        val rightCol = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.END
        }

        rightCol.addView(TextView(this).apply {
            text = badgeText as String
            textSize = 10f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(android.graphics.Color.parseColor(badgeColor as String))
            setBackgroundResource(badgeBg as Int)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        })

        rightCol.addView(TextView(this).apply {
            text = "${b.stock} ${b.unit}"
            textSize = 11f
            setTextColor(ContextCompat.getColor(this@StokActivity, R.color.sd_muted))
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        })

        card.addView(tvAvatar)
        card.addView(middleCol)
        card.addView(rightCol)
        return card
    }
}

