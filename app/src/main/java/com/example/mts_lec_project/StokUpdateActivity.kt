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

class StokUpdateActivity : AppCompatActivity() {

    // Sample data for Kain Polyester (replace with real data later)
    private var stock = 8
    private val minStock = 20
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
            toast("Stok ditambah $amount m")
            etNote.text.clear()
            render()
        }
        findViewById<Button>(R.id.btnReduce).setOnClickListener {
            if (amount > stock) {
                toast("Stok tidak cukup")
            } else {
                stock -= amount
                toast("Stok dikurangi $amount m")
                etNote.text.clear()
                render()
            }
        }
        // TODO: save the change (database / API) and add it to "Riwayat Terakhir"

        render()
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
