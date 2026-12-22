package com.example.mts_lec_project

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import java.time.ZoneId

private val restockStages = listOf("created", "processing", "shipping", "received")
private val restockStageLabels = mapOf("created" to "Pesanan Dibuat", "processing" to "Diproses Supplier", "shipping" to "Dalam Pengiriman", "received" to "Barang Diterima")
private val rupiah = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
private val restockDateFormat = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))

class RestockListActivity : AppCompatActivity() {
    private lateinit var repo: StokDigiRepository
    private var all: List<DocumentSnapshot> = emptyList()
    private var filter = "Semua"
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContentView(R.layout.activity_restock_list); repo = StokDigiRepository(this)
        findViewById<View?>(R.id.btnRestockBack)?.setOnClickListener { finish() }
        findViewById<View>(R.id.btnCreateRestock).setOnClickListener { startActivity(Intent(this, RestockFormActivity::class.java)) }
        val chips = mapOf(R.id.chipRestockAll to "Semua", R.id.chipRestockActive to "Berjalan", R.id.chipRestockOverdue to "Terlambat")
        chips.forEach { (id, value) -> findViewById<View>(id).setOnClickListener { filter = value; render() } }
        render()
        repo.listen("restocks", this) { all = it; render() }
    }
    private fun render() {
        val container = findViewById<LinearLayout>(R.id.containerRestockList); container.removeAllViews()
        val now = Date()
        val today = LocalDate.now(ZoneId.of("Asia/Jakarta"))
        val selected = all.filter { d -> val stage = d.getString("stage") ?: restockStages.first(); val eta = runCatching { LocalDate.parse(d.getString("eta")) }.getOrNull(); val overdue = stage != "received" && eta != null && eta.isBefore(today); when(filter) { "Berjalan" -> stage != "received"; "Terlambat" -> overdue; else -> true } }
        selected.forEach { d ->
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16,16,16,16); setBackgroundResource(R.drawable.bg_card); isClickable = true; isFocusable = true }
            val title = TextView(this).apply { text = d.getString("supplier") ?: "Supplier"; textSize = 15f; setTextColor(getColor(R.color.sd_text)); setTypeface(typeface, android.graphics.Typeface.BOLD) }
            val created = (d.get("createdAt") as? Timestamp)?.toDate()?.let(restockDateFormat::format) ?: ""
            card.addView(title); card.addView(TextView(this).apply { text = "Dibuat · $created"; setTextColor(getColor(R.color.sd_muted)); textSize = 11f })
            card.addView(TextView(this).apply { text = "${d.getString("itemName") ?: "Produk"} · ${d.getLong("quantity") ?: 0} ${d.getString("unit") ?: "pcs"}"; setTextColor(getColor(R.color.sd_text)); textSize = 12f; setPadding(0,12,0,0) })
            card.addView(TextView(this).apply { text = "Total ${rupiah.format(d.getLong("total") ?: 0)}"; setTextColor(getColor(R.color.sd_text)); textSize = 12f })
            val stage = d.getString("stage") ?: restockStages.first(); val eta = runCatching { LocalDate.parse(d.getString("eta")) }.getOrNull(); val overdue = stage != "received" && eta != null && eta.isBefore(LocalDate.now(ZoneId.of("Asia/Jakarta")))
            card.addView(TextView(this).apply { text = if(overdue) "Terlambat" else restockStageLabels[stage] ?: stage; setTextColor(getColor(if(overdue) android.R.color.holo_red_dark else R.color.sd_purple)); textSize = 12f; setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0,10,0,0) })
            card.setOnClickListener { startActivity(Intent(this, RestockDetailActivity::class.java).putExtra(RestockDetailActivity.EXTRA_ID, d.id)) }
            val lp = LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = 10 }; container.addView(card, lp)
        }
        if(selected.isEmpty()) container.addView(TextView(this).apply { text = "Belum ada restock."; setTextColor(getColor(R.color.sd_muted)); setPadding(8,24,8,24) })
    }
}

