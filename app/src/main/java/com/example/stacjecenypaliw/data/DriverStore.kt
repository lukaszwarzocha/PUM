package com.example.stacjecenypaliw.data

import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.stacjecenypaliw.MainActivity
import com.example.stacjecenypaliw.R
import com.google.gson.Gson
import java.time.ZonedDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

private val Context.driverStore by preferencesDataStore("drivers")
private val owner = stringPreferencesKey("active")
private val gson = Gson()
private fun key(id: String) = stringPreferencesKey("driver_$id")
private fun Preferences.read(id: String) = this[key(id)]?.let { gson.fromJson(it, DriverSettings::class.java) } ?: DriverSettings()
private const val JOB = 241
private const val CHANNEL = "driver"

class DriverStore(private val context: Context) {
    private val store = context.driverStore
    fun observe(id: String) = store.data.map { it.read(id) }.flowOn(Dispatchers.IO)

    suspend fun activate(id: String?) {
        store.edit {
            if (it[owner] != id) context.getSystemService(NotificationManager::class.java).cancelAll()
            if (id == null) it.remove(owner) else it[owner] = id
        }
        if (id == null) schedule(DriverSettings())
    }

    suspend fun change(id: String, edit: (DriverSettings) -> DriverSettings) {
        store.edit { p -> p[key(id)] = gson.toJson(edit(p.read(id))) }
        check()
    }

    private fun schedule(data: DriverSettings) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        if (!data.needsJob()) scheduler.cancel(JOB)
        else if (scheduler.getPendingJob(JOB) == null) {
            scheduler.schedule(JobInfo.Builder(JOB, ComponentName(context, DriverJob::class.java))
                .setPeriodic(60 * 60 * 1000L).setPersisted(true).build())
        }
    }

    suspend fun check(now: ZonedDateTime = ZonedDateTime.now(warsaw)) {
        val day = now.toLocalDate().toEpochDay()
        val result = store.edit { p ->
            val id = p[owner] ?: return@edit
            val data = p.read(id)
            val daily = data.daily && data.lastDaily != day && now.hour >= 17 &&
                notifyDriver(context, "price", "Ceny paliw", "Byłeś dziś na stacji? Podaj aktualne ceny.")
            if (daily) p[key(id)] = gson.toJson(data.copy(lastDaily = day))
        }
        schedule(result[owner]?.let { result.read(it) } ?: DriverSettings())
    }
}

fun notifyDriver(context: Context, tag: String, title: String, text: String): Boolean {
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED) return false
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return false
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Dla kierowcy", NotificationManager.IMPORTANCE_DEFAULT))
    if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
    val intent = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
    val notification = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_pin)
        .setContentTitle(title).setContentText(text).setContentIntent(intent).setAutoCancel(true).build()
    manager.notify(tag, 1, notification)
    return true
}

class DriverJob : JobService() {
    private var task: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        task = CoroutineScope(Dispatchers.Main).launch {
            try {
                DriverStore(applicationContext).check()
                jobFinished(params, false)
            } catch (_: java.io.IOException) { jobFinished(params, true) }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        task?.cancel()
        return true
    }
}
