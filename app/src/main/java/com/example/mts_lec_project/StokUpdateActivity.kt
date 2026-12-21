package com.example.mts_lec_project

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import android.content.Intent

class StokUpdateActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_NAME = "name"
        const val EXTRA_INITIALS = "initials"
        const val EXTRA_STOCK = "stock"
        const val EXTRA_UNIT = "unit"
        const val EXTRA_MIN = "min"
        const val EXTRA_LOCATION = "location"
        const val EXTRA_AVATAR_BG = "avatar_bg"
        const val EXTRA_AVATAR_COLOR = "avatar_color"
    }

    private var stock = 8
    private var minStock = 20
    private var unit = "m"
    private var amount = 10
    private val step = 1 // how much the - / + buttons change the amount

    private lateinit var tvStock: TextView
    private lateinit var tvAmount: TextView
    private lateinit var tvLowBadge: TextView
    private lateinit var etNote: EditText
    private lateinit var amountChips: Map<Int, TextView>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stok_update)

        tvStock = findViewById(R.id.tvStock)
        tvAmount = findViewById(R.id.tvAmount)
        tvLowBadge = findViewById(R.id.tvLowBadge)
        etNote = findViewById(R.id.etNote)

        // ---- Show the material that was tapped on the Stok page ----
        val name = intent.getStringExtra(EXTRA_NAME) ?: "Kain Polyester"
        val initials = intent.getStringExtra(EXTRA_INITIALS) ?: "KP"
        val location = intent.getStringExtra(EXTRA_LOCATION) ?: "Gudang A"
        stock = intent.getIntExtra(EXTRA_STOCK, 8)
        minStock = intent.getIntExtra(EXTRA_MIN, 20)
        unit = intent.getStringExtra(EXTRA_UNIT) ?: "m"

        findViewById<TextView>(R.id.tvHeaderSub).text = name
        findViewById<TextView>(R.id.tvName).text = name
        findViewById<TextView>(R.id.tvInfo).text = "$location \u00b7 min. $minStock $unit"
        findViewById<TextView>(R.id.tvUnitLong).text = if (unit == "m") "meter" else unit
        findViewById<TextView>(R.id.tvUnitShort).text = unit
        findViewById<TextView>(R.id.tvAvatar).apply {
            text = initials
            setBackgroundResource(intent.getIntExtra(EXTRA_AVATAR_BG, R.drawable.bg_soft_orange))
            setTextColor(intent.getIntExtra(EXTRA_AVATAR_COLOR, Color.parseColor("#D97706")))
        }

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        // - / + buttons
        findViewById<TextView>(R.id.btnMinus).setOnClickListener {
            if (amount > step) amount -= step
            render()
        }
        findViewById<TextView>(R.id.btnPlus).setOnClickListener {
            amount += step
            render()
        }

        // Quick amount chips
        amountChips = mapOf(
            10 to findViewById<TextView>(R.id.chip10),
            25 to findViewById<TextView>(R.id.chip25),
            50 to findViewById<TextView>(R.id.chip50),
            100 to findViewById<TextView>(R.id.chip100)
        )
        amountChips.forEach { (value, chip) ->
            chip.setOnClickListener {
                amount = value
                render()
            }
        }

        // Tambah / Kurangi
        findViewById<Button>(R.id.btnAdd).setOnClickListener {
            stock += amount
            sendResult(name)
            toast("Stok ditambah $amount $unit")
            etNote.text.clear()
            render()
        }
        findViewById<Button>(R.id.btnReduce).setOnClickListener {
            if (amount > stock) {
                toast("Stok tidak cukup")
            } else {
                stock -= amount
                sendResult(name)
                toast("Stok dikurangi $amount $unit")
                etNote.text.clear()
                render()
            }
        }
        // TODO: save the change (database / API) and add it to "Riwayat Terakhir"

        render()
    }


    private fun sendResult(name: String) {
        val result = Intent().apply {
            putExtra(EXTRA_NAME, name)
            putExtra(EXTRA_STOCK, stock)
        }
        setResult(RESULT_OK, result)
    }

    private fun render() {
        tvAmount.text = amount.toString()
        tvStock.text = stock.toString()

        val low = stock < minStock
        tvLowBadge.visibility = if (low) View.VISIBLE else View.GONE
        tvStock.setTextColor(
            if (low) Color.parseColor("#F59E0B")
            else ContextCompat.getColor(this, R.color.sd_text)
        )

        amountChips.forEach { (value, chip) ->
            if (value == amount) {
                chip.setBackgroundResource(R.drawable.bg_chip_selected)
                chip.setTextColor(Color.WHITE)
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_outline)
                chip.setTextColor(ContextCompat.getColor(this, R.color.sd_muted))
            }
        }
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
