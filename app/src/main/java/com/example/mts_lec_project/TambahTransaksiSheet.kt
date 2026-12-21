package com.example.mts_lec_project

import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import java.util.Locale

class TambahTransaksiSheet : BottomSheetDialogFragment() {

    private val expenseCategories = listOf("Pembelian Bahan", "Operasional", "Gaji", "Lainnya")
    private val incomeCategories = listOf("Penjualan Produk", "DP Pesanan", "Pelunasan", "Lainnya")

    private var isExpense = true
    private var category = expenseCategories[0]

    private lateinit var tabOut: TextView
    private lateinit var tabIn: TextView
    private lateinit var llCategories: LinearLayout
    private lateinit var etAmount: EditText
    private lateinit var etNote: EditText

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.sheet_tambah_transaksi, container, false)

    override fun onStart() {
        super.onStart()
        // Let our own rounded background (bg_sheet) show, open fully, and resize for the keyboard
        val sheet = dialog?.findViewById<FrameLayout>(
            com.google.android.material.R.id.design_bottom_sheet
        )
        sheet?.setBackgroundColor(Color.TRANSPARENT)
        sheet?.let {
            val behavior = BottomSheetBehavior.from(it)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tabOut = view.findViewById(R.id.tabOut)
        tabIn = view.findViewById(R.id.tabIn)
        llCategories = view.findViewById(R.id.llCategories)
        etAmount = view.findViewById(R.id.etAmount)
        etNote = view.findViewById(R.id.etNote)

        tabOut.setOnClickListener { setType(true) }
        tabIn.setOnClickListener { setType(false) }

        // Show the amount as "Rp 1.250.000" while typing
        etAmount.addTextChangedListener(object : TextWatcher {
            private var editing = false
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (editing) return
                editing = true
                val digits = s.toString().filter { it.isDigit() }.take(12)
                if (digits.isEmpty()) {
                    etAmount.setText("")
                } else {
                    val formatted = "Rp " + String.format(Locale("id", "ID"), "%,d", digits.toLong())
                    etAmount.setText(formatted)
                    etAmount.setSelection(formatted.length)
                }
                editing = false
            }
        })

        view.findViewById<Button>(R.id.btnSave).setOnClickListener {
            val amount = etAmount.text.toString().filter { it.isDigit() }.toLongOrNull() ?: 0L
            if (amount <= 0L) {
                toast("Nominal wajib diisi")
            } else {
                val button = view.findViewById<Button>(R.id.btnSave)
                StokDigiRepository(requireContext()).submit(
                    requireActivity(), "manualTransaction",
                    mapOf("direction" to if (isExpense) "out" else "in", "category" to category,
                        "amount" to amount, "note" to etNote.text.toString().trim()), button
                ) { dismiss() }
            }
        }

        render()
    }

    private fun setType(expense: Boolean) {
        if (isExpense == expense) return
        isExpense = expense
        category = currentCategories()[0] // reset the category when the type changes
        render()
    }

    private fun currentCategories() = if (isExpense) expenseCategories else incomeCategories

    private fun render() {
        // Toggle
        val dark = ContextCompat.getColor(requireContext(), R.color.sd_text)
        val muted = ContextCompat.getColor(requireContext(), R.color.sd_muted)
        if (isExpense) {
            tabOut.setBackgroundResource(R.drawable.bg_segment_selected)
            tabOut.setTextColor(dark)
            tabIn.setBackgroundColor(Color.TRANSPARENT)
            tabIn.setTextColor(muted)
        } else {
            tabIn.setBackgroundResource(R.drawable.bg_segment_selected)
            tabIn.setTextColor(dark)
            tabOut.setBackgroundColor(Color.TRANSPARENT)
            tabOut.setTextColor(muted)
        }

        etNote.hint = if (isExpense) "cth. Belanja kain dari Sinar Jaya"
        else "cth. DP pesanan dari Toko Berkah"

        // Category chips
        llCategories.removeAllViews()
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        currentCategories().forEach { name ->
            val selected = name == category
            val chip = TextView(requireContext()).apply {
                text = name
                textSize = 11f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setBackgroundResource(
                    if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_outline
                )
                setTextColor(if (selected) Color.WHITE else muted)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).also { it.marginEnd = dp(8) }
                setOnClickListener {
                    category = name
                    render()
                }
            }
            llCategories.addView(chip)
        }
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
}
