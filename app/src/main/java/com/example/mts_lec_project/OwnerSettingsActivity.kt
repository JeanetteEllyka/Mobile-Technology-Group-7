package com.example.mts_lec_project

import android.os.Bundle
import android.text.InputType
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity

class OwnerSettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (20 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
            setBackgroundColor(getColor(R.color.sd_bg))
        }
        setContentView(ScrollView(this).apply { addView(layout) })
        card(layout, "Pengaturan Notifikasi",
            "Kanal ini menerima peringatan stok dan menjadi pilihan awal untuk pesanan baru.")
        val phone = formField(layout, "WhatsApp pemilik", InputType.TYPE_CLASS_PHONE)
        val email = formField(layout, "Email pemilik",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val whatsapp = CheckBox(this).apply { text = "WhatsApp" }
        val mail = CheckBox(this).apply { text = "Email" }
        layout.addView(whatsapp)
        layout.addView(mail)
        val save = actionButton(layout, "Simpan pengaturan").apply { isEnabled = false }
        actionButton(layout, "Kembali").setOnClickListener { finish() }
        val repo = StokDigiRepository(this)
        var loaded = false
        repo.profile(this) {
            if (loaded) return@profile
            phone.setText(it.getString("phone"))
            email.setText(it.getString("email"))
            val channels = (it.get("channels") as? List<*>).orEmpty()
            whatsapp.isChecked = "whatsapp" in channels
            mail.isChecked = "email" in channels
            loaded = true
            save.isEnabled = true
        }
        save.setOnClickListener {
            val values = buildList {
                if (whatsapp.isChecked) add("whatsapp")
                if (mail.isChecked) add("email")
            }
            repo.submit(this, "preferences", mapOf(
                "phone" to phone.text.toString(), "email" to email.text.toString(), "channels" to values,
            ), save) { finish() }
        }
    }
}
