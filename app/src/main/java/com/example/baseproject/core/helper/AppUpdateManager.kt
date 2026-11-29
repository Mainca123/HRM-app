package com.example.baseproject.core.helper

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.baseproject.BuildConfig
import com.example.baseproject.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteVersionInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String
)

object AppUpdateManager {

    private const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/Mainca123/HRM-app/main/version.json"

    @Volatile
    var latestCachedInfo: RemoteVersionInfo? = null
        private set

    fun hasCachedUpdate(): Boolean {
        val info = latestCachedInfo ?: return false
        return info.versionCode > BuildConfig.VERSION_CODE
    }

    suspend fun fetchLatestVersion(): RemoteVersionInfo? = withContext(Dispatchers.IO) {
        try {
            val url = URL("$VERSION_JSON_URL?t=${System.currentTimeMillis()}")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                conn.disconnect()
                return@withContext null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val info = RemoteVersionInfo(
                versionCode = json.optInt("versionCode", 0),
                versionName = json.optString("versionName", ""),
                apkUrl = json.optString("apkUrl", ""),
                releaseNotes = json.optString("releaseNotes", "")
            )
            if (info.versionCode > 0 && info.apkUrl.isNotBlank()) {
                latestCachedInfo = info
                info
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun showUpdateDialog(
        activity: Activity,
        info: RemoteVersionInfo,
        onStartDownload: (RemoteVersionInfo) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        val notes = if (info.releaseNotes.isNotBlank()) "\n\nNội dung mới:\n${info.releaseNotes}" else ""
        ModernDialogHelper.showConfirm(
            context = activity,
            title = "Đã có bản cập nhật v${info.versionName}",
            message = "Phiên bản hiện tại: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})\nPhiên bản mới: v${info.versionName} (build ${info.versionCode})$notes",
            positiveText = "Cập nhật ngay",
            negativeText = "Để sau",
            tone = DialogTone.PRIMARY,
            iconRes = R.drawable.ic_checked,
            onPositive = { onStartDownload(info) }
        )
    }

    suspend fun downloadAndInstall(activity: Activity, info: RemoteVersionInfo) {
        if (activity.isFinishing || activity.isDestroyed) return

        // On Android 8+, check "Install unknown apps" permission first
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            withContext(Dispatchers.Main) {
                ModernDialogHelper.showConfirm(
                    context = activity,
                    title = "Cấp quyền cài đặt cập nhật",
                    message = "Vui lòng bật 'Cho phép từ nguồn này' cho ứng dụng HRM Attendance rồi quay lại bấm Cập nhật.",
                    positiveText = "Mở Cài đặt",
                    negativeText = "Hủy",
                    tone = DialogTone.PRIMARY,
                    iconRes = R.drawable.ic_checked,
                    onPositive = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${activity.packageName}")
                        )
                        activity.startActivity(intent)
                    }
                )
            }
            return
        }

        var progressDialog: AlertDialog? = null
        var progressBar: ProgressBar? = null
        var tvStatus: TextView? = null

        withContext(Dispatchers.Main) {
            val container = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(60, 44, 60, 44)
            }
            tvStatus = TextView(activity).apply {
                text = "Đang tải bản cập nhật v${info.versionName}... 0%"
                textSize = 14f
                setTextColor(0xFF0F172A.toInt())
            }
            progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = 0
                isIndeterminate = false
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 28 }
                layoutParams = lp
            }
            container.addView(tvStatus)
            container.addView(progressBar)

            progressDialog = AlertDialog.Builder(activity)
                .setTitle("Cập nhật ứng dụng")
                .setView(container)
                .setCancelable(false)
                .create()
            progressDialog?.show()
        }

        val downloadedFile = withContext(Dispatchers.IO) {
            try {
                val downloadDir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: activity.cacheDir
                val targetFile = File(downloadDir, "hrm_update.apk")
                if (targetFile.exists()) targetFile.delete()

                val url = URL("${info.apkUrl}?t=${System.currentTimeMillis()}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    conn.disconnect()
                    return@withContext null
                }

                val totalBytes = conn.contentLengthLong
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                var lastPct = -1

                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) {
                                        progressBar?.progress = pct
                                        tvStatus?.text = "Đang tải bản cập nhật v${info.versionName}... $pct%"
                                    }
                                }
                            }
                        }
                    }
                }
                conn.disconnect()
                targetFile
            } catch (_: Exception) {
                null
            }
        }

        withContext(Dispatchers.Main) {
            progressDialog?.dismiss()
            if (downloadedFile == null || !downloadedFile.exists()) {
                Toast.makeText(
                    activity,
                    "Tải bản cập nhật thất bại. Vui lòng kiểm tra kết nối mạng và thử lại.",
                    Toast.LENGTH_LONG
                ).show()
                return@withContext
            }
            installApk(activity, downloadedFile)
        }
    }

    private fun installApk(context: Context, apkFile: File) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Không thể mở trình cài đặt: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
