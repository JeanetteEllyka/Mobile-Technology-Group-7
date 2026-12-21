
package com.example.mts_lec_project

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.google.firebase.firestore.DocumentSnapshot

class StokActivity : AppCompatActivity() {

    private lateinit var etSearch: EditText
    private lateinit var llItems: LinearLayout
    private lateinit var chips: Map<String, TextView>

    private var filter = "semua"
    private var records: List<DocumentSnapshot> = emptyList()

    private val repository by lazy {
        StokDigiRepository(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stok)

        // Bottom navigation padding
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val basePadding = bottomNav.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars()
            )

            view.setPadding(
                view.paddingLeft,
                view.paddingTop,
                view.paddingRight,
                basePadding + bars.bottom
            )

            insets
        }

        etSearch = findViewById(R.id.etSearch)
        llItems = findViewById(R.id.llItems)

        chips = mapOf(
            "semua" to findViewById(R.id.chipAll),
            "menipis" to findViewById(R.id.chipLow),
            "habis" to findViewById(R.id.chipOut),
            "aman" to findViewById(R.id.chipSafe)
        )

        // Filter chips
        chips.forEach { (key, chip) ->
            chip.setOnClickListener {
                filter = key
                updateChips()
                render()
            }
        }

        // Search
        findViewById<View>(R.id.btnSearch).setOnClickListener {
            etSearch.requestFocus()
        }

        etSearch.doAfterTextChanged {
            render()
        }

        // Add material
        findViewById<View>(R.id.fabAdd).setOnClickListener {
            TambahBahanSheet().show(
                supportFragmentManager,
                "tambah_bahan"
            )
        }

        // Restock list
        findViewById<View>(R.id.btnRestockList).setOnClickListener {
            openRestock()
        }

        // Bottom navigation
        findViewById<View>(R.id.navHome).setOnClickListener {
            startActivity(
                Intent(this, MainActivity::class.java)
            )
        }

        findViewById<View>(R.id.navProduction).setOnClickListener {
            startActivity(
                Intent(this, ProduksiActivity::class.java)
            )
        }

        findViewById<View>(R.id.navFinance).setOnClickListener {
            startActivity(
                Intent(this, KeuanganActivity::class.java)
            )
        }

        // Listen to Firestore changes
        repository.listen("items", this) { documents ->
            records = documents
            render()
        }
    }

    // Update selected filter appearance
    private fun updateChips() {
        chips.forEach { (key, chip) ->
            chip.setBackgroundResource(
                if (key == filter) {
                    R.drawable.bg_chip_selected
                } else {
                    R.drawable.bg_chip_outline
                }
            )

            chip.setTextColor(
                if (key == filter) {
                    Color.WHITE
                } else {
                    ContextCompat.getColor(this, R.color.sd_text)
                }
            )
        }
    }

    // Determine stock status
    private fun getStatus(stock: Long, minimum: Long): String {
        return when {
            stock <= 0L -> "habis"
            stock <= minimum -> "menipis"
            else -> "aman"
        }
    }

    // Render Firestore records into stock cards
    private fun render() {
        llItems.removeAllViews()

        val query = etSearch.text.toString()
            .trim()
            .lowercase()

        val activeRecords = records.filter {
            it.getBoolean("archived") != true
        }

        val filteredRecords = activeRecords.filter { document ->
            val name = document.getString("name").orEmpty()
            val stock = document.getLong("stock") ?: 0L
            val minimum = document.getLong("minimum") ?: 0L

            val status = getStatus(stock, minimum)

            val matchesSearch = name.lowercase().contains(query)

            val matchesFilter = when (filter) {
                "menipis" -> status == "menipis" || status == "habis"
                "habis" -> status == "habis"
                "aman" -> status == "aman"
                else -> true
            }

            matchesSearch && matchesFilter
        }

        filteredRecords.forEach { document ->
            val name = document.getString("name").orEmpty()
            val stock = document.getLong("stock") ?: 0L
            val minimum = document.getLong("minimum") ?: 0L
            val unit = document.getString("unit").orEmpty()
            val location = document.getString("location").orEmpty()

            val status = getStatus(stock, minimum)

            val card = createBahanCard(
                document = document,
                name = name,
                stock = stock,
                minimum = minimum,
                unit = unit,
                location = location,
                status = status
            )

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }

            llItems.addView(card, params)
        }

        updateSummary(activeRecords)
        updateChips()
    }

    // Update stock count summaries and banner
    private fun updateSummary(items: List<DocumentSnapshot>) {
        val total = items.size

        val habis = items.count {
            val stock = it.getLong("stock") ?: 0L
            stock <= 0L
        }

        val menipis = items.count {
            val stock = it.getLong("stock") ?: 0L
            val minimum = it.getLong("minimum") ?: 0L
            stock > 0L && stock <= minimum
        }

        val aman = items.count {
            val stock = it.getLong("stock") ?: 0L
            val minimum = it.getLong("minimum") ?: 0L
            stock > minimum
        }

        val belowMinimum = habis + menipis

        chips["semua"]?.text = "Semua ($total)"
        chips["menipis"]?.text = "Menipis ($belowMinimum)"
        chips["habis"]?.text = "Habis ($habis)"
        chips["aman"]?.text = "Aman ($aman)"

        findViewById<TextView>(R.id.tvBanner).text =
            HtmlCompat.fromHtml(
                "<b>$belowMinimum bahan di bawah batas minimum.</b> " +
                    "Segera restock agar produksi tidak terhenti.",
                HtmlCompat.FROM_HTML_MODE_COMPACT
            )
    }

    // Convert dp to pixels
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    // Create individual stock card
    private fun createBahanCard(
        document: DocumentSnapshot,
        name: String,
        stock: Long,
        minimum: Long,
        unit: String,
        location: String,
        status: String
    ): View {

        val badgeText: String
        val badgeBackground: Int
        val badgeColor: String
        val barBackground: Int
        val avatarBackground: Int
        val avatarColor: String

        when (status) {
            "habis" -> {
                badgeText = "Habis"
                badgeBackground = R.drawable.bg_soft_red
                badgeColor = "#DC2626"
                barBackground = R.drawable.bg_bar_red
                avatarBackground = R.drawable.bg_soft_red
                avatarColor = "#DC2626"
            }

            "menipis" -> {
                badgeText = "Menipis"
                badgeBackground = R.drawable.bg_soft_orange
                badgeColor = "#D97706"
                barBackground = R.drawable.bg_bar_orange
                avatarBackground = R.drawable.bg_soft_orange
                avatarColor = "#D97706"
            }

            else -> {
                badgeText = "Aman"
                badgeBackground = R.drawable.bg_soft_green
                badgeColor = "#059669"
                barBackground = R.drawable.bg_bar_purple
                avatarBackground = R.drawable.bg_chip_purple
                avatarColor = "#8B85E3"
            }
        }

        val initials = name
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }

        val barWeight = when {
            stock <= 0L -> 3f
            minimum <= 0L -> 100f
            else -> (
                stock.toFloat() / (minimum * 2f) * 100f
            ).coerceIn(3f, 100f)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundResource(R.drawable.bg_card)

            isClickable = true
            isFocusable = true

            setOnClickListener {
                startActivity(
                    Intent(
                        this@StokActivity,
                        StokUpdateActivity::class.java
                    ).putExtra("itemId", document.id)
                )
            }

            setOnLongClickListener {
                TambahBahanSheet.newInstance(
                    document.id,
                    document.data.orEmpty()
                ).show(
                    supportFragmentManager,
                    "edit_bahan"
                )

                true
            }
        }

        // Avatar
        val avatar = TextView(this).apply {
            text = initials
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(avatarColor))
            setBackgroundResource(avatarBackground)

            layoutParams = LinearLayout.LayoutParams(
                dp(44),
                dp(44)
            )
        }

        // Middle column
        val middleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginStart = dp(12)
                marginEnd = dp(12)
            }
        }

        val nameText = TextView(this).apply {
            text = name
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(
                ContextCompat.getColor(
                    this@StokActivity,
                    R.color.sd_text
                )
            )
        }

        val subText = TextView(this).apply {
            text = "$stock $unit · min. $minimum $unit · $location"
            textSize = 11f
            setTextColor(
                ContextCompat.getColor(
                    this@StokActivity,
                    R.color.sd_muted
                )
            )

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2)
            }
        }

        // Stock progress bar
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 100f
            setBackgroundResource(R.drawable.bg_track)

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(6)
            ).apply {
                topMargin = dp(8)
            }
        }

        track.addView(
            View(this).apply {
                setBackgroundResource(barBackground)

                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    barWeight
                )
            }
        )

        middleColumn.addView(nameText)
        middleColumn.addView(subText)
        middleColumn.addView(track)

        // Right column
        val rightColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }

        val badge = TextView(this).apply {
            text = badgeText
            textSize = 10f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(badgeColor))
            setBackgroundResource(badgeBackground)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }

        val stockText = TextView(this).apply {
            text = "$stock $unit"
            textSize = 11f
            setTextColor(
                ContextCompat.getColor(
                    this@StokActivity,
                    R.color.sd_muted
                )
            )

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }

        rightColumn.addView(badge)
        rightColumn.addView(stockText)

        card.addView(avatar)
        card.addView(middleColumn)
        card.addView(rightColumn)

        return card
    }

    private fun openRestock() {
        try {
            startActivity(
                Intent(this, RestockListActivity::class.java)
            )
        } catch (_: Exception) {
            // Restock screen unavailable
        }
    }
}
