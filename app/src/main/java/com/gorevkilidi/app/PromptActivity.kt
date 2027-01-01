package com.gorevkilidi.app

import android.net.VpnService
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class PromptActivity : AppCompatActivity() {

    private lateinit var taskContainer: LinearLayout
    private lateinit var tvVpnWarning: TextView
    private lateinit var tvSubtitle: TextView

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startBlockerAndClose()
        } else {
            Toast.makeText(
                this,
                "İnterneti kesebilmek için VPN iznini onaylaman gerekiyor.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_prompt)

        UnlockMonitorService.clearAlertNotification(this)

        taskContainer = findViewById(R.id.promptTaskContainer)
        tvVpnWarning = findViewById(R.id.tvPromptVpnWarning)
        tvSubtitle = findViewById(R.id.tvPromptSubtitle)

        val btnYes = findViewById<Button>(R.id.btnPromptYes)
        val btnNo = findViewById<Button>(R.id.btnPromptNo)

        btnYes.setOnClickListener {
            TaskStorage.markTodayCompleted(this)
            InternetBlockerVpn.stop(this)
            UnlockMonitorService.clearAlertNotification(this)
            UnlockMonitorService.start(this)
            Toast.makeText(
                this,
                "Maşallah! Bugünün görevleri tamamlandı, internet açıldı.",
                Toast.LENGTH_LONG
            ).show()
            finishAndRemoveTask()
        }

        btnNo.setOnClickListener {
            val prepareIntent = VpnService.prepare(this)
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                startBlockerAndClose()
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(
                    this@PromptActivity,
                    "Devam etmek için Evet veya Hayır butonlarından birini seç.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        })
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
        if (TaskStorage.isTodayCompleted(this)) {
            InternetBlockerVpn.stop(this)
            finishAndRemoveTask()
            return
        }
        renderTasks()
        updateBanner()
    }

    override fun onPause() {
        isVisible = false
        super.onPause()
    }

    override fun onDestroy() {
        isVisible = false
        super.onDestroy()
    }

    private fun startBlockerAndClose() {
        TaskStorage.recordPromptDismiss(this)
        InternetBlockerVpn.start(this)
        Toast.makeText(
            this,
            "İnternet kesildi. Görevlerini bitirip Evet dediğinde tekrar açılacak.",
            Toast.LENGTH_LONG
        ).show()
        finishAndRemoveTask()
    }

    private fun updateBanner() {
        val vpnActive = TaskStorage.isVpnActive(this)
        val tasks = TaskStorage.getTasks(this)
        tvSubtitle.text = if (tasks.isEmpty()) {
            "Günlük görevlerini tamamladın mı?"
        } else {
            "Bugünlük ${tasks.size} görevini tamamladın mı?"
        }

        if (vpnActive) {
            tvVpnWarning.visibility = View.VISIBLE
            tvVpnWarning.text = "İnternet engeli şu anda aktif (Wi-Fi ve mobil veri kapalı)."
        } else {
            tvVpnWarning.visibility = View.VISIBLE
            tvVpnWarning.text = "Henüz tamamlandı işaretlenmedi. Hayır dersen internet kesilecek."
        }
    }

    private fun renderTasks() {
        taskContainer.removeAllViews()
        val tasks = TaskStorage.getTasks(this)
        val checkedIds = TaskStorage.getCheckedTaskIdsToday(this)
        val inflater = LayoutInflater.from(this)

        if (tasks.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Kayıtlı görev bulunamadı. Ana uygulamadan görev ekleyebilirsin."
                textSize = 14f
                setTextColor(getColor(R.color.text_secondary))
                setPadding(16, 16, 16, 16)
            }
            taskContainer.addView(empty)
            return
        }

        for (task in tasks) {
            val row = inflater.inflate(R.layout.item_task_prompt, taskContainer, false)
            val cb = row.findViewById<CheckBox>(R.id.cbPromptTask)
            val tvDetail = row.findViewById<TextView>(R.id.tvPromptTaskDetail)

            cb.text = task.title
            cb.isChecked = checkedIds.contains(task.id)
            cb.setOnCheckedChangeListener { _, isChecked ->
                TaskStorage.setTaskCheckedToday(this, task.id, isChecked)
            }

            if (task.detail.isNotBlank()) {
                tvDetail.visibility = View.VISIBLE
                tvDetail.text = task.detail
            } else {
                tvDetail.visibility = View.GONE
            }

            taskContainer.addView(row)
        }
    }

    companion object {
        @Volatile
        var isVisible: Boolean = false
    }
}
