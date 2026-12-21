package com.example.mts_lec_project

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.firebase.firestore.DocumentSnapshot

class PesananBaruActivity : AppCompatActivity() {
    private var materials = emptyList<DocumentSnapshot>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pesanan_baru)
        val repo = StokDigiRepository(this)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val customer = findViewById<EditText>(R.id.etCustomer)
        val product = findViewById<EditText>(R.id.etProduct)
        val qty = findViewById<EditText>(R.id.etQty)
        val price = findViewById<EditText>(R.id.etPrice)
        val deadline = findViewById<EditText>(R.id.etDeadline)
        val note = findViewById<EditText>(R.id.etNote)
        val estimate = findViewById<TextView>(R.id.tvEstimate)
        val create = findViewById<Button>(R.id.btnCreate)
        create.text = "Buat Pesanan"
        pickDate(deadline)

        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val parent = create.parent as LinearLayout
        parent.addView(controls, parent.indexOfChild(estimate.parent as View))
        val material = spinner(controls, listOf("Pilih bahan dari stok"))
        val needed = formField(controls, "Kebutuhan bahan total", InputType.TYPE_CLASS_NUMBER)
        val payment = spinner(controls, listOf("Bayar penuh", "Down payment (DP)"))
        val paid = formField(controls, "Nominal diterima sekarang (Rp)", InputType.TYPE_CLASS_NUMBER)
        val phone = formField(controls, "WhatsApp pelanggan", InputType.TYPE_CLASS_PHONE)
        val email = formField(controls, "Email pelanggan",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val channel = spinner(controls, listOf("Kanal default usaha", "WhatsApp", "Email", "WhatsApp dan Email", "Tanpa pesan"))

        fun showEstimate() {
            val stock = materials.getOrNull(material.selectedItemPosition - 1)
            val amount = needed.text.toString().toLongOrNull()
            estimate.text = if (stock == null || amount == null) "Pilih bahan dan masukkan kebutuhan untuk cek stok."
            else "Kebutuhan: $amount ${stock.getString("unit")}. Stok: ${stock.getLong("stock") ?: 0}."
        }
        material.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                showEstimate()
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        needed.doAfterTextChanged { showEstimate() }
        showEstimate()
        repo.listen("items", this) { records ->
            val previous = materials.getOrNull(material.selectedItemPosition - 1)?.id
            materials = records.filter { it.getBoolean("archived") != true }.sortedBy { it.getString("name").orEmpty() }
            material.adapter = adapter(listOf("Pilih bahan dari stok") + materials.map { it.getString("name").orEmpty() })
            material.setSelection(materials.indexOfFirst { it.id == previous } + 1)
            showEstimate()
        }

        create.setOnClickListener {
            val chosen = materials.getOrNull(material.selectedItemPosition - 1)
            if (chosen == null) {
                estimate.text = "Pilih bahan dari stok terlebih dahulu."
                return@setOnClickListener
            }
            val channels = when (channel.selectedItemPosition) {
                1 -> listOf("whatsapp")
                2 -> listOf("email")
                3 -> listOf("whatsapp", "email")
                4 -> emptyList<String>()
                else -> null
            }
            val fields = mapOf(
                "customer" to customer.text.toString(), "name" to product.text.toString(),
                "quantity" to qty.text.toString().toLongOrNull(), "unitPrice" to price.text.toString().toLongOrNull(),
                "materialId" to chosen.id, "materialQuantity" to needed.text.toString().toLongOrNull(),
                "paymentMode" to if (payment.selectedItemPosition == 1) "deposit" else "full",
                "paid" to (paid.text.toString().toLongOrNull() ?: 0L),
                "deadline" to deadline.text.toString(), "note" to note.text.toString(),
                "phone" to phone.text.toString(), "email" to email.text.toString(), "channels" to channels,
            )
            repo.submit(this, "createOrder", fields, create) { id ->
                openScreen(DetailPesananActivity::class.java, id)
                finish()
            }
        }
    }

    private fun adapter(entries: List<String>) =
        ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, entries)

    private fun spinner(parent: LinearLayout, entries: List<String>) = Spinner(this).also {
        it.adapter = adapter(entries)
        it.minimumHeight = (48 * resources.displayMetrics.density).toInt()
        parent.addView(it, LinearLayout.LayoutParams(-1, -2))
    }
}
