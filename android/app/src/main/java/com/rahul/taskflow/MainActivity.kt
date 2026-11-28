package com.rahul.taskflow

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var web: WebView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.databaseEnabled = true
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(TaskFlowBridge(this), "TaskFlowNative")
        setContentView(web)
        web.loadUrl("https://rahul1031992-dotcom.github.io/Taskflow/")
    }
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}

class TaskFlowBridge(private val context: Context) {
    private val prefs = context.getSharedPreferences("taskflow_alarms", Context.MODE_PRIVATE)
    @JavascriptInterface fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && context is Activity &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(context, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 701)
        } else {
            Toast.makeText(context, "TaskFlow notifications are enabled", Toast.LENGTH_SHORT).show()
        }
        if (Build.VERSION.SDK_INT >= 31) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                val i = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
            }
        }
    }
    @JavascriptInterface fun clearAllReminders() {
        val ids = prefs.getStringSet("ids", emptySet())?.toSet() ?: emptySet()
        ids.forEach { cancel(it) }
    }
    @JavascriptInterface fun scheduleReminder(id: String, title: String, atMillis: Long) {
        if (atMillis <= System.currentTimeMillis()) return
        prefs.edit().putString("title_$id", title).putLong("time_$id", atMillis).apply()
        val ids = prefs.getStringSet("ids", emptySet())?.toMutableSet() ?: mutableSetOf()
        ids.add(id); prefs.edit().putStringSet("ids", ids).apply()
        val intent = Intent(context, ReminderReceiver::class.java).putExtra("id", id).putExtra("title", title)
        val pi = PendingIntent.getBroadcast(context, id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            else am.setExact(AlarmManager.RTC_WAKEUP, atMillis, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }
    @JavascriptInterface fun cancel(id: String) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(context, id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi)
        val ids = prefs.getStringSet("ids", emptySet())?.toMutableSet() ?: mutableSetOf()
        ids.remove(id); prefs.edit().putStringSet("ids", ids).remove("title_$id").remove("time_$id").putStringSet("ids", ids).apply()
    }
}

class ReminderReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: "task"
        val title = intent.getStringExtra("title") ?: "Task reminder"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(android.app.NotificationChannel("taskflow_reminders", "TaskFlow reminders", android.app.NotificationManager.IMPORTANCE_HIGH))
        val n = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(context, "taskflow_reminders") else android.app.Notification.Builder(context)
        n.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("TaskFlow reminder").setContentText(title).setAutoCancel(true)
        manager.notify(id.hashCode(), n.build())
    }
}
class BootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val p = context.getSharedPreferences("taskflow_alarms", Context.MODE_PRIVATE)
        val ids = p.getStringSet("ids", emptySet()) ?: emptySet()
        ids.forEach { id ->
            val at = p.getLong("time_$id", 0L)
            val title = p.getString("title_$id", "Task reminder") ?: "Task reminder"
            if (at > System.currentTimeMillis()) {
                val i = Intent(context, ReminderReceiver::class.java).putExtra("id", id).putExtra("title", title)
                val pi = PendingIntent.getBroadcast(context, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) } catch (_: Exception) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
            }
        }
    }
}
