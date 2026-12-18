package com.example.mts_lec_project

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Keep the bottom bar above the phone's navigation bar / gesture area
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val basePadding = bottomNav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadding + bars.bottom)
            insets
        }

        findViewById<View>(R.id.btnBell).setOnClickListener {
            startActivity(Intent(this, NotifikasiActivity::class.java))
        }
        findViewById<TextView>(R.id.tvAllAlerts).setOnClickListener { toast("Lihat semua perhatian") }
        findViewById<TextView>(R.id.tvManage).setOnClickListener { toast("Kelola produksi") }

        // Bottom navigation (Beranda is the current page)
        findViewById<View>(R.id.navStock).setOnClickListener {
            startActivity(Intent(this, StokActivity::class.java))
        }
        findViewById<View>(R.id.navProduction).setOnClickListener {
            startActivity(Intent(this, ProduksiActivity::class.java))
        }
        findViewById<View>(R.id.navFinance).setOnClickListener {
            startActivity(Intent(this, KeuanganActivity::class.java))
        }
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
