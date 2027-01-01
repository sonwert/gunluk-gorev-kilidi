package com.gorevkilidi.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatusTitle: TextView
    private lateinit var tvStatusSubtitle: TextView
    private lateinit var tvVpnStateBadge: TextView
    private lateinit var tvStreak: TextView
    private lateinit var statusCardContainer: LinearLayout

    private lateinit var btnMainToggleDay: Button
    private lateinit var btnMainBlockNow: Button
    private lateinit var btnPreviewPrompt: Button
    private lateinit var btnAddTask: Button
    private lateinit var btnRestoreDefaults: Button
    private lateinit var btnPickResetHour: Button
    private lateinit var tvResetHourInfo: TextView

    private lateinit var switchMonitor: SwitchMaterial
    private lateinit var tasksContainer: LinearLayout

    private lateinit var tvPermNotif: TextView
    private lateinit var btnPermNotif: Button
    private lateinit var tvPermOverlay: TextView
    private lateinit var btnPermOverlay: Button
    private lateinit var tvPermBattery: TextView
    private lateinit var btnPermBattery: Button
    private lateinit var tvPermVpn: TextView
    private lateinit var btnPermVpn: Button

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        refreshAll()
    }

    private val vpnPrepareLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            if (pendingStartVpnAfterPermission) {
                pendingStartVpnAfterPermission = false
                InternetBlockerVpn.start(this)
                Toast.makeText(this, "İnternet engeli başlatıldı.", Toast.LENGTH_SHORT).show()
                window.decorView.postDelayed({ refreshAll() }, 600L)
            } else {
                Toast.makeText(this, "VPN izni hazır.", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingStartVpnAfterPermission = false
            Toast.makeText(this, "VPN izni verilmedi.", Toast.LENGTH_SHORT).show()
        }
        refreshAll()
    }

    private var pendingStartVpnAfterPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupClicks()

        if (TaskStorage.isMonitorEnabled(this)) {
            UnlockMonitorService.start(this)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAll()
    }

    private fun bindViews() {
        tvStatusTitle = findViewById(R.id.tvStatusTitle)
        tvStatusSubtitle = findViewById(R.id.tvStatusSubtitle)
        tvVpnStateBadge = findViewById(R.id.tvVpnStateBadge)
        tvStreak = findViewById(R.id.tvStreak)
        statusCardContainer = findViewById(R.id.statusCardContainer)

        btnMainToggleDay = findViewById(R.id.btnMainToggleDay)
        btnMainBlockNow = findViewById(R.id.btnMainBlockNow)
        btnPreviewPrompt = findViewById(R.id.btnPreviewPrompt)
        btnAddTask = findViewById(R.id.btnAddTask)
        btnRestoreDefaults = findViewById(R.id.btnRestoreDefaults)
        btnPickResetHour = findViewById(R.id.btnPickResetHour)
        tvResetHourInfo = findViewById(R.id.tvResetHourInfo)

        switchMonitor = findViewById(R.id.switchMonitor)
        tasksContainer = findViewById(R.id.mainTasksContainer)

        tvPermNotif = findViewById(R.id.tvPermNotif)
        btnPermNotif = findViewById(R.id.btnPermNotif)
        tvPermOverlay = findViewById(R.id.tvPermOverlay)
        btnPermOverlay = findViewById(R.id.btnPermOverlay)
        tvPermBattery = findViewById(R.id.tvPermBattery)
        btnPermBattery = findViewById(R.id.btnPermBattery)
        tvPermVpn = findViewById(R.id.tvPermVpn)
        btnPermVpn = findViewById(R.id.btnPermVpn)
    }

    @SuppressLint("BatteryLife")
    private fun setupClicks() {
        btnMainToggleDay.setOnClickListener {
            if (TaskStorage.isTodayCompleted(this)) {
                TaskStorage.resetTodayCompletion(this)
                Toast.makeText(this, "Bugün sıfırlandı. Kilit açılışında tekrar sorulacak.", Toast.LENGTH_SHORT).show()
            } else {
                TaskStorage.markTodayCompleted(this)
                InternetBlockerVpn.stop(this)
                UnlockMonitorService.clearAlertNotification(this)
                Toast.makeText(this, "Bugünün görevleri tamamlandı olarak kaydedildi.", Toast.LENGTH_SHORT).show()
            }
            if (TaskStorage.isMonitorEnabled(this)) {
                UnlockMonitorService.start(this)
            }
            refreshAll()
        }

        btnMainBlockNow.setOnClickListener {
            if (TaskStorage.isVpnActive(this)) {
                Toast.makeText(this, "İnternet engeli zaten aktif. Açmak için görevleri onayla.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (TaskStorage.isTodayCompleted(this)) {
                TaskStorage.resetTodayCompletion(this)
            }
            val prepareIntent = VpnService.prepare(this)
            if (prepareIntent != null) {
                pendingStartVpnAfterPermission = true
                vpnPrepareLauncher.launch(prepareIntent)
            } else {
                InternetBlockerVpn.start(this)
                Toast.makeText(this, "İnternet engeli başlatıldı.", Toast.LENGTH_SHORT).show()
                refreshAll()
                window.decorView.postDelayed({ refreshAll() }, 600L)
            }
        }

        btnPreviewPrompt.setOnClickListener {
            if (TaskStorage.isTodayCompleted(this)) {
                TaskStorage.resetTodayCompletion(this)
            }
            startActivity(Intent(this, PromptActivity::class.java))
        }

        btnAddTask.setOnClickListener {
            showAddTaskDialog()
        }

        btnRestoreDefaults.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Varsayılan görevler")
                .setMessage("Görev listesi Kur'an-ı Kerim, Tefsir ve Günlük Vird olarak sıfırlansın mı?")
                .setPositiveButton("Sıfırla") { _, _ ->
                    TaskStorage.restoreDefaultTasks(this)
                    refreshAll()
                }
                .setNegativeButton("Vazgeç", null)
                .show()
        }

        btnPickResetHour.setOnClickListener {
            val currentHour = TaskStorage.getResetHour(this)
            TimePickerDialog(
                this,
                { _, hourOfDay, _ ->
                    TaskStorage.setResetHour(this, hourOfDay)
                    refreshAll()
                    Toast.makeText(
                        this,
                        String.format(Locale.US, "Günlük sıfırlama saati %02d:00 yapıldı.", hourOfDay),
                        Toast.LENGTH_SHORT
                    ).show()
                },
                currentHour,
                0,
                true
            ).show()
        }

        switchMonitor.setOnCheckedChangeListener { _, isChecked ->
            TaskStorage.setMonitorEnabled(this, isChecked)
            if (isChecked) {
                UnlockMonitorService.start(this)
            } else {
                UnlockMonitorService.stop(this)
            }
        }

        btnPermNotif.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                Toast.makeText(this, "Bu Android sürümünde ek bildirim izni gerekmez.", Toast.LENGTH_SHORT).show()
            }
        }

        btnPermOverlay.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnPermBattery.setOnClickListener {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }

        btnPermVpn.setOnClickListener {
            val prepareIntent = VpnService.prepare(this)
            if (prepareIntent != null) {
                pendingStartVpnAfterPermission = false
                vpnPrepareLauncher.launch(prepareIntent)
            } else {
                Toast.makeText(this, "VPN izni zaten verilmiş.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun refreshAll() {
        val completed = TaskStorage.isTodayCompleted(this)
        val vpnActive = TaskStorage.isVpnActive(this)
        val streak = TaskStorage.getStreakCount(this)
        val resetHour = TaskStorage.getResetHour(this)

        switchMonitor.setOnCheckedChangeListener(null)
        switchMonitor.isChecked = TaskStorage.isMonitorEnabled(this)
        switchMonitor.setOnCheckedChangeListener { _, isChecked ->
            TaskStorage.setMonitorEnabled(this, isChecked)
            if (isChecked) {
                UnlockMonitorService.start(this)
            } else {
                UnlockMonitorService.stop(this)
            }
        }

        tvStreak.text = "Seri: $streak gün"
        tvResetHourInfo.text = String.format(Locale.US, "Günlük sıfırlama: %02d:00", resetHour)

        if (completed) {
            statusCardContainer.setBackgroundResource(R.drawable.bg_status_active)
            tvStatusTitle.text = "Bugünün Görevleri Tamamlandı"
            tvStatusSubtitle.text = String.format(
                Locale.US,
                "İnternet açık. Yeni döngü %02d:00'da başlayacak.",
                resetHour
            )
            btnMainToggleDay.text = "Bugünü Sıfırla (Tekrar Sor)"
        } else {
            statusCardContainer.setBackgroundResource(R.drawable.bg_status_locked)
            tvStatusTitle.text = "Görevler Bekliyor"
            tvStatusSubtitle.text = "Her kilit açılışında hatırlatma çıkacak."
            btnMainToggleDay.text = "Evet, Bugünlük Görevlerimi Yaptım"
        }

        if (vpnActive) {
            tvVpnStateBadge.text = "İnternet Engeli: AKTİF"
            tvVpnStateBadge.setBackgroundResource(R.drawable.bg_badge_red)
            btnMainBlockNow.text = "İnternet Engeli Çalışıyor"
        } else {
            tvVpnStateBadge.text = "İnternet Engeli: KAPALI"
            tvVpnStateBadge.setBackgroundResource(R.drawable.bg_badge_green)
            btnMainBlockNow.text = "İnterneti Şimdi Engelle"
        }

        renderTasks()
        refreshPermissions()
    }

    private fun renderTasks() {
        tasksContainer.removeAllViews()
        val tasks = TaskStorage.getTasks(this)
        val checkedIds = TaskStorage.getCheckedTaskIdsToday(this)
        val inflater = LayoutInflater.from(this)

        if (tasks.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Henüz görev yok. Aşağıdaki 'Yeni Görev Ekle' butonuyla ekleyebilirsin."
                textSize = 14f
                setTextColor(getColor(R.color.text_secondary))
                setPadding(8, 12, 8, 12)
            }
            tasksContainer.addView(empty)
            return
        }

        for (task in tasks) {
            val row = inflater.inflate(R.layout.item_task_main, tasksContainer, false)
            val cb = row.findViewById<CheckBox>(R.id.cbMainTask)
            val tvDetail = row.findViewById<TextView>(R.id.tvMainTaskDetail)
            val btnDelete = row.findViewById<ImageButton>(R.id.btnDeleteTask)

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

            btnDelete.setOnClickListener {
                TaskStorage.deleteTask(this, task.id)
                refreshAll()
            }

            tasksContainer.addView(row)
        }
    }

    private fun refreshPermissions() {
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        applyPermRow(tvPermNotif, btnPermNotif, notifGranted, "Bildirim izni")

        val overlayGranted = Settings.canDrawOverlays(this)
        applyPermRow(tvPermOverlay, btnPermOverlay, overlayGranted, "Üstte gösterme izni")

        val pm = getSystemService(PowerManager::class.java)
        val batteryIgnored = pm?.isIgnoringBatteryOptimizations(packageName) ?: false
        applyPermRow(tvPermBattery, btnPermBattery, batteryIgnored, "Pil kısıtlamasız çalışma")

        val vpnGranted = VpnService.prepare(this) == null
        applyPermRow(tvPermVpn, btnPermVpn, vpnGranted, "Yerel VPN izni")
    }

    private fun applyPermRow(label: TextView, button: Button, granted: Boolean, title: String) {
        if (granted) {
            label.text = "✓ $title (Hazır)"
            label.setTextColor(getColor(R.color.emerald_primary))
            button.text = "Tamam"
            button.isEnabled = false
            button.alpha = 0.55f
        } else {
            label.text = "• $title (Gerekli)"
            label.setTextColor(getColor(R.color.danger_red))
            button.text = "İzin Ver"
            button.isEnabled = true
            button.alpha = 1f
        }
    }

    private fun showAddTaskDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_task, null)
        val etTitle = dialogView.findViewById<EditText>(R.id.etTaskTitle)
        val etDetail = dialogView.findViewById<EditText>(R.id.etTaskDetail)

        AlertDialog.Builder(this)
            .setTitle("Yeni Görev Ekle")
            .setView(dialogView)
            .setPositiveButton("Ekle") { _, _ ->
                val title = etTitle.text.toString().trim()
                val detail = etDetail.text.toString().trim()
                if (title.isNotEmpty()) {
                    TaskStorage.addTask(this, title, detail)
                    refreshAll()
                } else {
                    Toast.makeText(this, "Görev adı boş olamaz.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }
}
