package com.example.mts_lec_project

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot

internal val orderStages = linkedMapOf(
    "pending" to "Menunggu Diproses", "preparation" to "Bahan Disiapkan",
    "production" to "Sedang Diproduksi", "ready" to "Siap Diambil / Dikirim",
    "completed" to "Selesai",
)

class ProduksiActivity : AppCompatActivity() {
    private var orders = emptyList<DocumentSnapshot>()
    private var selected = ""
    private var query = ""
    private lateinit var list: LinearLayout
    private lateinit var chips: Map<String, TextView>
    private lateinit var progressSummary: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_produksi)
        insetNavigation()
        list = findViewById(R.id.llItems)
        progressSummary = findViewById<LinearLayout>(R.id.orderStageSummary).apply {
            orientation = LinearLayout.VERTICAL
        }
        val done = findViewById<TextView>(R.id.chipDone)
        val ready = TextView(this).apply {
            setPadding(done.paddingLeft, done.paddingTop, done.paddingRight, done.paddingBottom)
            textSize = 12f
        }
        val chipRow = done.parent as LinearLayout
        chipRow.addView(ready, chipRow.indexOfChild(done))
        chips = linkedMapOf(
            "" to findViewById(R.id.chipAll), "pending" to findViewById(R.id.chipPending),
            "preparation" to findViewById(R.id.chipPrep), "production" to findViewById(R.id.chipProgress),
            "ready" to ready, "completed" to done,
        )
        chips.forEach { (key, chip) -> chip.setOnClickListener { selected = key; render() } }
        findViewById<View>(R.id.btnSearch).setOnClickListener {
            val search = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_TEXT
                hint = "Nama pelanggan, produk, atau kode"
                setText(query)
            }
            AlertDialog.Builder(this).setTitle("Cari pesanan").setView(search)
                .setNegativeButton("Batal", null)
                .setNeutralButton("Hapus filter") { _, _ -> query = ""; render() }
                .setPositiveButton("Cari") { _, _ -> query = search.text.toString().trim(); render() }
                .show()
        }
        findViewById<View>(R.id.fabAdd).setOnClickListener { openScreen(PesananBaruActivity::class.java) }
        findViewById<View>(R.id.navHome).setOnClickListener { openScreen(MainActivity::class.java) }
        findViewById<View>(R.id.navStock).setOnClickListener { openScreen(StokActivity::class.java) }
        findViewById<View>(R.id.navFinance).setOnClickListener { openScreen(KeuanganActivity::class.java) }
        render()
        StokDigiRepository(this).listen("orders", this) {
            orders = it.sortedByDescending { order -> order.getTimestamp("createdAt") }
            render()
        }
    }

    private fun render() {
        val counts = orders.groupingBy { it.getString("stage").orEmpty() }.eachCount()
        findViewById<TextView>(R.id.orderCount).text = "${orders.size - (counts["completed"] ?: 0)} pesanan berjalan"
        chips.forEach { (key, chip) ->
            val label = if (key.isEmpty()) "Semua" else orderStages.getValue(key)
            val count = if (key.isEmpty()) orders.size else counts[key] ?: 0
            chip.text = "$label ($count)"
            chip.setBackgroundResource(if (key == selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_outline)
            chip.setTextColor(getColor(if (key == selected) android.R.color.white else R.color.sd_text))
        }
        list.removeAllViews()
        val matching = orders.filter { order ->
            (selected.isEmpty() || selected == order.getString("stage")) &&
                listOf("code", "name", "customer").any { order.getString(it).orEmpty().contains(query, ignoreCase = true) }
        }
        if (matching.isEmpty()) card(list, "Belum ada pesanan")
        for (order in matching) {
            val title = "${order.getString("code")} · ${order.getString("name")}"
            val status = orderStages[order.getString("stage")] ?: "—"
            val summary = "${order.getString("customer")} · ${order.getLong("quantity")} pcs · $status"
            card(list, title, summary) { openScreen(DetailPesananActivity::class.java, order.id) }
        }
        progressSummary.removeAllViews()
        for ((stage, label) in orderStages) {
            card(progressSummary, "$label · ${counts[stage] ?: 0}")
        }
    }
}
