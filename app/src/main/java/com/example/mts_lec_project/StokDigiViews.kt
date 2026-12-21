package com.example.mts_lec_project

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.time.LocalDate

internal fun Activity.openScreen(target: Class<out Activity>, id: String? = null) {
    startActivity(Intent(this, target).apply { id?.let { putExtra("id", it) } })
}

internal fun Activity.card(parent: LinearLayout, title: String, subtitle: String = "", onClick: (() -> Unit)? = null) {
    val density = resources.displayMetrics.density
    val padding = (14 * density).toInt()
    parent.addView(LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(padding, padding, padding, padding)
        setBackgroundResource(R.drawable.bg_card)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = padding / 2 }
        addView(TextView(context).apply {
            text = title
            textSize = 14f
            setTextColor(ContextCompat.getColor(context, R.color.sd_text))
            setTypeface(typeface, Typeface.BOLD)
        })
        if (subtitle.isNotEmpty()) addView(TextView(context).apply {
            text = subtitle
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.sd_muted))
        })
        if (onClick != null) setOnClickListener { onClick() }
    })
}

internal fun Activity.formField(parent: LinearLayout, label: String, input: Int): EditText {
    val density = resources.displayMetrics.density
    val padding = (12 * density).toInt()
    val field = EditText(this).apply {
        hint = label
        inputType = input
        textSize = 14f
        setSingleLine()
        setPadding(padding, padding, padding, padding)
        setBackgroundResource(R.drawable.bg_input)
    }
    parent.addView(field, LinearLayout.LayoutParams(-1, -2).apply { topMargin = padding })
    return field
}

internal fun Activity.actionButton(parent: LinearLayout, label: String): Button {
    val button = Button(this).apply {
        text = label
        isAllCaps = false
        backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.sd_purple))
    }
    parent.addView(button, LinearLayout.LayoutParams(-1, -2))
    return button
}

internal fun Activity.pickDate(field: EditText) {
    field.isFocusable = false
    field.setOnClickListener {
        val day = runCatching { LocalDate.parse(field.text) }.getOrElse { LocalDate.now() }
        DatePickerDialog(this, { _, year, month, date ->
            field.setText(LocalDate.of(year, month + 1, date).toString())
        }, day.year, day.monthValue - 1, day.dayOfMonth).show()
    }
}

internal fun Activity.insetNavigation() {
    val bottom = findViewById<View>(R.id.bottomNav)
    val padding = bottom.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(bottom) { view, insets ->
        view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight,
            padding + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom)
        insets
    }
}
