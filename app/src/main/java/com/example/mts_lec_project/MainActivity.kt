package com.example.mts_lec_project

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private var items = emptyList<DocumentSnapshot>()
    private var orders = emptyList<DocumentSnapshot>()
    private var restocks = emptyList<DocumentSnapshot>()
    private val storeZone = ZoneId.of("Asia/Jakarta")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        insetNavigation()
        val repo = StokDigiRepository(this)
        if (FirebaseEnvironment.auth?.currentUser == null) {
            login()
            return
        }
        findViewById<View>(R.id.btnBell).setOnClickListener { openScreen(NotifikasiActivity::class.java) }
        findViewById<View>(R.id.tvAllAlerts).setOnClickListener { openScreen(NotifikasiActivity::class.java) }
        findViewById<View>(R.id.tvManage).setOnClickListener { openScreen(ProduksiActivity::class.java) }
        findViewById<View>(R.id.navStock).setOnClickListener { openScreen(StokActivity::class.java) }
        findViewById<View>(R.id.navProduction).setOnClickListener { openScreen(ProduksiActivity::class.java) }
        findViewById<View>(R.id.navFinance).setOnClickListener { openScreen(KeuanganActivity::class.java) }
        val account = findViewById<TextView>(R.id.dashboardAccount)
        account.setOnClickListener {
            AlertDialog.Builder(this).setTitle("Akun Usaha")
                .setItems(arrayOf("Pengaturan Notifikasi", "Keluar")) { _, choice ->
                    if (choice == 0) openScreen(OwnerSettingsActivity::class.java)
                    else {
                        FirebaseEnvironment.auth?.signOut()
                        login()
                    }
                }.show()
        }
        repo.profile(this) { account.text = "${it.getString("business").orEmpty()} ▾" }
        repo.listen("items", this) { items = it.filter { item -> item.getBoolean("archived") != true }; renderOperations() }
        repo.listen("orders", this) { orders = it; renderOperations() }
        repo.listen("restocks", this) { restocks = it; renderOperations() }
        repo.listen("ledger", this, ::renderLedger)
        renderOperations()
        renderLedger(emptyList())
    }

    private fun login() {
        startActivity(Intent(this, LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    private fun renderOperations() {
        val today = LocalDate.now(storeZone).toString()
        val active = orders.filter { it.getString("stage") != "completed" }
        val low = items.filter { (it.getLong("stock") ?: 0L) <= (it.getLong("minimum") ?: 0L) }
        val late = restocks.filter {
            val eta = it.getString("eta").orEmpty()
            it.getString("stage") != "received" && eta.isNotEmpty() && eta < today
        }
        findViewById<TextView>(R.id.dashboardOrders).text = active.size.toString()
        findViewById<TextView>(R.id.dashboardLow).text = low.size.toString()
        val attention = findViewById<LinearLayout>(R.id.dashboardAttention).apply { removeAllViews() }
        if (low.isEmpty() && late.isEmpty()) card(attention, "Tidak ada peringatan stok atau restock")
        low.take(3).forEach { item ->
            card(attention, item.getString("name").orEmpty(),
                "Sisa ${item.getLong("stock")} ${item.getString("unit").orEmpty()} · min. ${item.getLong("minimum")}") {
                startActivity(Intent(this, StokUpdateActivity::class.java).putExtra("itemId", item.id))
            }
        }
        late.take(3).forEach { restock ->
            card(attention, "Restock terlambat · ${restock.getString("supplier")}", "ETA ${restock.getString("eta")}") {
                startActivity(Intent(this, RestockDetailActivity::class.java)
                    .putExtra(RestockDetailActivity.EXTRA_ID, restock.id))
            }
        }
        val list = findViewById<LinearLayout>(R.id.dashboardProduction).apply { removeAllViews() }
        if (active.isEmpty()) card(list, "Belum ada pesanan aktif")
        active.sortedBy { it.getString("deadline").orEmpty() }.take(3).forEach { order ->
            card(list, "${order.getString("code")} · ${order.getString("name")}",
                "${orderStages[order.getString("stage")].orEmpty()} · tenggat ${order.getString("deadline")}") {
                openScreen(DetailPesananActivity::class.java, order.id)
            }
        }
    }

    private fun renderLedger(entries: List<DocumentSnapshot>) {
        val month = YearMonth.now(storeZone)
        val format = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID"))
        val current = entries.filter {
            it.getTimestamp("createdAt")?.toDate()?.toInstant()?.atZone(storeZone)
                ?.let { time -> YearMonth.from(time) } == month
        }
        val net = current.sumOf {
            (it.getLong("amount") ?: 0L) * if (it.getString("direction") == "in") 1L else -1L
        }
        findViewById<TextView>(R.id.dashboardPeriod).text = "Laba Bersih · ${month.format(format)}"
        findViewById<TextView>(R.id.dashboardProfit).text = rupiah(net)
        findViewById<TextView>(R.id.dashboardTransactions).text = current.size.toString()
    }
}
