package com.example.baseproject.presentation.requests.form

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.example.baseproject.R
import com.example.baseproject.core.base.BaseActivity
import com.example.baseproject.data.repository.AttendanceRepository
import com.example.baseproject.databinding.ActivityCreateExplanationBinding
import com.example.baseproject.core.helper.DialogTone
import com.example.baseproject.core.helper.ModernDatePickerHelper
import com.example.baseproject.core.helper.ModernDialogHelper
import com.example.baseproject.core.common.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class CreateExplanationActivity : BaseActivity<ActivityCreateExplanationBinding>() {

    @Inject
    lateinit var attendanceRepository: AttendanceRepository

    private val calendar = Calendar.getInstance()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun provideViewBinding(): ActivityCreateExplanationBinding =
        ActivityCreateExplanationBinding.inflate(layoutInflater)

    override fun initViews() {
        super.initViews()
        applySystemBarInsets(viewBinding.root)

        viewBinding.etWorkingDay.setText(dateFormat.format(calendar.time))
        initListeners()
    }

    private fun initListeners() {
        viewBinding.btnBack.setOnClickListener { finish() }

        viewBinding.etWorkingDay.setOnClickListener {
            ModernDatePickerHelper.showDatePicker(
                fragmentManager = supportFragmentManager,
                title = "Chọn ngày cần giải trình",
                initialCalendar = calendar,
                tag = "EXPLAIN_WORK_DATE"
            ) { year, month, day ->
                calendar.set(year, month, day)
                viewBinding.etWorkingDay.setText(dateFormat.format(calendar.time))
            }
        }

        viewBinding.btnSubmit.setOnClickListener {
            confirmAndSubmitExplanation()
        }
    }

    private fun confirmAndSubmitExplanation() {
        val workingDay = viewBinding.etWorkingDay.text.toString().trim()
        val reason = viewBinding.etReason.text.toString().trim()
        if (reason.isEmpty()) {
            showToast("Vui lòng nhập lý do giải trình chi tiết")
            return
        }
        val typeLabel = when (viewBinding.rgExplanationType.checkedRadioButtonId) {
            R.id.rbEarly -> "Về sớm"
            R.id.rbForgot -> "Quên quẹt thẻ"
            else -> "Đi muộn"
        }
        ModernDialogHelper.showConfirm(
            context = this,
            title = "Xác nhận gửi giải trình",
            message = "Bạn có chắc chắn muốn gửi đơn giải trình ($typeLabel) cho ngày $workingDay không?",
            positiveText = getString(R.string.confirm),
            negativeText = getString(R.string.cancel),
            tone = DialogTone.PRIMARY,
            iconRes = R.drawable.ic_checked,
            onPositive = { submitExplanation() }
        )
    }

    private fun submitExplanation() {
        val workingDay = viewBinding.etWorkingDay.text.toString().trim()
        val reason = viewBinding.etReason.text.toString().trim()

        if (reason.isEmpty()) {
            showToast("Vui lòng nhập lý do giải trình chi tiết")
            return
        }

        val checkedId = viewBinding.rgExplanationType.checkedRadioButtonId
        val isEarly = (checkedId == R.id.rbEarly)
        val isForgot = (checkedId == R.id.rbForgot)
        val finalReason = if (isForgot) "[Quên quẹt thẻ] $reason" else reason
        val parsedMinutes = viewBinding.etMinutes.text.toString().trim().toIntOrNull()
        if (parsedMinutes == null || parsedMinutes < 1 || parsedMinutes > 480) {
            showToast("Số phút giải trình phải từ 1 đến 480 phút")
            return
        }
        val minutes = parsedMinutes

        viewBinding.btnSubmit.isEnabled = false
        viewBinding.btnSubmit.text = "ĐANG GỬI..."

        lifecycleScope.launch {
            when (val res = attendanceRepository.explainLateEarly(fromDate = workingDay, reason = finalReason, isEarly = isEarly, minutes = minutes)) {
                is Resource.Success -> {
                    Toast.makeText(this@CreateExplanationActivity, "Gửi đơn giải trình thành công!", Toast.LENGTH_LONG).show()
                    finish()
                }
                is Resource.Error -> {
                    viewBinding.btnSubmit.isEnabled = true
                    viewBinding.btnSubmit.text = "GỬI GIẢI TRÌNH"
                    showToast(res.message ?: "Gửi giải trình thất bại")
                }
                is Resource.Loading -> {}
            }
        }
    }
}
