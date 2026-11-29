package com.example.baseproject.presentation.attendance.history

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.baseproject.data.remote.dto.attendance.TimeInTimeOutDto
import com.example.baseproject.databinding.ItemAttendanceHistoryBinding
import java.text.SimpleDateFormat
import java.util.Locale

class AttendanceHistoryAdapter(
    private var items: List<TimeInTimeOutDto> = emptyList()
) : RecyclerView.Adapter<AttendanceHistoryAdapter.ViewHolder>() {

    private val inputDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val dayOfWeekFormat = SimpleDateFormat("EEEE", Locale("vi", "VN"))
    private val dayMonthFormat = SimpleDateFormat("dd/MM", Locale.getDefault())

    fun submitList(newItems: List<TimeInTimeOutDto>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAttendanceHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    private fun formatTime(timeStr: String?): String {
        if (timeStr.isNullOrBlank()) return "--:--"
        return try {
            val t = if (timeStr.contains("T")) timeStr.substringAfter("T") else if (timeStr.contains(" ")) timeStr.substringAfter(" ") else timeStr
            t.take(5)
        } catch (_: Exception) {
            "--:--"
        }
    }

    private fun formatDuration(minutes: Int): String {
        if (minutes < 60) return "${minutes}p"
        val h = minutes / 60
        val m = minutes % 60
        return if (m == 0) "${h}g" else "${h}g ${m}p"
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(private val binding: ItemAttendanceHistoryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TimeInTimeOutDto) {
            // Parse day of week and day/month
            try {
                val parsedDate = inputDateFormat.parse(item.workingDay.take(10))
                if (parsedDate != null) {
                    val dow = dayOfWeekFormat.format(parsedDate)
                        .replace("Thứ Hai", "Thứ 2")
                        .replace("Thứ Ba", "Thứ 3")
                        .replace("Thứ Tư", "Thứ 4")
                        .replace("Thứ Năm", "Thứ 5")
                        .replace("Thứ Sáu", "Thứ 6")
                        .replace("Thứ Bảy", "Thứ 7")
                        .replace("Chủ Nhật", "CN")
                    binding.tvDayOfWeek.text = dow
                    binding.tvDayAndMonth.text = dayMonthFormat.format(parsedDate)
                } else {
                    binding.tvDayOfWeek.text = "Thứ 2"
                    binding.tvDayAndMonth.text = item.workingDay.takeLast(5)
                }
            } catch (e: Exception) {
                binding.tvDayOfWeek.text = "Thứ 2"
                binding.tvDayAndMonth.text = item.workingDay.takeLast(5)
            }

            // Time in -> Time out
            val inStr = formatTime(item.timeIn)
            val outStr = formatTime(item.timeOut)
            binding.tvTimeInOut.text = "$inStr → $outStr"

            val shift = item.shiftName?.ifBlank { null } ?: "Ca HC"
            binding.tvShiftName.text = shift

            val hours = item.workingHours ?: 0.0
            val late = item.lateMinutes ?: 0
            val early = item.earlyMinutes ?: 0

            val todayStr = inputDateFormat.format(java.util.Date())
            val isToday = item.workingDay.take(10) == todayStr

            // Always show both late check-in and early check-out details when present
            val detailParts = mutableListOf<String>()
            if (late > 0) detailParts.add("Vào muộn ${formatDuration(late)}")
            if (early > 0) detailParts.add("Ra sớm ${formatDuration(early)}")
            if (detailParts.isNotEmpty()) {
                binding.tvLateEarlyDetail.visibility = View.VISIBLE
                binding.tvLateEarlyDetail.text = detailParts.joinToString(" · ")
                binding.tvLateEarlyDetail.setTextColor(
                    if (late > 0 && early > 0) 0xFFDC2626.toInt() else 0xFFD97706.toInt()
                )
            } else {
                binding.tvLateEarlyDetail.visibility = View.GONE
            }

            when {
                !item.timeIn.isNullOrBlank() && item.timeOut.isNullOrBlank() -> {
                    if (isToday) {
                        // Đang làm
                        binding.tvStatusBadge.text = if (late > 0) "Muộn ${formatDuration(late)}" else "Đang làm"
                        binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(
                            if (late > 0) 0xFFFEF3C7.toInt() else 0xFFEFF6FF.toInt()
                        )
                        binding.tvStatusBadge.setTextColor(
                            if (late > 0) 0xFFD97706.toInt() else 0xFF2563EB.toInt()
                        )
                        binding.tvWorkingHours.text = "Hôm nay"
                    } else {
                        // Quên tan ca từ ngày trước
                        binding.tvStatusBadge.text = "Thiếu giờ ra"
                        binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(0xFFFEE2E2.toInt())
                        binding.tvStatusBadge.setTextColor(0xFFDC2626.toInt())
                        binding.tvWorkingHours.text = "0h"
                    }
                }
                item.timeIn.isNullOrBlank() && item.timeOut.isNullOrBlank() -> {
                    // Vắng mặt
                    binding.tvStatusBadge.text = "Vắng mặt"
                    binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(0xFFFEE2E2.toInt())
                    binding.tvStatusBadge.setTextColor(0xFFDC2626.toInt())
                    binding.tvWorkingHours.text = "0h"
                    binding.tvShiftName.text = "Không có dữ liệu quẹt thẻ"
                }
                late > 0 && early > 0 -> {
                    binding.tvStatusBadge.text = "Muộn & Sớm"
                    binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(0xFFFEE2E2.toInt())
                    binding.tvStatusBadge.setTextColor(0xFFDC2626.toInt())
                    binding.tvWorkingHours.text = String.format(Locale.US, "%.1fh", hours)
                }
                late > 0 -> {
                    binding.tvStatusBadge.text = "Muộn ${formatDuration(late)}"
                    binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(0xFFFEF3C7.toInt())
                    binding.tvStatusBadge.setTextColor(0xFFD97706.toInt())
                    binding.tvWorkingHours.text = String.format(Locale.US, "%.1fh", hours)
                }
                early > 0 -> {
                    binding.tvStatusBadge.text = "Sớm ${formatDuration(early)}"
                    binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(0xFFFEF3C7.toInt())
                    binding.tvStatusBadge.setTextColor(0xFFD97706.toInt())
                    binding.tvWorkingHours.text = String.format(Locale.US, "%.1fh", hours)
                }
                else -> {
                    binding.tvStatusBadge.text = "Đúng giờ"
                    binding.tvStatusBadge.backgroundTintList = ColorStateList.valueOf(0xFFDCFCE7.toInt())
                    binding.tvStatusBadge.setTextColor(0xFF16A34A.toInt())
                    binding.tvWorkingHours.text = String.format(Locale.US, "%.1fh", hours)
                }
            }
        }
    }
}
