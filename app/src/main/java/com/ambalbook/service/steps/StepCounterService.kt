package com.ambalbook.service.steps

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.ambalbook.AmbalApp
import com.ambalbook.MainActivity
import com.ambalbook.R
import com.ambalbook.data.repo.StepRepository
import com.ambalbook.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class WalkState(
    val running: Boolean = false,
    val startedAt: Long = 0L,
    val steps: Int = 0,
    val sensorAvailable: Boolean = true,
)

/** Общее состояние прогулки — его читает UI, а пишет сервис. */
@Singleton
class WalkTracker @Inject constructor() {
    private val _state = MutableStateFlow(WalkState())
    val state: StateFlow<WalkState> = _state.asStateFlow()

    internal fun start(now: Long) = _state.update { WalkState(running = true, startedAt = now) }
    internal fun steps(n: Int) = _state.update { it.copy(steps = n) }
    internal fun noSensor() = _state.update { it.copy(sensorAvailable = false) }
    internal fun stop() = _state.update { WalkState() }

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, StepCounterService::class.java).setAction(StepCounterService.ACTION_START)
            )
        }

        fun finish(context: Context, save: Boolean = true) {
            context.startService(
                Intent(context, StepCounterService::class.java)
                    .setAction(if (save) StepCounterService.ACTION_FINISH else StepCounterService.ACTION_CANCEL)
            )
        }
    }
}

/**
 * Foreground-сервис шагомера: TYPE_STEP_COUNTER отдаёт накопленное число шагов с момента загрузки,
 * поэтому запоминаем первое значение как базу. Если датчика нет — используем TYPE_STEP_DETECTOR.
 */
@AndroidEntryPoint
class StepCounterService : LifecycleService(), SensorEventListener {

    @Inject lateinit var tracker: WalkTracker
    @Inject lateinit var steps: StepRepository
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    private lateinit var sensorManager: SensorManager
    private var baseline = -1f
    private var detectorSteps = 0
    private var usingDetector = false

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SensorManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> begin()
            ACTION_FINISH -> end(save = true)
            ACTION_CANCEL -> end(save = false)
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        if (tracker.state.value.running) return
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(0), type)
        tracker.start(System.currentTimeMillis())
        baseline = -1f
        detectorSteps = 0
        val counter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val detector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        when {
            counter != null -> sensorManager.registerListener(this, counter, SensorManager.SENSOR_DELAY_UI)
            detector != null -> {
                usingDetector = true
                sensorManager.registerListener(this, detector, SensorManager.SENSOR_DELAY_UI)
            }
            else -> tracker.noSensor()
        }
        // Обновляем уведомление раз в несколько секунд, а не на каждый шаг.
        lifecycleScope.launch {
            while (tracker.state.value.running) {
                NotificationManagerCompat.from(this@StepCounterService).runCatching {
                    notify(NOTIFICATION_ID, notification(tracker.state.value.steps))
                }
                delay(3000)
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (usingDetector) {
            detectorSteps += event.values.size.coerceAtLeast(1)
            tracker.steps(detectorSteps)
        } else {
            val total = event.values[0]
            if (baseline < 0) baseline = total
            tracker.steps((total - baseline).toInt().coerceAtLeast(0))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun end(save: Boolean) {
        sensorManager.unregisterListener(this)
        val s = tracker.state.value
        if (save && s.running && s.steps > 0) {
            val now = System.currentTimeMillis()
            appScope.launch { steps.saveWalk(s.startedAt, now, s.steps) }
        }
        tracker.stop()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        sensorManager.unregisterListener(this)
        super.onDestroy()
    }

    private fun notification(stepCount: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val finish = PendingIntent.getService(
            this, 1, Intent(this, StepCounterService::class.java).setAction(ACTION_FINISH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, AmbalApp.CHANNEL_WALK)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("Прогулка · $stepCount шагов")
            .setContentText("Ambal Book считает шаги")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Завершить", finish)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        const val ACTION_START = "walk.start"
        const val ACTION_FINISH = "walk.finish"
        const val ACTION_CANCEL = "walk.cancel"
        private const val NOTIFICATION_ID = 42
    }
}
