package com.opentune.ui.components

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.opentune.data.CrashLog

/**
 * Said when the app opens after it closed unexpectedly: what happened (the
 * error's first lines, from [CrashLog]), a button to hand the whole report
 * to someone — the share sheet, with the file — and one to close it. Shown
 * once per crash (see [CrashLog.markSeen]).
 */
@Composable
fun CrashNotice() {
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.unseen()) }
    LaunchedEffect(crash) { if (crash != null) com.opentune.data.together.JamLog.event("error", "the app closed unexpectedly last time: " + (crash?.lineSequence()?.dropWhile { it.isBlank() || it.startsWith("Fecha") || it.startsWith("Versión") || it.startsWith("Android") || it.startsWith("Hilo") || it.startsWith("Mytune") }?.firstOrNull() ?: "").take(160)) }
    val text = crash ?: return
    AlertDialog(
        onDismissRequest = { CrashLog.markSeen(); crash = null },
        title = { Text("La app se cerró de forma inesperada") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                Text("La última vez, Mytune se cerró sola. Este es el error:", style = MaterialTheme.typography.bodyMedium)
                androidx.compose.foundation.layout.Spacer(Modifier.heightIn(min = 8.dp))
                Text(
                    text.lineSequence().filter { it.isNotBlank() }.take(14).joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val file = CrashLog.file()
                if (file != null) {
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Mytune — cierre inesperado")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, "Compartir el informe")) }
                        .onFailure { com.opentune.data.together.JamLog.event("error", "sharing the crash report failed: ${it.javaClass.simpleName}") }
                }
                CrashLog.markSeen()
                crash = null
            }) { Text("Compartir") }
        },
        dismissButton = {
            TextButton(onClick = { CrashLog.markSeen(); crash = null }) { Text("Cerrar") }
        },
    )
}
