package me.yoganata.zyn

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import me.yoganata.zyn.data.local.AppPreferences
import me.yoganata.zyn.ui.MainScreen
import me.yoganata.zyn.ui.MainViewModel
import me.yoganata.zyn.ui.theme.AppTheme
import java.util.Locale

/**
 * Single activity that hosts the Jetpack Compose UI.
 */
class MainActivity : ComponentActivity() {

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    /**
     * Applies the user's language (Indonesian by default) to every Activity
     * resource so `stringResource` and dialogs follow the app setting.
     */
    override fun attachBaseContext(newBase: Context) {
        val language = AppPreferences(newBase).appLanguage
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(Locale.forLanguageTag(language.code))
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val vm: MainViewModel = viewModel()
            val dynamicColorFlow = remember(vm) {
                vm.playerState
                    .map { it.dynamicColorEnabled }
                    .distinctUntilChanged()
            }
            val dynamicColor by dynamicColorFlow.collectAsState(initial = true)
            AppTheme(dynamicColorEnabled = dynamicColor) {
                MainScreen(viewModel = vm)
            }
        }
    }
}
