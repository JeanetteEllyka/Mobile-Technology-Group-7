
package com.example.mts_lec_project

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.DateFormat

class StokUpdateActivity : AppCompatActivity() {
    private var quantity = 10L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val id = intent.getStringExtra("itemId")
        if (id.isNullOrBlank()) {
            finish()
            return
        }

        setContentView(R.layout.activity_stok_update)

        val repo = StokDigiRepository(this)

        val add = findViewById<Button>(R.id.btnAdd).apply {
            isEnabled = false
        }

        val reduce = findViewById<Button>(R.id.btnReduce).apply {
            isEnabled = false
        }

        val note = findViewById<EditText>(R.id.etNote)
        val amount = findViewById<TextView>(R.id.tvAmount)
        val history = findViewById<LinearLayout>(R.id.stockMovementList)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<View>(R.id.btnMinus).setOnClickListener {
            quantity = (quantity - 1).coerceAtLeast(1)
            amount.text = quantity.toString()
        }

        findViewById<View>(R.id.btnPlus).setOnClickListener {
            quantity += 1
            amount.text = quantity.toString()
        }

        mapOf(
            R.id.chip10 to 10L,
            R.id.chip25 to 25L,
            R.id.chip50 to 50L,
            R.id.chip100 to 100L
        ).forEach { (viewId, value) ->
            findViewById<View>(viewId).setOnClickListener {
                quantity = value
                amount.text = quantity.toString()
            }
        }

        add.setOnClickListener {
            submit(repo, id, "in", add, note)
        }

        reduce.setOnClickListener {
            submit(repo, id, "out", reduce, note)
        }

        repo.document("items", id, this) { item ->
            val name = item.getString("name").orEmpty()
            val unit = item.getString("unit").orEmpty()
            val stock = item.getLong("stock") ?: 0L
            val minimum = item.getLong("minimum") ?: 0L

            findViewById<TextView>(R.id.tvHeaderSub).text = name
            findViewById<TextView>(R.id.tvName).text = name
            findViewById<TextView>(R.id.tvAvatar).text =
                name.take(2).uppercase()

            findViewById<TextView>(R.id.tvInfo).text =
                "${item.getString("location").orEmpty()} · min. $minimum $unit"

            findViewById<TextView>(R.id.tvStock).text = stock.toString()
            findViewById<TextView>(R.id.tvUnitLong).text = unit
            findViewById<TextView>(R.id.tvUnitShort).text = unit

            findViewById<View>(R.id.tvLowBadge).visibility =
                if (stock <= minimum) View.VISIBLE else View.GONE

            add.isEnabled = true
            reduce.isEnabled = true
        }

        history.removeAllViews()

        repo.listen("movements", this) { movements ->
            history.removeAllViews()

            val relevant = movements
                .filter { it.getString("itemId") == id }
                .sortedByDescending {
                    it.getTimestamp("createdAt")
                }
                .take(10)

            if (relevant.isEmpty()) {
                card(history, "Belum ada pergerakan stok")
            }

            for (movement in relevant) {
                val delta = movement.getLong("change") ?: 0L
                val sign = if (delta > 0L) "+" else ""

                val title =
                    "$sign$delta ${movement.getString("unit").orEmpty()} · Sisa ${movement.getLong("balance")}"

                val date = movement.getTimestamp("createdAt")?.toDate()?.let {
                    DateFormat.getDateTimeInstance().format(it)
                }.orEmpty()

                card(
                    history,
                    title,
                    listOf(
                        date,
                        movement.getString("note").orEmpty()
                    ).filter { it.isNotBlank() }
                        .joinToString(" · ")
                )
            }
        }
    }

    private fun submit(
        repo: StokDigiRepository,
        id: String,
        direction: String,
        button: Button,
        note: EditText
    ) {
        repo.submit(
            this,
            "adjustStock",
            mapOf(
                "itemId" to id,
                "direction" to direction,
                "quantity" to quantity,
                "note" to note.text.toString()
            ),
            button
        ) {
            note.text.clear()
        }
    }
}
