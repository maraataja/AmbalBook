package com.ambalbook.service.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ambalbook.AmbalApp
import com.ambalbook.MainActivity
import com.ambalbook.R
import com.ambalbook.data.db.ReminderDao
import com.ambalbook.data.db.ReminderEntity
import com.ambalbook.data.repo.ReminderRepository
import com.ambalbook.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun schedule(r: ReminderEntity) {
        if (!r.enabled || r.daysMask == 0) { cancel(r.id); return }
        val at = nextTrigger(r) ?: return
        val pi = pending(r.id)
        if (canExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(id: Long) = alarmManager.cancel(pending(id))

    private fun pending(id: Long): PendingIntent = PendingIntent.getBroadcast(
        context, id.toInt(),
        Intent(context, ReminderReceiver::class.java).putExtra(ReminderReceiver.EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        /** Ближайший момент срабатывания с учётом дней недели. */
        fun nextTrigger(r: ReminderEntity, now: LocalDateTime = LocalDateTime.now()): Long? {
            for (d in 0..7) {
                val candidate = now.toLocalDate().plusDays(d.toLong()).atTime(r.hour, r.minute)
                if (!candidate.isAfter(now)) continue
                val bit = candidate.dayOfWeek.value - 1
                if (r.daysMask and (1 shl bit) != 0) {
                    return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
            }
            return null
        }
    }
}

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var dao: ReminderDao
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        val pending = goAsync()
        scope.launch {
            try {
                val r = dao.get(id) ?: return@launch
                if (!r.enabled) return@launch
                show(context, r)
                scheduler.schedule(r)
            } finally {
                pending.finish()
            }
        }
    }

    private fun show(context: Context, r: ReminderEntity) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, AmbalApp.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(r.label.ifBlank { "Время тренировки" })
            .setContentText(PHRASES.random())
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(context).notify(1000 + r.id.toInt(), n)
    }

    companion object {
        const val EXTRA_ID = "reminder_id"
        private val PHRASES = listOf(
            "Арена ждёт. Запиши сегодняшнюю тренировку.",
            "Sudor et gloria — пот и слава. Пора в зал.",
            "Гладиатор не пропускает тренировки.",
            "Ave! Время работать над собой.",
        )
    }
}

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var repo: ReminderRepository
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try { repo.rescheduleAll() } finally { pending.finish() }
        }
    }
}
