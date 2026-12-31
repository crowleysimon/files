package com.crowleysimon.files

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.crowleysimon.files.data.PickerDelivery
import com.crowleysimon.files.data.FileExports
import com.crowleysimon.files.data.SettingsStore
import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.domain.MimeTypes
import com.crowleysimon.files.domain.ThemeMode
import com.crowleysimon.files.ui.FilesRoot
import com.crowleysimon.files.ui.nav.AppController
import com.crowleysimon.files.ui.nav.HardwareKey
import com.crowleysimon.files.ui.nav.Navigator
import com.crowleysimon.files.ui.nav.NavigatorSaver
import com.crowleysimon.files.ui.theme.FilesTheme
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var exports: FileExports
    @Inject lateinit var settingsStore: SettingsStore

    private var controller: AppController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pickerRequest = pickerRequest()
        setContent {
            val navigator = rememberSaveable(saver = NavigatorSaver) { Navigator() }
            val appController = remember(navigator) { AppController(navigator) }
            SideEffect { controller = appController }
            val themeFlow = remember { settingsStore.themeMode.catch { emit(ThemeMode.SYSTEM) } }
            val themeMode by themeFlow.collectAsState(initial = ThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            FilesTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FilesRoot(
                        navigator = navigator,
                        controller = appController,
                        pickerRequest = pickerRequest,
                        onOpenFile = ::openFile,
                        onShareFile = ::shareFile,
                        onDeliver = ::deliver,
                        onCancelPicker = {
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                        },
                        onExit = ::finish,
                    )
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val ctl = controller
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            if (ctl != null && event.repeatCount == 0 && ctl.hardwareShortcutsEnabled) {
                ctl.handleKey(HardwareKey.Call)
            }
            return true
        }
        if (ctl != null && ctl.hardwareShortcutsEnabled) {
            when (keyCode) {
                KeyEvent.KEYCODE_STAR -> {
                    if (event.repeatCount == 0) ctl.handleKey(HardwareKey.Star)
                    return true
                }
                KeyEvent.KEYCODE_POUND -> {
                    if (event.repeatCount == 0) ctl.handleKey(HardwareKey.Pound)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun pickerRequest(): PickerRequest =
        PickerRequest.fromIntent(intent) ?: PickerRequest()

    private fun openFile(path: String) {
        val file = File(path)
        if (!file.isFile) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            val uri = try {
                exports.uriFor(file)
            } catch (_: Exception) {
                Toast.makeText(this@MainActivity, R.string.error_generic, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, MimeTypes.forName(file.name))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (intent.resolveActivity(packageManager) == null) {
                Toast.makeText(this@MainActivity, R.string.error_no_app, Toast.LENGTH_SHORT).show()
                return@launch
            }
            try {
                startActivity(Intent.createChooser(intent, getString(R.string.common_open)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this@MainActivity, R.string.error_no_app, Toast.LENGTH_SHORT).show()
            } catch (_: SecurityException) {
                Toast.makeText(this@MainActivity, R.string.error_permission, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun shareFile(path: String) {
        val file = File(path)
        if (!file.isFile) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            val uri = try {
                exports.uriFor(file)
            } catch (_: Exception) {
                Toast.makeText(this@MainActivity, R.string.error_generic, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val intent = Intent(Intent.ACTION_SEND)
                .setType(MimeTypes.forName(file.name))
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData = ClipData.newUri(contentResolver, "Files", uri)
            if (intent.resolveActivity(packageManager) == null) {
                Toast.makeText(this@MainActivity, R.string.error_no_app, Toast.LENGTH_SHORT).show()
                return@launch
            }
            try {
                startActivity(Intent.createChooser(intent, getString(R.string.common_share)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this@MainActivity, R.string.error_no_app, Toast.LENGTH_SHORT).show()
            } catch (_: SecurityException) {
                Toast.makeText(this@MainActivity, R.string.error_permission, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deliver(paths: List<String>) {
        val files = paths.map(::File).filter { it.isFile }
        if (files.isEmpty()) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        val result = PickerDelivery.resultIntent(
            action = intent?.action,
            paths = files.map(File::getAbsolutePath),
            authority = "$packageName.documents",
            contentResolver = contentResolver,
        )
        setResult(Activity.RESULT_OK, result)
        finish()
    }
}
