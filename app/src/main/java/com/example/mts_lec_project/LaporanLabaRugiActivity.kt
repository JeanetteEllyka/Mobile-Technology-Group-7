package com.example.mts_lec_project

import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class LaporanLabaRugiActivity : AppCompatActivity() {

    // Sample figures for June 2026 (replace with real data later)
    private val pendapatan = 15_200_000L
    private val pembelianBahan = 7_600_000L
    private val operasional = 1_900_000L
    private val gaji = 1_450_000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_laporan_laba_rugi)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        // Net profit is calculated automatically: income - all expenses
        val laba = pendapatan - pembelianBahan - operasional - gaji

        findViewById<TextView>(R.id.tvIncome).text = "+ ${rupiah(pendapatan)}"
        findViewById<TextView>(R.id.tvMaterial).text = "\u2212 ${rupiah(pembelianBahan)}"
        findViewById<TextView>(R.id.tvOps).text = "\u2212 ${rupiah(operasional)}"
        findViewById<TextView>(R.id.tvSalary).text = "\u2212 ${rupiah(gaji)}"
        findViewById<TextView>(R.id.tvNet).text = rupiah(laba)
        findViewById<TextView>(R.id.tvProfitBig).text = rupiah(laba)

        findViewById<Button>(R.id.btnExport).setOnClickListener {
            // TODO: generate the PDF report (e.g. with android.graphics.pdf.PdfDocument)
            Toast.makeText(this, "Ekspor PDF belum dibuat", Toast.LENGTH_SHORT).show()
        }
    }

    private fun rupiah(amount: Long): String =
        "Rp " + String.format(Locale("id", "ID"), "%,d", amount)
}
