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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DetailPesananActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_INDEX = "index"
    }

    private lateinit var order: Pesanan
    private lateinit var etNote: EditText
    private lateinit var btnNext: Button

    private val circleIds = listOf(R.id.circle1, R.id.circle2, R.id.circle3, R.id.circle4)
    private val lineIds = listOf(R.id.line1, R.id.line2, R.id.line3)
    private val titleIds = listOf(R.id.stepTitle1, R.id.stepTitle2, R.id.stepTitle3, R.id.stepTitle4)
    private val subIds = listOf(R.id.stepSub1, R.id.stepSub2, R.id.stepSub3, R.id.stepSub4)

    // Sub-text of each step when it is finished / when it is the current step
    private val doneText = listOf(
        "Diterima \u00b7 %s", "Bahan disiapkan \u00b7 %s", "Pengerjaan selesai \u00b7 %s", "Selesai \u00b7 %s"
    )
    private val currentText = listOf(
        "Menunggu diproses \u00b7 %s", "Bahan sedang disiapkan \u00b7 %s", "Berjalan sejak %s", "Selesai \u00b7 %s"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_pesanan)

        val index = intent.getIntExtra(EXTRA_INDEX, 0)
        order = PesananData.list.getOrElse(index) { PesananData.list[0] }

        etNote = findViewById(R.id.etStatusNote)
        btnNext = findViewById(R.id.btnNext)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        // Static info card
        findViewById<TextView>(R.id.tvDeadline).apply {
            text = order.deadline
            setTextColor(
                if (order.urgent) Color.parseColor("#DC2626")
                else ContextCompat.getColor(this@DetailPesananActivity, R.color.sd_text)
            )
        }
        findViewById<TextView>(R.id.tvQty).text = "${order.qty} pcs"
        findViewById<TextView>(R.id.tvValue).text = order.value
        findViewById<TextView>(R.id.tvMaterial).text = order.material

        // Move the order to the next stage
        btnNext.setOnClickListener {
            if (order.stage < 3) {
                order.stage++
                order.times[order.stage] =
                    SimpleDateFormat("d MMM, HH.mm", Locale("id", "ID")).format(Date())
                // TODO: save the new status (and the note) to your database / API
                toast("Status diubah ke ${PesananData.stages[order.stage]}")
                etNote.text.clear()
                render()
            }
        }

        findViewById<Button>(R.id.btnHistory).setOnClickListener {
            toast("Riwayat perubahan belum dibuat")
        }

        render()
    }

    private fun render() {
        val stage = order.stage
        val stages = PesananData.stages

        findViewById<TextView>(R.id.tvTitle).text = "${order.code} \u00b7 ${order.name}"
        findViewById<TextView>(R.id.tvSub).text =
            "${order.customer} \u00b7 ${order.qty} pcs \u00b7 ${order.value}"
        findViewById<TextView>(R.id.tvBadge).text = stages[stage]
        findViewById<TextView>(R.id.tvProgress).text = "${if (stage == 3) 4 else stage + 1} dari 4"

        val purple = ContextCompat.getColor(this, R.color.sd_purple)
        val dark = ContextCompat.getColor(this, R.color.sd_text)
        val muted = ContextCompat.getColor(this, R.color.sd_muted)
        val faded = Color.parseColor("#94A3B8")
        val lineGray = ContextCompat.getColor(this, R.color.sd_border)

        for (i in 0..3) {
            val circle = findViewById<TextView>(circleIds[i])
            val title = findViewById<TextView>(titleIds[i])
            val sub = findViewById<TextView>(subIds[i])
            title.text = stages[i]

            when {
                i < stage || stage == 3 -> { // finished
                    circle.setBackgroundResource(R.drawable.bg_step_done)
                    circle.text = "\u2713"
                    circle.setTextColor(Color.WHITE)
                    title.setTextColor(dark)
                    sub.setTextColor(muted)
                    sub.text = doneText[i].format(order.times[i])
                }
                i == stage -> { // current
                    circle.setBackgroundResource(R.drawable.bg_step_current)
                    circle.text = ""
                    title.setTextColor(purple)
                    sub.setTextColor(muted)
                    sub.text = currentText[i].format(order.times[i])
                }
                else -> { // not reached yet
                    circle.setBackgroundResource(R.drawable.bg_step_todo)
                    circle.text = (i + 1).toString()
                    circle.setTextColor(faded)
                    title.setTextColor(faded)
                    sub.setTextColor(faded)
                    sub.text = "Menunggu tahap sebelumnya"
                }
            }
        }

        // Connector lines: purple up to the current step, grey after it
        for (i in 0..2) {
            findViewById<View>(lineIds[i]).setBackgroundColor(if (i + 1 <= stage) purple else lineGray)
        }

        // Main button: next stage, hidden when the order is already finished
        if (stage < 3) {
            btnNext.visibility = View.VISIBLE
            btnNext.text = "Lanjut ke Tahap \u201c${stages[stage + 1]}\u201d"
        } else {
            btnNext.visibility = View.GONE
        }
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
