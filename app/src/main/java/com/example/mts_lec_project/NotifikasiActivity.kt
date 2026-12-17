package com.example.mts_lec_project

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class NotifikasiActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifikasi)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        // "N perlu tindakan" = number of notifications under HARI INI
        val llToday = findViewById<LinearLayout>(R.id.llToday)
        findViewById<TextView>(R.id.tvCount).text = "${llToday.childCount} perlu tindakan"

        // Tapping a notification opens the related page
        findViewById<View>(R.id.nBenang).setOnClickListener { open(StokActivity::class.java) }
        findViewById<View>(R.id.nPolyester).setOnClickListener { open(StokActivity::class.java) }
        findViewById<View>(R.id.nDeadline).setOnClickListener { openOrder(0) } // #PR-0241
        findViewById<View>(R.id.nSelesai).setOnClickListener { openOrder(3) }  // #PR-0236
        findViewById<View>(R.id.nBayar).setOnClickListener { open(KeuanganActivity::class.java) }
    }

    private fun open(target: Class<*>) {
        startActivity(
            Intent(this, target)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    }

    // index = position in PesananData.list
    private fun openOrder(index: Int) {
        startActivity(
            Intent(this, DetailPesananActivity::class.java)
                .putExtra(DetailPesananActivity.EXTRA_INDEX, index)
        )
    }
}
