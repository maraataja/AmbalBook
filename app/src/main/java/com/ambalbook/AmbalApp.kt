package com.ambalbook

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.ambalbook.data.repo.ExerciseRepository
import com.ambalbook.data.repo.ReminderRepository
import com.ambalbook.di.ApplicationScope
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AmbalApp : Application() {

    @Inject lateinit var reminders: ReminderRepository
    @Inject lateinit var exercises: ExerciseRepository
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Напоминания о тренировках", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WALK, "Шагомер", NotificationManager.IMPORTANCE_LOW)
        )
        scope.launch {
            reminders.rescheduleAll()
            exercises.retryFailed() // упражнения, справка по которым не пришла (не было сети)
        }
    }

    companion object {
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_WALK = "walk"
    }
}
