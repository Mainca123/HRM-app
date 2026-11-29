package com.example.baseproject.core.helper

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.FragmentManager
import com.example.baseproject.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.MaterialDatePicker
import java.util.Calendar
import java.util.TimeZone

object ModernDatePickerHelper {

    /**
     * Rounded Material 3 Date Picker (replaces boxy legacy DatePickerDialog).
     * Safely converts local Calendar Y/M/D <-> MaterialDatePicker UTC millis.
     */
    fun showDatePicker(
        fragmentManager: FragmentManager,
        title: String,
        initialCalendar: Calendar,
        tag: String = "HRM_MODERN_DATE_PICKER",
        onSelected: (year: Int, month: Int, dayOfMonth: Int) -> Unit
    ) {
        if (fragmentManager.findFragmentByTag(tag) != null) return

        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                initialCalendar.get(Calendar.YEAR),
                initialCalendar.get(Calendar.MONTH),
                initialCalendar.get(Calendar.DAY_OF_MONTH)
            )
        }

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(title)
            .setSelection(utcCal.timeInMillis)
            .setTheme(R.style.ThemeOverlay_HRM_DatePicker)
            .build()

        picker.addOnPositiveButtonClickListener { utcMillis ->
            val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = utcMillis
            }
            onSelected(
                picked.get(Calendar.YEAR),
                picked.get(Calendar.MONTH),
                picked.get(Calendar.DAY_OF_MONTH)
            )
        }

        picker.show(fragmentManager, tag)
    }

    /**
     * Modern rounded 3x4 Grid Month & Year Picker dialog (replaces boxy NumberPicker).
     */
    fun showMonthYearPicker(
        context: Context,
        initialMonth: Int,
        initialYear: Int,
        onSelected: (month: Int, year: Int) -> Unit
    ) {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_month_year_picker, null)
        val dialog = AlertDialog.Builder(context)
            .setView(view)
            .create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val tvYear = view.findViewById<TextView>(R.id.tvSelectedYear)
        val btnPrevYear = view.findViewById<ImageView>(R.id.btnPrevYear)
        val btnNextYear = view.findViewById<ImageView>(R.id.btnNextYear)
        val btnThisMonth = view.findViewById<TextView>(R.id.btnThisMonth)
        val gridMonths = view.findViewById<GridLayout>(R.id.gridMonths)
        val btnCancel = view.findViewById<MaterialButton>(R.id.btnCancelMonthPicker)
        val btnConfirm = view.findViewById<MaterialButton>(R.id.btnConfirmMonthPicker)

        var chosenMonth = initialMonth.coerceIn(1, 12)
        var chosenYear = initialYear.coerceIn(2020, 2035)
        val density = context.resources.displayMetrics.density
        val monthCells = mutableListOf<TextView>()

        fun makeCellBg(selected: Boolean): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * density
                if (selected) {
                    setColor(0xFF1E40AF.toInt())
                } else {
                    setColor(0xFFF8FAFC.toInt())
                    setStroke((1 * density).toInt(), 0xFFE2E8F0.toInt())
                }
            }
        }

        fun refreshGrid() {
            tvYear.text = chosenYear.toString()
            monthCells.forEachIndexed { idx, tv ->
                val isSelected = (idx + 1) == chosenMonth
                tv.background = makeCellBg(isSelected)
                tv.setTextColor(if (isSelected) Color.WHITE else 0xFF334155.toInt())
            }
        }

        val cellMargin = (4 * density).toInt()
        val cellHeight = (44 * density).toInt()
        for (m in 1..12) {
            val tv = TextView(context).apply {
                text = "Thg $m"
                textSize = 13.5f
                gravity = Gravity.CENTER
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                isClickable = true
                isFocusable = true
                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = cellHeight
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
                }
                layoutParams = params
                setOnClickListener {
                    chosenMonth = m
                    refreshGrid()
                }
            }
            monthCells.add(tv)
            gridMonths.addView(tv)
        }

        refreshGrid()

        btnPrevYear.setOnClickListener {
            if (chosenYear > 2020) {
                chosenYear--
                refreshGrid()
            }
        }

        btnNextYear.setOnClickListener {
            if (chosenYear < 2035) {
                chosenYear++
                refreshGrid()
            }
        }

        btnThisMonth.setOnClickListener {
            val now = Calendar.getInstance()
            chosenMonth = now.get(Calendar.MONTH) + 1
            chosenYear = now.get(Calendar.YEAR)
            refreshGrid()
        }

        btnCancel.setOnClickListener { dialog.dismiss() }
        btnConfirm.setOnClickListener {
            dialog.dismiss()
            onSelected(chosenMonth, chosenYear)
        }

        dialog.show()
    }
}
