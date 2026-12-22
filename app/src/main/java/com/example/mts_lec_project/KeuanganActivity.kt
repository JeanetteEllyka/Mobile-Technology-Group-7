package com.example.mts_lec_project

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.firestore.DocumentSnapshot
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class KeuanganActivity : AppCompatActivity() {
    private val repository by lazy { StokDigiRepository(this) }
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val locale = Locale.forLanguageTag("id-ID")
    private var period = YearMonth.now(jakarta)
    private var ledger = emptyList<DocumentSnapshot>()
    private lateinit var incomeView: TextView
    private lateinit var expenseView: TextView
    private lateinit var profitView: TextView
    private lateinit var list: LinearLayout
    private lateinit var monthSummary: TextView
    private lateinit var chart: LinearLayout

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
        findViewById<View>(R.id.btnMonth).setOnClickListener {
            DatePickerDialog(this, { _, year, month, _ ->
                period = YearMonth.of(year, month + 1)
                render()
            }, period.year, period.monthValue - 1, 1).show()
        }
        findViewById<View>(R.id.tvReport).setOnClickListener {
            startActivity(Intent(this, LaporanLabaRugiActivity::class.java)
                .putExtra("year", period.year).putExtra("month", period.monthValue - 1))
        }
        findViewById<View>(R.id.fabAdd).setOnClickListener { TambahTransaksiSheet().show(supportFragmentManager, "tambah_transaksi") }
        findViewById<View>(R.id.navHome).setOnClickListener { open(MainActivity::class.java) }
        findViewById<View>(R.id.navStock).setOnClickListener { open(StokActivity::class.java) }
        findViewById<View>(R.id.navProduction).setOnClickListener { open(ProduksiActivity::class.java) }
        repository.listen("ledger", this) { ledger = it; render() }
    }

    private fun render() {
        val byMonth = ledger.mapNotNull { entry ->
            val direction = entry.getString("direction")
            val timestamp = entry.getTimestamp("createdAt") ?: return@mapNotNull null
            if (direction != "in" && direction != "out") return@mapNotNull null
            YearMonth.from(timestamp.toDate().toInstant().atZone(jakarta)) to entry
        }.groupBy({ it.first }, { it.second })
        val rows = byMonth[period].orEmpty()
        val (income, expense) = totals(rows)
        incomeView.text = rupiah(income)
        expenseView.text = rupiah(expense)
        profitView.text = rupiah(income - expense)
        monthSummary.text = "${period.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))} · ${rows.size} transaksi"
        findViewById<TextView>(R.id.btnMonth).text = period.format(DateTimeFormatter.ofPattern("MMMM '▾'", locale))
        renderChart(byMonth)

        list.removeAllViews()
        if (rows.isEmpty()) {
            list.addView(TextView(this).apply { text = "Belum ada transaksi bulan ini." })
        }
        rows.sortedByDescending { it.getTimestamp("createdAt") }.forEach { doc ->
            val isIncome = doc.getString("direction") == "in"
            val direction = if (isIncome) "Pemasukan" else "Pengeluaran"
            val category = doc.getString("category").orEmpty()
            val note = doc.getString("note").orEmpty()
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            row.addView(TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                text = listOf(direction, category, note).filter { it.isNotBlank() }.joinToString(" · ")
                setTextColor(ContextCompat.getColor(this@KeuanganActivity, R.color.sd_text))
            })
            row.addView(TextView(this).apply {
                setPadding(dp(8), 0, 0, 0)
                text = "${if (isIncome) "+" else "−"} ${rupiah(amount(doc))}"
                setTextColor(Color.parseColor(if (isIncome) "#047857" else "#B91C1C"))
            })
            list.addView(row)
        }
    }

    private fun amount(entry: DocumentSnapshot): Long =
        (entry.getLong("amount") ?: 0L).coerceAtLeast(0)

    private fun totals(entries: List<DocumentSnapshot>): Pair<Long, Long> =
        entries.partition { it.getString("direction") == "in" }
            .let { (income, expense) -> income.sumOf(::amount) to expense.sumOf(::amount) }

    private fun renderChart(byMonth: Map<YearMonth, List<DocumentSnapshot>>) {
        chart.removeAllViews()
        val months = (5 downTo 0).map { period.minusMonths(it.toLong()) }
        val values = months.map { totals(byMonth[it].orEmpty()) }
        val max = values.maxOf { maxOf(it.first, it.second) }.coerceAtLeast(1L)
        val monthLabel = DateTimeFormatter.ofPattern("MMM", locale)
        months.forEachIndexed { index, month ->
            val (income, expense) = values[index]
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            val pair = LinearLayout(this).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, dp(130))
                contentDescription = "${month.format(monthLabel)} · Pemasukan ${rupiah(income)} · Pengeluaran ${rupiah(expense)}"
            }
            pair.addView(chartBar(income, max, R.drawable.bg_bar_green))
            pair.addView(chartBar(expense, max, R.drawable.bg_bar_red))
            col.addView(pair)
            col.addView(TextView(this).apply {
                text = month.format(monthLabel)
                textSize = 10f
                setTextColor(ContextCompat.getColor(this@KeuanganActivity, if (month == period) R.color.sd_purple else R.color.sd_muted))
            })
            chart.addView(col)
        }
    }

    private fun chartBar(value: Long, max: Long, background: Int): View = View(this).apply {
        val height = if (value == 0L) 0 else (dp(120) * (value.toDouble() / max)).roundToInt().coerceAtLeast(1)
        layoutParams = LinearLayout.LayoutParams(dp(12), height).apply { marginStart = dp(2) }
        setBackgroundResource(background)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun open(target: Class<*>) = startActivity(Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
}
