package com.mirnasir.myaudiovideoplayer

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import com.mirnasir.myaudiovideoplayer.data.MediaEntry
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import com.mirnasir.myaudiovideoplayer.navigation.AppRoot
import com.mirnasir.myaudiovideoplayer.player.PlayerController
import com.mirnasir.myaudiovideoplayer.ui.AppTheme
import com.mirnasir.myaudiovideoplayer.ui.MainViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

@OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            vm.onPermissionResult()
            requestAllFilesAccess()
        }
    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            AppLogger.i("Permission", "Notification permission granted: $granted")
        }
    private val treeLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (t: Throwable) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (t2: Throwable) {
                    AppLogger.w("Permission", "Could not keep access to the chosen folder", t2)
                }
            }
            vm.selectTreeFolder(uri)
        }
    }
    private val deleteLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            onDeleteResult(result.resultCode == RESULT_OK)
        }

    // Deletion bookkeeping
    private var legacyQueue = ArrayDeque<MediaEntry>()
    private val deletedOk = mutableListOf<MediaEntry>()
    private var failedCount = 0
    private var modernBatch: List<MediaEntry>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppLogger.i("Lifecycle", "MainActivity created")
        if (savedInstanceState == null) vm.handleIntent(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.deleteRequests.collect { startDelete(it) }
            }
        }

        setContent {
            AppTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    AppRoot(
                        vm = vm,
                        onPickTree = { treeLauncher.launch(null) },
                        onRequestPermission = { permissionLauncher.launch(vm.requiredPermissions()) },
                        onRequestNotifications = { requestNotificationPermission() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        vm.handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        vm.refreshPermission()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            val background = vm.settings.value.backgroundPlayback
            if (PlayerController.isPlaying && (!background || PlayerController.hasVideo)) {
                PlayerController.pause()
                AppLogger.i("Lifecycle", "Playback paused because the app left the screen")
            }
        }
    }

    /** Opens the system screen where the user allows All Files Access once. */
    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
                )
            } catch (t: Throwable) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (t2: Throwable) {
                    AppLogger.e("Permission", "Could not open the All Files Access screen", t2)
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ---------- deleting files ----------

    private fun startDelete(items: List<MediaEntry>) {
        deletedOk.clear()
        failedCount = 0
        legacyQueue = ArrayDeque()
        modernBatch = null
        val (store, others) = items.partition { it.isMediaStore }
        for (e in others) {
            try {
                deleteOther(e)
                deletedOk.add(e)
            } catch (t: Throwable) {
                failedCount++
                AppLogger.e("Delete", "Could not delete a file", t)
            }
        }
        if (store.isEmpty()) {
            finishDelete()
            return
        }
        if (Build.VERSION.SDK_INT >= 30 && !vm.allFilesGranted()) {
            launchModernDelete(store)
        } else {
            legacyQueue.addAll(store)
            processLegacyQueue()
        }
    }

    private fun launchModernDelete(store: List<MediaEntry>) {
        try {
            val request = MediaStore.createDeleteRequest(contentResolver, store.map { it.uri })
            modernBatch = store
            deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } catch (t: Throwable) {
            failedCount += store.size
            AppLogger.e("Delete", "Could not start the delete request", t)
            finishDelete()
        }
    }

    private fun deleteOther(e: MediaEntry) {
        when {
            e.isTreeDocument -> if (!DocumentsContract.deleteDocument(contentResolver, e.uri)) throw IOException("Delete failed")
            e.uri.scheme == "file" -> {
                val path = e.uri.path ?: ""
                if (!File(path).delete()) throw IOException("Delete failed")
                MediaScannerConnection.scanFile(this, arrayOf(path), null, null)
            }
            else -> if (contentResolver.delete(e.uri, null, null) <= 0) throw IOException("Delete failed")
        }
    }

    private fun onDeleteResult(ok: Boolean) {
        val batch = modernBatch
        if (batch != null) {
            modernBatch = null
            if (ok) deletedOk.addAll(batch) else failedCount += batch.size
            finishDelete()
            return
        }
        if (!ok && legacyQueue.isNotEmpty()) {
            legacyQueue.removeFirst()
            failedCount++
        }
        processLegacyQueue()
    }

    private fun processLegacyQueue() {
        while (legacyQueue.isNotEmpty()) {
            val e = legacyQueue.first()
            try {
                if (contentResolver.delete(e.uri, null, null) > 0) deletedOk.add(e) else failedCount++
                legacyQueue.removeFirst()
            } catch (se: SecurityException) {
                if (Build.VERSION.SDK_INT >= 29 && se is RecoverableSecurityException) {
                    deleteLauncher.launch(IntentSenderRequest.Builder(se.userAction.actionIntent.intentSender).build())
                    return
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    val rest = legacyQueue.toList()
                    legacyQueue.clear()
                    launchModernDelete(rest)
                    return
                }
                AppLogger.e("Delete", "Permission problem while deleting", se)
                failedCount++
                legacyQueue.removeFirst()
            } catch (t: Throwable) {
                AppLogger.e("Delete", "Could not delete a file", t)
                failedCount++
                legacyQueue.removeFirst()
            }
        }
        finishDelete()
    }

    private fun finishDelete() {
        vm.onDeleteFinished(deletedOk.toList(), failedCount)
    }
}
