package com.example.mts_lec_project

import android.os.Bundle
import android.content.Intent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import java.time.LocalDate

class NotifikasiActivity : AppCompatActivity() {
    private lateinit var container: LinearLayout
    private var saved = emptyList<Alert>()
    private var orders = emptyList<DocumentSnapshot>()
    private var restocks = emptyList<DocumentSnapshot>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifikasi)
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }
        container = findViewById(R.id.llToday)
        val repo = StokDigiRepository(this)
        repo.listen("alerts", this) { docs -> saved = docs.sortedByDescending { it.getTimestamp("createdAt") }.map { doc ->
            Alert(doc.getString("type").orEmpty(), doc.getString("title") ?: "Notifikasi", doc.getString("message").orEmpty(), doc.getString("sourceId").orEmpty())
        }; render() }
        repo.listen("orders", this) { orders = it; render() }
        repo.listen("restocks", this) { restocks = it; render() }
    }

    private fun render() {
        val docs = saved + derivedAlerts()
        container.removeAllViews()
        findViewById<TextView>(R.id.tvCount).text = "${docs.size} perlu tindakan"
        if (docs.isEmpty()) {
            card(container, "Belum ada notifikasi", "Notifikasi baru akan tampil di sini.")
            return
        }
        docs.forEach { alert ->
            card(container, alert.title, alert.message) {
                when (alert.type) {
                    "stock" -> if (alert.sourceId.isNotBlank()) startActivity(Intent(this, StokUpdateActivity::class.java).putExtra("itemId", alert.sourceId)) else openScreen(StokActivity::class.java)
                    "order" -> openScreen(DetailPesananActivity::class.java, alert.sourceId)
                    "restock" -> startActivity(Intent(this, RestockDetailActivity::class.java).putExtra(RestockDetailActivity.EXTRA_ID, alert.sourceId))
                    "finance" -> openScreen(KeuanganActivity::class.java)
                    else -> Unit
                }
            }
        }
    }

    private data class Alert(val type: String, val title: String, val message: String, val sourceId: String)

    private fun derivedAlerts(): List<Alert> {
        val today = LocalDate.now()
        val alerts = mutableListOf<Alert>()
        orders.filter { it.getString("stage") != "completed" }.forEach { order ->
            val deadline = runCatching { LocalDate.parse(order.getString("deadline")) }.getOrNull() ?: return@forEach
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, deadline)
            if (days in 0..2) alerts += Alert("order", "${order.getString("code").orEmpty()} segera jatuh tempo", "${order.getString("name").orEmpty()} · ${if (days == 0L) "Hari ini" else "$days hari lagi"}", order.id)
        }
        restocks.filter { it.getString("stage") != "received" }.forEach { restock ->
            val eta = runCatching { LocalDate.parse(restock.getString("eta")) }.getOrNull() ?: return@forEach
            if (eta.isBefore(today)) alerts += Alert("restock", "Restock terlambat", "${restock.getString("supplier").orEmpty()} · ETA $eta", restock.id)
        }
        return alerts
    }
}
