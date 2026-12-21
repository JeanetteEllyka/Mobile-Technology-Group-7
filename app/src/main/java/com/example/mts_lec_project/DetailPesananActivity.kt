package com.example.mts_lec_project

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import java.text.DateFormat
import java.util.Date

class DetailPesananActivity : AppCompatActivity() {
    companion object { const val EXTRA_ID = "id" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_ID)
        if (id.isNullOrEmpty()) {
            finish()
            return
        }
        setContentView(R.layout.activity_detail_pesanan)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val repo = StokDigiRepository(this)
        val next = findViewById<Button>(R.id.btnNext).apply { isEnabled = false }
        val historyButton = findViewById<Button>(R.id.btnHistory).apply { isEnabled = false }
        val note = findViewById<EditText>(R.id.etStatusNote)
        val parent = next.parent as LinearLayout
        val payment = actionButton(parent, "Catat pelunasan").apply { isEnabled = false }
        val progress = findViewById<TextView>(R.id.tvProgress)
        val timeline = (progress.parent as View).parent as LinearLayout
        while (timeline.childCount > 1) timeline.removeViewAt(1)
        repo.document("orders", id, this) { order ->
            renderHeader(order)
            val stage = order.getString("stage")
            val keys = orderStages.keys.toList()
            val index = keys.indexOf(stage)
            progress.text = "${index + 1} dari ${keys.size}"
            while (timeline.childCount > 1) timeline.removeViewAt(1)
            keys.forEachIndexed { step, key ->
                val mark = when {
                    step < index || stage == "completed" -> "✓"
                    step == index -> "●"
                    else -> "○"
                }
                card(timeline, "$mark  ${orderStages.getValue(key)}")
            }

            val target = keys.getOrNull(index + 1).takeIf { index >= 0 }
            next.visibility = if (target == null) View.GONE else View.VISIBLE
            next.isEnabled = target != null
            next.text = if (target == "completed") "Konfirmasi Selesai" else "Lanjut ke ${orderStages[target] ?: ""}"
            next.setOnClickListener {
                if (target == null) return@setOnClickListener
                val submit = {
                    repo.submit(this, "advanceOrder",
                        mapOf("orderId" to id, "stage" to target, "note" to note.text.toString()), next) {
                        note.text.clear()
                    }
                }
                if (target == "completed") AlertDialog.Builder(this)
                    .setTitle("Konfirmasi pemenuhan pesanan")
                    .setMessage("Stok bahan akan dikurangi saat pesanan ditandai Selesai.")
                    .setNegativeButton("Batal", null).setPositiveButton("Selesai") { _, _ -> submit() }
                    .show()
                else submit()
            }
            val due = (order.getLong("total") ?: 0L) - (order.getLong("paid") ?: 0L)
            payment.visibility = if (due > 0L) View.VISIBLE else View.GONE
            payment.isEnabled = due > 0L
            payment.text = "Catat pembayaran ${rupiah(due)}"
            payment.setOnClickListener {
                AlertDialog.Builder(this).setTitle("Pembayaran diterima?")
                    .setMessage("Catat ${rupiah(due)} sebagai uang masuk.")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Catat") { _, _ ->
                        repo.submit(this, "orderPayment", mapOf("orderId" to id, "amount" to due), payment)
                    }.show()
            }
            historyButton.isEnabled = true
            historyButton.setOnClickListener {
                val history = (order.get("history") as? List<*>).orEmpty()
                    .mapNotNull { it as? Map<*, *> }
                    .joinToString("\n\n") { entry ->
                        val timestamp = (entry["at"] as? Number)?.toLong()
                        val date = timestamp?.let { DateFormat.getDateTimeInstance().format(Date(it)) }.orEmpty()
                        val label = orderStages[entry["stage"] as? String].orEmpty()
                        listOf(label, date, entry["note"] as? String ?: "").filter { it.isNotBlank() }.joinToString(" · ")
                    }
                AlertDialog.Builder(this).setTitle("Riwayat Perubahan")
                    .setMessage(history.ifBlank { "Belum ada riwayat." }).setPositiveButton("Tutup", null).show()
            }
        }
    }

    private fun renderHeader(order: DocumentSnapshot) {
        findViewById<TextView>(R.id.tvTitle).text = "${order.getString("code")} · ${order.getString("name")}"
        findViewById<TextView>(R.id.tvSub).text = order.getString("customer")
        findViewById<TextView>(R.id.tvBadge).text = orderStages[order.getString("stage")]
        findViewById<TextView>(R.id.tvDeadline).text = order.getString("deadline")
        findViewById<TextView>(R.id.tvQty).text = "${order.getLong("quantity")} pcs"
        findViewById<TextView>(R.id.tvValue).text = rupiah(order.getLong("total") ?: 0L)
        findViewById<TextView>(R.id.tvMaterial).text =
            "${order.getString("materialName")} · ${order.getLong("materialQuantity")} ${order.getString("materialUnit")}"
    }
}