class RestockFormActivity : AppCompatActivity() {
    private lateinit var repo: StokDigiRepository
    private var items: List<DocumentSnapshot> = emptyList()
    private var selectedItem: DocumentSnapshot? = null
    private lateinit var productField: EditText
    private lateinit var courierField: EditText
    private lateinit var trackingField: EditText
    private lateinit var etaField: EditText
    private lateinit var radioGroup: RadioGroup
    private lateinit var courierWrap: View
    private lateinit var trackingWrap: View
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContentView(R.layout.activity_restock_form); repo = StokDigiRepository(this)
        findViewById<View?>(R.id.btnRestockFormBack)?.setOnClickListener { finish() }
        productField = findViewById(R.id.etRestockProduct); courierField = findViewById(R.id.etShippingCourier); trackingField = findViewById(R.id.etShippingTrackingNumber); etaField = findViewById(R.id.etShippingEta); radioGroup=findViewById(R.id.rgRestockShippingMode)
        productField.isFocusable = false; productField.isClickable = true
        productField.setOnClickListener { val choices=items.toList(); if(choices.isEmpty()) { Toast.makeText(this,"Belum ada item tersimpan",Toast.LENGTH_SHORT).show(); return@setOnClickListener }; AlertDialog.Builder(this).setTitle("Pilih Produk").setItems(choices.map { "${it.getString("name") ?: "Item"} · stok ${it.getLong("stock") ?: 0} ${it.getString("unit") ?: "pcs"}" }.toTypedArray()) { _, i -> selectedItem=choices[i]; productField.setText(choices[i].getString("name")) }.show() }
        repo.listen("items", this) { items = it.filter { item -> item.getBoolean("archived") != true } }
        courierWrap=courierField; trackingWrap=trackingField
        radioGroup.check(R.id.rbShippingKurirToko)
        radioGroup.setOnCheckedChangeListener { _, checked -> val tracked=checked==R.id.rbShippingEkspedisi; courierWrap.visibility=if(tracked) View.VISIBLE else View.GONE; trackingWrap.visibility=if(tracked) View.VISIBLE else View.GONE }
        courierWrap.visibility=View.GONE; trackingWrap.visibility=View.GONE
        etaField.isFocusable=false; etaField.isClickable=true
        etaField.setOnClickListener { val c=Calendar.getInstance(); DatePickerDialog(this,{_,y,m,d->etaField.setText(String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d))},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show() }
        findViewById<Button>(R.id.btnSaveRestock).setOnClickListener { save() }
    }
    private fun save() {
        val supplier=findViewById<EditText>(R.id.etRestockSupplier).text.toString().trim(); val item=selectedItem; val qty=findViewById<EditText>(R.id.etRestockQuantity).text.toString().toLongOrNull(); val price=findViewById<EditText>(R.id.etRestockUnitPrice).text.toString().toLongOrNull(); val dp=findViewById<EditText>(R.id.etRestockDownPayment).text.toString().toLongOrNull() ?: 0L; val mode=findViewById<RadioGroup>(R.id.rgRestockShippingMode); val checked=mode.checkedRadioButtonId
        if(supplier.isBlank() || item==null || qty==null || qty<=0 || price==null || price<0 || etaField.text.isBlank() || checked==-1) { Toast.makeText(this,"Lengkapi supplier, produk tersimpan, jumlah, harga, metode, dan ETA",Toast.LENGTH_LONG).show(); return }
        val shipping=when(checked){ R.id.rbShippingEkspedisi->"ekspedisi"; R.id.rbShippingKurirToko->"kurir_toko"; R.id.rbShippingInstan->"instan"; else->"ambil_sendiri" }; val courier=courierField.text.toString().trim(); val tracking=trackingField.text.toString().trim()
        if(shipping=="ekspedisi" && (courier.isBlank() || tracking.isBlank())) { Toast.makeText(this,"Isi nama Ekspedisi dan Nomor Resi",Toast.LENGTH_SHORT).show(); return }
        val button=findViewById<Button>(R.id.btnSaveRestock)
        repo.submit(this,"createRestock",mapOf("supplier" to supplier,"itemId" to item.id,"quantity" to qty,"unitPrice" to price,"deposit" to dp,"mode" to shipping,"courier" to if(shipping=="ekspedisi") courier else "","tracking" to if(shipping=="ekspedisi") tracking else "","eta" to etaField.text.toString()),button) { finish() }
    }
}

