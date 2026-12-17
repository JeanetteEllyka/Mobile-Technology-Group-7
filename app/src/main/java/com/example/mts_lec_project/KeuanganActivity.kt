package com.example.mts_lec_project

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class KeuanganActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_keuangan)

        // Keep the bottom bar above the phone's navigation bar / gesture area
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val basePadding = bottomNav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadding + bars.bottom)
            insets
        }

        findViewById<View>(R.id.btnMonth).setOnClickListener { toast("Pilih bulan") }
        findViewById<View>(R.id.tvReport).setOnClickListener {
            startActivity(Intent(this, LaporanLabaRugiActivity::class.java))
        }

        // + button -> "Tambah Transaksi" bottom sheet
        findViewById<View>(R.id.fabAdd).setOnClickListener {
            TambahTransaksiSheet().show(supportFragmentManager, "tambah_transaksi")
        }

        // Bottom navigation (Keuangan is the current page)
        findViewById<View>(R.id.navHome).setOnClickListener { open(MainActivity::class.java) }
        findViewById<View>(R.id.navStock).setOnClickListener { open(StokActivity::class.java) }
        findViewById<View>(R.id.navProduction).setOnClickListener { open(ProduksiActivity::class.java) }
    }

    private fun open(target: Class<*>) {
        startActivity(
            Intent(this, target)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
