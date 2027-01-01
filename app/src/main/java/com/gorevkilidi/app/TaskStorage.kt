package com.gorevkilidi.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

object TaskStorage {

    private const val PREFS_NAME = "gorev_kilidi_prefs"
    private const val KEY_TASKS_JSON = "tasks_json"
    private const val KEY_TASKS_INITIALIZED = "tasks_initialized"
    private const val KEY_COMPLETED_DATE = "completed_date"
    private const val KEY_CHECKED_DATE = "checked_date"
    private const val KEY_CHECKED_IDS = "checked_ids"
    private const val KEY_VPN_ACTIVE = "vpn_active"
    private const val KEY_VPN_REQUESTED = "vpn_requested"
    private const val KEY_RESET_HOUR = "reset_hour"
    private const val KEY_STREAK_COUNT = "streak_count"
    private const val KEY_LAST_STREAK_DATE = "last_streak_date"
    private const val KEY_MONITOR_ENABLED = "monitor_enabled"
    private const val KEY_LAST_DISMISS_TIME = "last_dismiss_time"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getCurrentLogicalDate(context: Context, dayOffset: Int = 0): String {
        val resetHour = getResetHour(context)
        val cal = Calendar.getInstance()
        cal.add(Calendar.HOUR_OF_DAY, -resetHour)
        if (dayOffset != 0) {
            cal.add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(cal.time)
    }

    fun getResetHour(context: Context): Int =
        prefs(context).getInt(KEY_RESET_HOUR, 0).coerceIn(0, 23)

    fun setResetHour(context: Context, hour: Int) {
        prefs(context).edit().putInt(KEY_RESET_HOUR, hour.coerceIn(0, 23)).apply()
    }

    fun getTasks(context: Context): MutableList<TaskItem> {
        val p = prefs(context)
        if (!p.getBoolean(KEY_TASKS_INITIALIZED, false)) {
            val defaults = defaultTasks()
            saveTasks(context, defaults)
            p.edit().putBoolean(KEY_TASKS_INITIALIZED, true).apply()
            return defaults
        }
        val raw = p.getString(KEY_TASKS_JSON, "[]") ?: "[]"
        val list = mutableListOf<TaskItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    TaskItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        title = obj.optString("title", ""),
                        detail = obj.optString("detail", "")
                    )
                )
            }
        } catch (_: Exception) {
            return mutableListOf()
        }
        return list
    }

    fun saveTasks(context: Context, tasks: List<TaskItem>) {
        val arr = JSONArray()
        for (task in tasks) {
            val obj = JSONObject()
            obj.put("id", task.id)
            obj.put("title", task.title)
            obj.put("detail", task.detail)
            arr.put(obj)
        }
        prefs(context).edit()
            .putString(KEY_TASKS_JSON, arr.toString())
            .putBoolean(KEY_TASKS_INITIALIZED, true)
            .apply()
    }

    fun addTask(context: Context, title: String, detail: String): TaskItem {
        val list = getTasks(context)
        val item = TaskItem(UUID.randomUUID().toString(), title.trim(), detail.trim())
        list.add(item)
        saveTasks(context, list)
        return item
    }

    fun deleteTask(context: Context, id: String) {
        val list = getTasks(context).filterNot { it.id == id }
        saveTasks(context, list)
        val checked = getCheckedTaskIdsToday(context).toMutableSet()
        if (checked.remove(id)) {
            saveCheckedTaskIdsToday(context, checked)
        }
    }

    fun restoreDefaultTasks(context: Context) {
        saveTasks(context, defaultTasks())
    }

    private fun defaultTasks(): MutableList<TaskItem> = mutableListOf(
        TaskItem("default_kuran", "30 dk Kur'an-ı Kerim", "Günlük okuma veya hatim takibi"),
        TaskItem("default_tefsir", "30 dk Tefsir", "Günlük tefsir mütalaası"),
        TaskItem("default_vird", "Günlük Vird", "Günlük zikir ve vird vazifesi")
    )

    fun getCheckedTaskIdsToday(context: Context): Set<String> {
        val p = prefs(context)
        val today = getCurrentLogicalDate(context)
        val savedDate = p.getString(KEY_CHECKED_DATE, "")
        if (savedDate != today) {
            p.edit()
                .putString(KEY_CHECKED_DATE, today)
                .putStringSet(KEY_CHECKED_IDS, emptySet())
                .apply()
            return emptySet()
        }
        return HashSet(p.getStringSet(KEY_CHECKED_IDS, emptySet()) ?: emptySet())
    }

    fun saveCheckedTaskIdsToday(context: Context, ids: Set<String>) {
        val today = getCurrentLogicalDate(context)
        prefs(context).edit()
            .putString(KEY_CHECKED_DATE, today)
            .putStringSet(KEY_CHECKED_IDS, HashSet(ids))
            .apply()
    }

    fun setTaskCheckedToday(context: Context, id: String, checked: Boolean) {
        val current = getCheckedTaskIdsToday(context).toMutableSet()
        if (checked) current.add(id) else current.remove(id)
        saveCheckedTaskIdsToday(context, current)
    }

    fun isTodayCompleted(context: Context): Boolean {
        val today = getCurrentLogicalDate(context)
        return prefs(context).getString(KEY_COMPLETED_DATE, "") == today
    }

    fun markTodayCompleted(context: Context) {
        val p = prefs(context)
        val today = getCurrentLogicalDate(context)
        val yesterday = getCurrentLogicalDate(context, -1)
        val lastStreakDate = p.getString(KEY_LAST_STREAK_DATE, "")
        val currentStreak = p.getInt(KEY_STREAK_COUNT, 0)

        val newStreak = when (lastStreakDate) {
            today -> currentStreak.coerceAtLeast(1)
            yesterday -> currentStreak + 1
            else -> 1
        }

        val allIds = getTasks(context).map { it.id }.toSet()

        p.edit()
            .putString(KEY_COMPLETED_DATE, today)
            .putString(KEY_LAST_STREAK_DATE, today)
            .putInt(KEY_STREAK_COUNT, newStreak)
            .putString(KEY_CHECKED_DATE, today)
            .putStringSet(KEY_CHECKED_IDS, HashSet(allIds))
            .putBoolean(KEY_VPN_REQUESTED, false)
            .apply()
    }

    fun resetTodayCompletion(context: Context) {
        val p = prefs(context)
        val today = getCurrentLogicalDate(context)
        val lastStreakDate = p.getString(KEY_LAST_STREAK_DATE, "")
        val currentStreak = p.getInt(KEY_STREAK_COUNT, 0)

        val editor = p.edit()
            .remove(KEY_COMPLETED_DATE)
            .putString(KEY_CHECKED_DATE, today)
            .putStringSet(KEY_CHECKED_IDS, emptySet())

        if (lastStreakDate == today) {
            val adjusted = (currentStreak - 1).coerceAtLeast(0)
            editor.putInt(KEY_STREAK_COUNT, adjusted)
            if (adjusted > 0) {
                editor.putString(KEY_LAST_STREAK_DATE, getCurrentLogicalDate(context, -1))
            } else {
                editor.remove(KEY_LAST_STREAK_DATE)
            }
        }
        editor.apply()
    }

    fun getStreakCount(context: Context): Int {
        val p = prefs(context)
        val today = getCurrentLogicalDate(context)
        val yesterday = getCurrentLogicalDate(context, -1)
        val last = p.getString(KEY_LAST_STREAK_DATE, "")
        return if (last == today || last == yesterday) {
            p.getInt(KEY_STREAK_COUNT, 0)
        } else {
            0
        }
    }

    fun isVpnActive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_VPN_ACTIVE, false)

    fun setVpnActive(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_VPN_ACTIVE, active).apply()
    }

    fun wasVpnRequested(context: Context): Boolean =
        prefs(context).getBoolean(KEY_VPN_REQUESTED, false)

    fun setVpnRequested(context: Context, requested: Boolean) {
        prefs(context).edit().putBoolean(KEY_VPN_REQUESTED, requested).apply()
    }

    fun isMonitorEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MONITOR_ENABLED, true)

    fun setMonitorEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MONITOR_ENABLED, enabled).apply()
    }

    fun recordPromptDismiss(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_DISMISS_TIME, System.currentTimeMillis()).apply()
    }

    fun wasRecentlyDismissed(context: Context, windowMs: Long = 2500L): Boolean {
        val last = prefs(context).getLong(KEY_LAST_DISMISS_TIME, 0L)
        return (System.currentTimeMillis() - last) in 0..windowMs
    }
}
