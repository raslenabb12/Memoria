package com.youme.memoria.Utlis

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.youme.memoria.Album.deleteAlert
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MediaDeleter(
    private val activity: ActivityResultCaller,
    private val contextProvider: () -> Context,
    private val onDeleted: (List<Uri>) -> Unit
) {
    private var afterPermission: (() -> Unit)? = null
    private fun toast(msg: String) = Toast.makeText(contextProvider(), msg, Toast.LENGTH_SHORT).show()
    private val writePermissionLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = afterPermission
        afterPermission = null
        if (granted) action?.invoke()
        else toast("Storage permission is needed to delete photos")
    }


    fun requestDelete(uri: Uri,deleteLauncher: ActivityResultLauncher<IntentSenderRequest>)  = requestDelete(listOf(uri),deleteLauncher)
    fun requestDelete(uris: List<Uri>,deleteLauncher: ActivityResultLauncher<IntentSenderRequest>) {
        val noun = if (uris.size==1) "This photo" else "These ${uris.size} photos"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            deleteAlert(
                contextProvider(),
                "Move to trash?",
                "$noun will be moved to your trash. You can restore it from your gallery app for about 30 days before it's deleted for good."
            ) {
                val pi = MediaStore.createTrashRequest(contextProvider().contentResolver, uris, true)
                deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }
        } else {
            deleteAlert(
                contextProvider(),
                "Delete permanently?",
                "$noun will be deleted from your device and can't be recovered."
            ) {
                withLegacyPermission{
                    deleteLegacy(uris, launcher = deleteLauncher)
                }

            }
        }
    }
    private fun deleteLegacy(uris: List<Uri>, launcher: ActivityResultLauncher<IntentSenderRequest>) {
        CoroutineScope(Dispatchers.Main).launch {
            var consent: RecoverableSecurityException? = null
            var failed = 0

            val deleted = withContext(Dispatchers.IO) {
                uris.filter { uri ->
                    try {
                        contextProvider().contentResolver.delete(uri, null, null) > 0
                    } catch (e: SecurityException) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                            e is RecoverableSecurityException && consent == null
                        ) consent = e
                        failed++
                        false
                    }
                }
            }

            if (deleted.isNotEmpty()) {
                onDeleted(deleted)
                toast(if (deleted.size == 1) "Photo deleted" else "${deleted.size} photos deleted")
            }

            val c = consent
            if (c != null && uris.size == 1) {
                launcher.launch(IntentSenderRequest.Builder(c.userAction.actionIntent.intentSender).build())
            } else if (failed > 0) {
                toast("Couldn't delete $failed photo(s)")
            }
        }
    }
    private fun withLegacyPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            contextProvider(), Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            action()
        } else {
            afterPermission = action
            writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}