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

    private val bahanList = listOf(
        Bahan("Kain Katun 24s", "KK", 120, "m", 30, "Gudang A", R.drawable.bg_chip_purple, "#8B85E3"),
        Bahan("Kain Polyester", "KP", 8, "m", 20, "Gudang A", R.drawable.bg_soft_orange, "#D97706"),
        Bahan("Benang Merah", "BM", 0, "pcs", 12, "Rak 3", R.drawable.bg_soft_red, "#DC2626"),
        Bahan("Kancing 12mm", "KJ", 540, "pcs", 100, "Rak 1", R.drawable.bg_chip_purple, "#8B85E3")
    )

    private fun openUpdate(b: Bahan) {
        startActivity(
            Intent(this, StokUpdateActivity::class.java)
                .putExtra(StokUpdateActivity.EXTRA_NAME, b.name)
                .putExtra(StokUpdateActivity.EXTRA_INITIALS, b.initials)
                .putExtra(StokUpdateActivity.EXTRA_STOCK, b.stock)
                .putExtra(StokUpdateActivity.EXTRA_UNIT, b.unit)
                .putExtra(StokUpdateActivity.EXTRA_MIN, b.min)
                .putExtra(StokUpdateActivity.EXTRA_LOCATION, b.location)
                .putExtra(StokUpdateActivity.EXTRA_AVATAR_BG, b.avatarBg)
                .putExtra(StokUpdateActivity.EXTRA_AVATAR_COLOR, android.graphics.Color.parseColor(b.avatarColor))
        )
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