class RestockDetailActivity : AppCompatActivity() {
    companion object { const val EXTRA_ID="restock_id" }
    private lateinit var repo: StokDigiRepository
    private var restock: DocumentSnapshot? = null
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContentView(R.layout.activity_restock_detail); repo=StokDigiRepository(this); val id=intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }; repo.document("restocks",id,this) { restock=it; render(it) }
        findViewById<View?>(R.id.btnRestockDetailBack)?.setOnClickListener { finish() }
        findViewById<Button>(R.id.btnUpdateRestockStatus).setOnClickListener { advance() }; findViewById<Button>(R.id.btnMarkRestockReceived).setOnClickListener { confirmReceipt() }
    }
    private fun render(d: DocumentSnapshot) {
        findViewById<TextView>(R.id.tvDetailSupplier).text=d.getString("supplier") ?: "Supplier"; findViewById<TextView>(R.id.tvDetailCreatedAt).text="Dibuat · "+((d.get("createdAt") as? Timestamp)?.toDate()?.let(restockDateFormat::format) ?: "")
        val stage=d.getString("stage") ?: restockStages.first(); findViewById<TextView>(R.id.tvDetailStatus).text=restockStageLabels[stage] ?: stage
        val etaText=d.getString("eta").orEmpty(); val eta=runCatching { LocalDate.parse(etaText) }.getOrNull(); val overdue=stage!="received" && eta!=null && eta.isBefore(LocalDate.now(ZoneId.of("Asia/Jakarta"))); findViewById<TextView>(R.id.tvDetailOverdue).visibility=if(overdue) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvDetailProducts).text="${d.getString("itemName") ?: "Produk"} · ${d.getLong("quantity") ?: 0} ${d.getString("unit") ?: "pcs"}"
        findViewById<TextView>(R.id.tvDetailTotal).text="Total · ${rupiah.format(d.getLong("total") ?: 0)}"; findViewById<TextView>(R.id.tvDetailDownPayment).text="DP Dibayar · ${rupiah.format(d.getLong("paid") ?: 0)}"; findViewById<TextView>(R.id.tvDetailRemainingPayment).text="Sisa Pembayaran · ${rupiah.format(((d.getLong("total") ?: 0)-(d.getLong("paid") ?: 0)).coerceAtLeast(0))}"
        val mode=d.getString("mode") ?: "-"; findViewById<TextView>(R.id.tvDetailShippingMode).text="Metode · ${mapOf("ekspedisi" to "Ekspedisi", "kurir_toko" to "Kurir Toko", "instan" to "Instan", "ambil_sendiri" to "Ambil Sendiri")[mode] ?: mode}"
        val tracked=mode.equals("ekspedisi", ignoreCase = true) || mode=="courier"; val courierView=findViewById<EditText>(R.id.etDetailCourier); val trackingView=findViewById<EditText>(R.id.etDetailTrackingNumber); courierView.visibility=if(tracked) View.VISIBLE else View.GONE; trackingView.visibility=if(tracked) View.VISIBLE else View.GONE; courierView.setText(d.getString("courier") ?: ""); trackingView.setText(d.getString("tracking") ?: ""); courierView.isEnabled=false; trackingView.isEnabled=false; findViewById<TextView>(R.id.tvDetailEta).text="ETA · ${etaText.ifBlank { "Belum ditentukan" }}"
        val ids=listOf(R.id.tvStageCreated,R.id.tvStageSupplierProcessing,R.id.tvStageShipping,R.id.tvStageReceived); val idx=restockStages.indexOf(stage).coerceAtLeast(0); ids.forEachIndexed { i,id -> findViewById<TextView>(id).apply { text=(if(i<=idx) "● " else "○ ")+restockStageLabels.getValue(restockStages[i]); setTextColor(getColor(if(i<=idx) R.color.sd_purple else R.color.sd_muted)) } }
        findViewById<Button>(R.id.btnUpdateRestockStatus).apply { isEnabled=stage!="received" && stage!="shipping"; text=if(stage=="received" || stage=="shipping") "Status Pengiriman" else "Lanjut: ${restockStageLabels[restockStages[(idx+1).coerceAtMost(3)]]}" }; findViewById<Button>(R.id.btnMarkRestockReceived).visibility=if(stage=="shipping") View.VISIBLE else View.GONE; findViewById<Button>(R.id.btnMarkRestockReceived).isEnabled=stage=="shipping"
    }
    private fun advance() { val d=restock ?: return; val stage=d.getString("stage") ?: restockStages.first(); val next=restockStages.getOrNull(restockStages.indexOf(stage)+1) ?: return; if(next=="received") return; repo.submit(this,"advanceRestock",mapOf("restockId" to d.id,"stage" to next),findViewById(R.id.btnUpdateRestockStatus)) }
    private fun confirmReceipt() { val d=restock ?: return; if(d.getString("stage")!="shipping") return; AlertDialog.Builder(this).setTitle("Konfirmasi Penerimaan").setMessage("Barang diterima? Stok akan bertambah dan sisa pembayaran dicatat sebagai pengeluaran.").setNegativeButton("Batal",null).setPositiveButton("Ya, Terima") { _,_ -> repo.submit(this,"advanceRestock",mapOf("restockId" to d.id,"stage" to "received"),findViewById(R.id.btnMarkRestockReceived)) }.show() }
}
