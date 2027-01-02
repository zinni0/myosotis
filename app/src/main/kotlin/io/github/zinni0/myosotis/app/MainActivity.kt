package io.github.zinni0.myosotis.app

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import io.github.zinni0.myosotis.app.reminders.canScheduleExactAlarms
import io.github.zinni0.myosotis.app.ui.MyosotisScreen
import io.github.zinni0.myosotis.app.ui.MyosotisTheme
import io.github.zinni0.myosotis.app.ui.PermissionHints
import io.github.zinni0.myosotis.app.ui.Permissions

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()
    private var permissions by mutableStateOf(Permissions())

    /**
     * Die Activity ist exportiert. Extras fremder Apps dürfen nicht als Vorgabewerte im
     * `SavedStateHandle` landen, der eigene gespeicherte Zustand bleibt davon unberührt.
     */
    override val defaultViewModelCreationExtras: CreationExtras
        get() =
            MutableCreationExtras(super.defaultViewModelCreationExtras).apply {
                set(DEFAULT_ARGS_KEY, Bundle.EMPTY)
            }

    private val notificationRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { updatePermissions() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.model.state.collectAsState()
            MyosotisTheme {
                MyosotisScreen(state, viewModel.model) {
                    PermissionHints(permissions, ::openNotificationSettings, ::openExactAlarmSettings)
                }
            }
        }
        if (savedInstanceState == null) requestNotifications()
    }

    override fun onResume() {
        super.onResume()
        updatePermissions()
        viewModel.model.refresh()
        viewModel.model.startSync()
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun updatePermissions() {
        val notifications = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        permissions = Permissions(notifications, canScheduleExactAlarms())
    }

    /** Auch nach mehrfachem Ablehnen erreichbar, anders als die Nachfrage. */
    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        )
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val app = Uri.fromParts("package", packageName, null)
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app))
        }
    }
}
