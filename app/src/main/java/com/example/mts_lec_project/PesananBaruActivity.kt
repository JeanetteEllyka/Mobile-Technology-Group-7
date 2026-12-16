package com.example.mts_lec_project

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.core.widget.doAfterTextChanged
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class PesananBaruActivity : AppCompatActivity() {

    private val orderNumber = "#PR-0244"   // TODO: generate the next number from your data
    private val metersPerPiece = 0.8       // 200 pcs -> 160 m, as in the design

    private lateinit var etQty: EditText
    private lateinit var tvEstimate: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pesanan_baru)

        val etCustomer = findViewById<EditText>(R.id.etCustomer)
        val etProduct = findViewById<EditText>(R.id.etProduct)
        val etPrice = findViewById<EditText>(R.id.etPrice)
        val etDeadline = findViewById<EditText>(R.id.etDeadline)
        val etNote = findViewById<EditText>(R.id.etNote)
        etQty = findViewById(R.id.etQty)
        tvEstimate = findViewById(R.id.tvEstimate)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        // Deadline: tap to pick a date
        val calendar = Calendar.getInstance()
        val dateFormat = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
        etDeadline.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    calendar.set(year, month, day)
                    etDeadline.setText(dateFormat.format(calendar.time))
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        // Update the material estimate while typing the quantity
        etQty.doAfterTextChanged { updateEstimate() }
        updateEstimate()

        findViewById<Button>(R.id.btnCreate).setOnClickListener {
            val customer = etCustomer.text.toString().trim()
            val product = etProduct.text.toString().trim()
            val qty = etQty.text.toString().trim()
            val price = etPrice.text.toString().trim()
            val deadline = etDeadline.text.toString().trim()
            val note = etNote.text.toString().trim() // optional

            if (customer.isEmpty() || product.isEmpty() || qty.isEmpty() ||
                price.isEmpty() || deadline.isEmpty()
            ) {
                Toast.makeText(this, "Lengkapi data pesanan terlebih dahulu", Toast.LENGTH_SHORT).show()
            } else {
                // TODO: save the order (database / API) here
                Toast.makeText(this, "Pesanan $orderNumber dibuat", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun updateEstimate() {
        val qty = etQty.text.toString().toIntOrNull() ?: 0
        if (qty <= 0) {
            tvEstimate.text = HtmlCompat.fromHtml(
                "<b>Estimasi bahan:</b> isi jumlah pesanan untuk melihat perkiraan kebutuhan kain.",
                HtmlCompat.FROM_HTML_MODE_COMPACT
            )
            return
        }
        val meters = qty * metersPerPiece
        val metersText = if (meters % 1.0 == 0.0) meters.toInt().toString() else "%.1f".format(meters)
        // TODO: replace the stock sentence with a real check against your stock data
        tvEstimate.text = HtmlCompat.fromHtml(
            "<b>Estimasi bahan:</b> $qty pcs \u00b1 $metersText m kain. " +
                    "Stok Kain Katun cukup \u2713 \u00b7 Benang Merah kurang, segera restock.",
            HtmlCompat.FROM_HTML_MODE_COMPACT
        )
    }
}
