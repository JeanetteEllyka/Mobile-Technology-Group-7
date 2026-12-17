package com.example.mts_lec_project

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class ProduksiActivity : AppCompatActivity() {

    private lateinit var llItems: LinearLayout
    private lateinit var chips: Map<String, TextView>
    private var filter = "semua"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_produksi)

        // Keep the bottom bar above the phone's navigation bar / gesture area
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val basePadding = bottomNav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadding + bars.bottom)
            insets
        }

        llItems = findViewById(R.id.llItems)

        // Tap an order card -> Detail Pesanan page (index matches PesananData.list)
        for (i in 0 until llItems.childCount) {
            llItems.getChildAt(i).setOnClickListener {
                startActivity(
                    Intent(this, DetailPesananActivity::class.java)
                        .putExtra(DetailPesananActivity.EXTRA_INDEX, i)
                )
            }
        }

        // Filter chips
        chips = mapOf(
            "semua" to findViewById<TextView>(R.id.chipAll),
            "pending" to findViewById<TextView>(R.id.chipPending),
            "persiapan" to findViewById<TextView>(R.id.chipPrep),
            "pengerjaan" to findViewById<TextView>(R.id.chipProgress),
            "selesai" to findViewById<TextView>(R.id.chipDone)
        )
        chips.forEach { (key, chip) ->
            chip.setOnClickListener {
                filter = key
                updateChips()
                applyFilter()
            }
        }

        findViewById<View>(R.id.btnSearch).setOnClickListener { toast("Cari produksi") }

        // + button -> Pesanan Baru page
        findViewById<View>(R.id.fabAdd).setOnClickListener {
            startActivity(Intent(this, PesananBaruActivity::class.java))
        }

        // Bottom navigation (Produksi is the current page)
        findViewById<View>(R.id.navHome).setOnClickListener {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        findViewById<View>(R.id.navStock).setOnClickListener {
            startActivity(
                Intent(this, StokActivity::class.java)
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
                chip.setTextColor(Color.WHITE)
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_outline)
                chip.setTextColor(ContextCompat.getColor(this, R.color.sd_text))
            }
        }
    }

    // Each order card has android:tag = its status (pending / persiapan / pengerjaan / selesai)
    private fun applyFilter() {
        for (i in 0 until llItems.childCount) {
            val item = llItems.getChildAt(i)
            val status = item.tag as String
            item.visibility = if (filter == "semua" || filter == status) View.VISIBLE else View.GONE
        }
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
