
package com.example.mts_lec_project

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class TambahBahanSheet : BottomSheetDialogFragment() {

    private val repository by lazy {
        StokDigiRepository(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(
            R.layout.sheet_tambah_bahan,
            container,
            false
        )
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        )

        dialog?.findViewById<FrameLayout>(
            com.google.android.material.R.id.design_bottom_sheet
        )?.let { sheet ->
            sheet.setBackgroundColor(Color.TRANSPARENT)

            BottomSheetBehavior.from(sheet).apply {
                state = BottomSheetBehavior.STATE_EXPANDED
                skipCollapsed = true
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val id = arguments?.getString(ARG_ID)
        if (savedInstanceState == null) view.requestFocus()

        val bottomPadding = view.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(view) { sheetContent, insets ->
            val navigationBar = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars()
            ).bottom

            sheetContent.updatePadding(
                bottom = maxOf(bottomPadding, navigationBar)
            )

            insets
        }

        view.findViewById<TextView>(R.id.tvSheetTitle).text =
            if (id == null) "Tambah Bahan Baku" else "Edit Bahan Baku"

        val name = view.findViewById<EditText>(R.id.etName)
        val sku = view.findViewById<EditText>(R.id.etSku)
        val stock = view.findViewById<EditText>(R.id.etAmount)
        val unit = view.findViewById<EditText>(R.id.etUnit)
        val minimum = view.findViewById<EditText>(R.id.etMin)
        val location = view.findViewById<EditText>(R.id.etLocation)
        val buyPrice = view.findViewById<EditText>(R.id.etBuyPrice)
        val sellPrice = view.findViewById<EditText>(R.id.etSellPrice)
        val details = view.findViewById<View>(R.id.materialDetails)
        val detailsButton = view.findViewById<TextView>(R.id.btnMaterialDetails)
        fun showDetails(expanded: Boolean) {
            details.isVisible = expanded
            detailsButton.text = if (expanded) "Sembunyikan SKU dan harga" else "Tambah SKU dan harga"
        }
        showDetails(savedInstanceState?.getBoolean(STATE_DETAILS_EXPANDED) ?: (id != null))
        detailsButton.setOnClickListener { showDetails(!details.isVisible) }

        val originalFields = arguments?.getBundle(ARG_FIELDS)
        originalFields?.let { fields ->
            name.setText(fields.getString("name"))
            sku.setText(fields.getString("sku"))
            unit.setText(fields.getString("unit"))
            location.setText(fields.getString("location"))

            stock.setText(fields.getLong("stock").toString())
            minimum.setText(fields.getLong("minimum").toString())
            buyPrice.setText(fields.getLong("buyPrice").toString())
            sellPrice.setText(fields.getLong("sellPrice").toString())
        }

        val button = view.findViewById<Button>(R.id.btnSave).apply {
            text = if (id == null) "Simpan Bahan" else "Simpan Perubahan"
        }

        val archive = view.findViewById<Button>(R.id.btnArchive).apply {
            visibility = if (id == null) View.GONE else View.VISIBLE
        }

        archive.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Arsipkan bahan?")
                .setMessage(
                    "Bahan tidak akan muncul di daftar stok. Riwayatnya tetap tersimpan."
                )
                .setNegativeButton("Batal", null)
                .setPositiveButton("Arsipkan") { _, _ ->
                    if (id != null) {
                        repository.submit(
                            requireActivity(),
                            "archiveItem",
                            mapOf("itemId" to id),
                            archive
                        ) {
                            dismiss()
                        }
                    }
                }
                .show()
        }

        button.setOnClickListener {
            val n = name.text.toString().trim()
            val s = sku.text.toString().trim()
            val u = unit.text.toString().trim()
            val l = location.text.toString().trim()

            val st = stock.text.toString().toLongOrNull()
            val mn = minimum.text.toString().toLongOrNull()
            val bp = buyPrice.text.toString().trim().ifEmpty { "0" }.toLongOrNull()
            val sp = sellPrice.text.toString().trim().ifEmpty { "0" }.toLongOrNull()

            if (
                n.isEmpty() ||
                u.isEmpty() ||
                l.isEmpty() ||
                st == null || st < 0 ||
                mn == null || mn < 0 ||
                bp == null || bp < 0 ||
                sp == null || sp < 0
            ) {
                Toast.makeText(
                    requireContext(),
                    "Lengkapi semua data dengan angka yang valid",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val fields = mutableMapOf<String, Any?>(
                "name" to n,
                "sku" to s,
                "unit" to u,
                "location" to l,
                "minimum" to mn,
                "stock" to st,
                "buyPrice" to bp,
                "sellPrice" to sp
            )

            if (id != null) {
                fields["itemId"] = id
                fields["expectedStock"] = originalFields?.getLong("stock")
            }

            repository.submit(
                requireActivity(),
                "saveItem",
                fields,
                button
            ) {
                dismiss()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_DETAILS_EXPANDED, view?.findViewById<View>(R.id.materialDetails)?.isVisible == true)
    }

    companion object {

        private const val ARG_ID = "itemId"
        private const val ARG_FIELDS = "fields"
        private const val STATE_DETAILS_EXPANDED = "detailsExpanded"

        fun newInstance(
            id: String,
            fields: Map<String, Any?>
        ) = TambahBahanSheet().apply {

            arguments = Bundle().apply {
                putString(ARG_ID, id)

                val bundle = Bundle()

                fields.forEach { (key, value) ->
                    when (value) {
                        is String -> bundle.putString(key, value)
                        is Number -> bundle.putLong(key, value.toLong())
                    }
                }

                putBundle(ARG_FIELDS, bundle)
            }
        }
    }
}
