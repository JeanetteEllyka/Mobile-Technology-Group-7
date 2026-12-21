package com.example.mts_lec_project

import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import java.util.Calendar
import java.util.Locale
import java.text.SimpleDateFormat
import android.widget.Toast

class LaporanLabaRugiActivity : AppCompatActivity() {
    private val repository by lazy { StokDigiRepository(this) }
    private var year = 0
    private var month = 0
    private var rows = emptyList<DocumentSnapshot>()
    private lateinit var income: TextView
    private lateinit var material: TextView
    private lateinit var ops: TextView
    private lateinit var salary: TextView
    private lateinit var net: TextView
    private lateinit var big: TextView
    private lateinit var other: TextView
    private lateinit var period: TextView
    private lateinit var subtitle: TextView
    private lateinit var comparison: android.widget.LinearLayout
    private val jakarta = java.util.TimeZone.getTimeZone("Asia/Jakarta")
    private val createPdf = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")) { uri -> if (uri != null) writePdf(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_laporan_laba_rugi)
        val now = Calendar.getInstance()
        year = intent.getIntExtra("year", now.get(Calendar.YEAR)); month = intent.getIntExtra("month", now.get(Calendar.MONTH))
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }
        income = findViewById(R.id.tvIncome); material = findViewById(R.id.tvMaterial); ops = findViewById(R.id.tvOps)
        salary = findViewById(R.id.tvSalary); net = findViewById(R.id.tvNet); big = findViewById(R.id.tvProfitBig)
        other = findViewById(R.id.tvOther); period = findViewById(R.id.tvReportPeriod); subtitle = findViewById(R.id.tvReportSubtitle)
        comparison = findViewById(R.id.llMonthlyComparison)
        findViewById<Button>(R.id.btnExport).setOnClickListener { createPdf.launch("Laporan-Laba-Rugi-$year-${month + 1}.pdf") }
        repository.listen("ledger", this) { rows = it; render() }
    }

    private fun render() {
        val start = Calendar.getInstance(jakarta).apply { set(year, month, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.time
        val end = Calendar.getInstance(jakarta).apply { setTime(start); add(Calendar.MONTH, 1) }.time
        val selected = rows.filter { val date = it.getTimestamp("createdAt")?.toDate(); date != null && date >= start && date < end }
        val totalIn = selected.filter { it.getString("direction") == "in" }.sumOf { it.getLong("amount") ?: 0L }
        val totalOut = selected.filter { it.getString("direction") == "out" }.sumOf { it.getLong("amount") ?: 0L }
        fun category(name: String) = selected.filter { it.getString("direction") == "out" && it.getString("category") == name }.sumOf { it.getLong("amount") ?: 0L }
        val periodName = SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).apply { timeZone = jakarta }.format(start)
        period.text = "Rincian $periodName"
        subtitle.text = "Ledger transaksi · ${selected.size} transaksi"
        income.text = "+ ${rupiah(totalIn)}"; material.text = "− ${rupiah(category("Pembelian Bahan"))}"
        ops.text = "− ${rupiah(category("Operasional"))}"; salary.text = "− ${rupiah(category("Gaji"))}"
        other.text = "− ${rupiah(totalOut - category("Pembelian Bahan") - category("Operasional") - category("Gaji"))}"
        net.text = rupiah(totalIn - totalOut); big.text = rupiah(totalIn - totalOut)
        renderComparison()
    }

    private fun renderComparison() {
        comparison.removeAllViews()
        val history = (1..3).map { offset ->
            val start = Calendar.getInstance(jakarta).apply { set(year, month, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0); add(Calendar.MONTH, -offset) }
            val end = Calendar.getInstance(jakarta).apply { time = start.time; add(Calendar.MONTH, 1) }.time
            val matching = rows.filter { val date = it.getTimestamp("createdAt")?.toDate(); date != null && date >= start.time && date < end }
            val result = matching.sumOf { doc -> (if (doc.getString("direction") == "in") 1L else -1L) * (doc.getLong("amount") ?: 0L) }
            Triple(start.time, result, matching.size)
        }.reversed()
        val max = history.maxOfOrNull { kotlin.math.abs(it.second.toDouble()) }?.coerceAtLeast(1.0) ?: 1.0
        history.forEach { (date, netAmount, count) ->
            val card = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                setPadding(14, 12, 14, 12)
                background = androidx.core.content.ContextCompat.getDrawable(this@LaporanLabaRugiActivity, R.drawable.bg_card)
                layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (8 * resources.displayMetrics.density).toInt() }
            }
            val details = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 1f) }
            details.addView(TextView(this).apply { text = SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).apply { timeZone = jakarta }.format(date); textSize = 13f; setTypeface(typeface, android.graphics.Typeface.BOLD) })
            val track = android.widget.FrameLayout(this).apply { setBackgroundResource(R.drawable.bg_track); layoutParams = android.widget.LinearLayout.LayoutParams(-1, (6 * resources.displayMetrics.density).toInt()).apply { topMargin = (8 * resources.displayMetrics.density).toInt() } }
            val magnitude = kotlin.math.abs(netAmount.toDouble())
            val fraction = (magnitude / max).coerceIn(0.01, 1.0)
            val density = resources.displayMetrics.density
            val barWidthPx = (fraction * 100.0 * density).toInt().coerceAtLeast(2)
            track.addView(View(this).apply { setBackgroundResource(R.drawable.bg_bar_purple); layoutParams = android.widget.FrameLayout.LayoutParams(barWidthPx, -1) })
            details.addView(track)
            val amount = TextView(this).apply { text = "${rupiah(netAmount)}\n$count transaksi"; textSize = 12f; gravity = android.view.Gravity.END; setPadding((12 * resources.displayMetrics.density).toInt(), 0, 0, 0) }
            card.addView(details); card.addView(amount); comparison.addView(card)
        }
    }

    private fun writePdf(uri: Uri) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f }
        val canvas: Canvas = page.canvas
        canvas.drawText("Laporan Laba Rugi · ${month + 1}/$year", 40f, 60f, paint)
        paint.textSize = 14f
        canvas.drawText("Pendapatan: ${income.text}", 40f, 110f, paint)
        canvas.drawText("Pembelian bahan: ${material.text}", 40f, 140f, paint)
        canvas.drawText("Operasional: ${ops.text}", 40f, 170f, paint)
        canvas.drawText("Gaji: ${salary.text}", 40f, 200f, paint)
        canvas.drawText("Lainnya: ${other.text}", 40f, 230f, paint)
        canvas.drawText("Laba bersih: ${net.text}", 40f, 270f, paint)
        document.finishPage(page)
        try {
            val output = contentResolver.openOutputStream(uri) ?: throw java.io.IOException("Could not open selected file")
            output.use { document.writeTo(it) }
            Toast.makeText(this, "PDF berhasil disimpan", Toast.LENGTH_SHORT).show()
        } catch (error: Exception) {
            Toast.makeText(this, "PDF gagal disimpan: ${error.localizedMessage ?: "kesalahan berkas"}", Toast.LENGTH_LONG).show()
        } finally { document.close() }
    }
}
