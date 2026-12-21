package com.example.mts_lec_project

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged

class StokActivity : AppCompatActivity() {
    private lateinit var etSearch: EditText
    private lateinit var llItems: LinearLayout
    private lateinit var chips: Map<String, TextView>
    private var filter = "semua"
    private var records: List<com.google.firebase.firestore.DocumentSnapshot> = emptyList()
    private val repository by lazy { StokDigiRepository(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stok)
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val basePadding = bottomNav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadding + bars.bottom)
            insets
        }
        etSearch = findViewById(R.id.etSearch)
        llItems = findViewById(R.id.llItems)
        findViewById<TextView>(R.id.tvBanner).text = "Stok di bawah batas minimum perlu segera direstock."
        chips = mapOf("semua" to findViewById(R.id.chipAll), "menipis" to findViewById(R.id.chipLow), "habis" to findViewById(R.id.chipOut), "aman" to findViewById(R.id.chipSafe))
        chips.forEach { (key, chip) -> chip.setOnClickListener { filter = key; updateChips(); render() } }
        findViewById<View>(R.id.btnSearch).setOnClickListener { etSearch.requestFocus() }
        etSearch.doAfterTextChanged { render() }
        findViewById<View>(R.id.fabAdd).setOnClickListener { TambahBahanSheet().show(supportFragmentManager, "tambah_bahan") }
        findViewById<View>(R.id.btnRestockList).setOnClickListener { openRestock() }
        findViewById<View>(R.id.navHome).setOnClickListener { startActivity(Intent(this, MainActivity::class.java)) }
        findViewById<View>(R.id.navProduction).setOnClickListener { startActivity(Intent(this, ProduksiActivity::class.java)) }
        findViewById<View>(R.id.navFinance).setOnClickListener { startActivity(Intent(this, KeuanganActivity::class.java)) }
        repository.listen("items", this) { documents -> records = documents; render() }
    }

    private fun updateChips() = chips.forEach { (key, chip) ->
        chip.setBackgroundResource(if (key == filter) R.drawable.bg_chip_selected else R.drawable.bg_chip_outline)
        chip.setTextColor(if (key == filter) android.graphics.Color.WHITE else ContextCompat.getColor(this, R.color.sd_text))
    }

    private fun render() {
        llItems.removeAllViews()
        val query = etSearch.text.toString().trim().lowercase()
        records.filter { d ->
            if (d.getBoolean("archived") == true) return@filter false
            val name = d.getString("name").orEmpty()
            val stock = d.getLong("stock") ?: 0L
            val minimum = d.getLong("minimum") ?: 0L
            val status = if (stock <= 0) "habis" else if (stock <= minimum) "menipis" else "aman"
            name.lowercase().contains(query) && when (filter) {
                "menipis" -> status == "menipis" || status == "habis"
                "habis" -> status == "habis"
                "aman" -> status == "aman"
                else -> true
            }
        }.forEach { d ->
            val name = d.getString("name").orEmpty(); val stock = d.getLong("stock") ?: 0L
            val unit = d.getString("unit").orEmpty(); val minimum = d.getLong("minimum") ?: 0L
            val card = TextView(this).apply {
                text = "$name\n$stock $unit  ·  Minimum $minimum"
                textSize = 15f; setTextColor(ContextCompat.getColor(this@StokActivity, R.color.sd_text))
                setPadding(20, 18, 20, 18); setBackgroundResource(R.drawable.bg_sheet)
                isClickable = true; isFocusable = true
                setOnClickListener { startActivity(Intent(this@StokActivity, StokUpdateActivity::class.java).putExtra("itemId", d.id)) }
                setOnLongClickListener { TambahBahanSheet.newInstance(d.id, d.data.orEmpty()).show(supportFragmentManager, "edit_bahan"); true }
            }
            val params = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
            llItems.addView(card, params)
        }
    }

    private fun openRestock() = try { startActivity(Intent(this, RestockListActivity::class.java)) } catch (_: Exception) { }
}
