package com.example.mts_lec_project

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.text.SimpleDateFormat

class KeuanganActivity : AppCompatActivity() {
    private val repository by lazy { StokDigiRepository(this) }
    private var month = Calendar.getInstance().get(Calendar.MONTH)
    private var year = Calendar.getInstance().get(Calendar.YEAR)
    private var ledger = emptyList<DocumentSnapshot>()
    private lateinit var incomeView: TextView
    private lateinit var expenseView: TextView
    private lateinit var profitView: TextView
    private lateinit var list: LinearLayout
    private lateinit var monthSummary: TextView
    private lateinit var chart: LinearLayout
    private lateinit var legacyTransactions: View
    private val jakarta = java.util.TimeZone.getTimeZone("Asia/Jakarta")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_keuangan)
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val basePadding = bottomNav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadding + bars.bottom)
            insets
        }
        incomeView = findViewById(R.id.tvMonthIncome)
        expenseView = findViewById(R.id.tvMonthExpense)
        profitView = findViewById(R.id.tvMonthProfit)
        list = findViewById(R.id.llTransactions)
        monthSummary = findViewById(R.id.tvMonthSummary)
        chart = findViewById(R.id.llCashflowBars)
        legacyTransactions = findViewById(R.id.llLegacyTransactions)
        legacyTransactions.visibility = View.GONE
        findViewById<View>(R.id.btnMonth).setOnClickListener {
            DatePickerDialog(this, { _, y, m, _ -> year = y; month = m; render() }, year, month, 1).show()
        }
        findViewById<View>(R.id.tvReport).setOnClickListener {
            startActivity(Intent(this, LaporanLabaRugiActivity::class.java).putExtra("year", year).putExtra("month", month))
        }
        findViewById<View>(R.id.fabAdd).setOnClickListener { TambahTransaksiSheet().show(supportFragmentManager, "tambah_transaksi") }
        findViewById<View>(R.id.navHome).setOnClickListener { open(MainActivity::class.java) }
        findViewById<View>(R.id.navStock).setOnClickListener { open(StokActivity::class.java) }
        findViewById<View>(R.id.navProduction).setOnClickListener { open(ProduksiActivity::class.java) }
        repository.listen("ledger", this) { ledger = it; render() }
    }

    private fun render() {
        val cal = Calendar.getInstance(jakarta).apply { set(year, month, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0) }
        val start = cal.time
        cal.add(Calendar.MONTH, 1)
        val end = cal.time
        val rows = ledger.filter { val d = it.getTimestamp("createdAt")?.toDate(); d != null && d >= start && d < end }
        val income = rows.filter { it.getString("direction") == "in" }.sumOf { (it.getLong("amount") ?: 0L).coerceAtLeast(0) }
        val expense = rows.filter { it.getString("direction") == "out" }.sumOf { (it.getLong("amount") ?: 0L).coerceAtLeast(0) }
        incomeView.text = rupiah(income); expenseView.text = rupiah(expense); profitView.text = rupiah(income - expense)
        val titleDate = Calendar.getInstance(jakarta).apply { set(year, month, 1) }
        val monthName = SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).apply { timeZone = jakarta }.format(titleDate.time)
        monthSummary.text = "$monthName · ${rows.size} transaksi"
        findViewById<TextView>(R.id.btnMonth).text = SimpleDateFormat("MMMM ▾", Locale("id", "ID")).apply { timeZone = jakarta }.format(titleDate.time)
        renderChart()
        list.removeAllViews()
        rows.sortedByDescending { it.getTimestamp("createdAt")?.seconds ?: 0 }.forEach { doc ->
            val amount = doc.getLong("amount") ?: 0L
            list.addView(TextView(this).apply { text = "${doc.getString("category").orEmpty()} · ${doc.getString("note").orEmpty()}     ${rupiah(amount)}"; setPadding(0, 8, 0, 8) })
        }
    }

    private fun renderChart() {
        chart.removeAllViews()
        val months = (5 downTo 0).map { offset ->
            Calendar.getInstance(jakarta).apply { set(year, month, 1); add(Calendar.MONTH, -offset) }
        }
        val values = months.map { c ->
            val begin = c.time
            val end = Calendar.getInstance(jakarta).apply { time = begin; add(Calendar.MONTH, 1) }.time
            val matching = ledger.filter { val d = it.getTimestamp("createdAt")?.toDate(); d != null && d >= begin && d < end }
            Pair(matching.filter { it.getString("direction") == "in" }.sumOf { it.getLong("amount") ?: 0L }, matching.filter { it.getString("direction") == "out" }.sumOf { it.getLong("amount") ?: 0L })
        }
        val max = (values.maxOfOrNull { maxOf(it.first, it.second) } ?: 0L).coerceAtLeast(1L)
        months.forEachIndexed { index, c ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
            val pair = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL; layoutParams = LinearLayout.LayoutParams(-1, (130 * resources.displayMetrics.density).toInt()) }
            val inHeight = (10 + values[index].first * 110 / max).toInt()
            val outHeight = (10 + values[index].second * 110 / max).toInt()
            pair.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams((12 * resources.displayMetrics.density).toInt(), (inHeight * resources.displayMetrics.density).toInt()); setBackgroundResource(R.drawable.bg_bar_main) })
            pair.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams((12 * resources.displayMetrics.density).toInt(), (outHeight * resources.displayMetrics.density).toInt()).apply { marginStart = (2 * resources.displayMetrics.density).toInt() }; setBackgroundResource(R.drawable.bg_bar_red) })
            col.addView(pair)
            col.addView(TextView(this).apply { text = SimpleDateFormat("MMM", Locale("id", "ID")).apply { timeZone = jakarta }.format(c.time); textSize = 10f; setTextColor(androidx.core.content.ContextCompat.getColor(this@KeuanganActivity, if (index == 5) R.color.sd_purple else R.color.sd_muted)) })
            chart.addView(col)
        }
    }

    private fun open(target: Class<*>) = startActivity(Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
}
