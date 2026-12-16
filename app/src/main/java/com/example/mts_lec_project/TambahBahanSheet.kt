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
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class TambahBahanSheet : BottomSheetDialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.sheet_tambah_bahan, container, false)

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

        val etName = view.findViewById<EditText>(R.id.etName)
        val etAmount = view.findViewById<EditText>(R.id.etAmount)
        val etUnit = view.findViewById<EditText>(R.id.etUnit)
        val etMin = view.findViewById<EditText>(R.id.etMin)
        val etLocation = view.findViewById<EditText>(R.id.etLocation)

        view.findViewById<Button>(R.id.btnSave).setOnClickListener {
            val name = etName.text.toString().trim()
            val amount = etAmount.text.toString().trim()
            val unit = etUnit.text.toString().trim()
            val min = etMin.text.toString().trim()
            val location = etLocation.text.toString().trim()

            if (name.isEmpty() || amount.isEmpty() || unit.isEmpty() || min.isEmpty()) {
                Toast.makeText(
                    requireContext(),
                    "Nama, jumlah, satuan, dan stok minimum wajib diisi",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                // TODO: save the new material (database / API) here
                Toast.makeText(requireContext(), "Bahan \"$name\" disimpan", Toast.LENGTH_SHORT).show()
                dismiss()
            }
        }
    }
}
