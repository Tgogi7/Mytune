package com.opentune.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.opentune.data.Http
import com.opentune.data.innertube.StreamResolver
import com.opentune.data.settings.AppSettings
import com.opentune.ui.components.FloatingDialog
import com.opentune.ui.components.PillSegmented
import com.opentune.ui.components.SheetButton
import com.opentune.ui.theme.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

private val RELAY_QUALITIES = listOf("low", "med", "high")

private fun relayQualityLabel(q: String): String = when (q) {
    "low" -> "Low"
    "high" -> "High"
    else -> "Med"
}

/** Configures the personal Debian audio relay (only playback audio uses it; search, lyrics, images, Jam and downloads stay unchanged). */
@Composable
fun AudioRelayDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val current = AppSettings.playback.value
    var url by remember { mutableStateOf(current.audioRelayUrl) }
    var token by remember { mutableStateOf(current.audioRelayToken) }
    var quality by remember { mutableStateOf(current.audioRelayQuality.ifBlank { "med" }.let { if (it in RELAY_QUALITIES) it else "med" }) }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusError by remember { mutableStateOf(false) }

    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Servidor puente de audio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Solo el streaming de audio pasa por tu servidor Debian. Las búsquedas, portadas, letras, descargas y la Jam (Listen Together) siguen funcionando igual. Deja la URL vacía para desactivarlo.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; status = null },
                    label = { Text("URL del túnel o servidor") },
                    placeholder = { Text("https://xxxx.trycloudflare.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it; status = null },
                    label = { Text("Token (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Calidad de streaming",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PillSegmented(
                    RELAY_QUALITIES,
                    quality,
                    ::relayQualityLabel,
                    { quality = it },
                )
                Text(
                    "Low ≈ 64 kbps · Med ≈ 128 kbps · High = mejor audio disponible",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (url.isNotBlank()) {
                    SheetButton(
                        text = "Probar conexión",
                        loading = testing,
                        enabled = !testing,
                        onClick = {
                            val trimmed = url.trim().trimEnd('/')
                            val parsed = trimmed.toHttpUrlOrNull()
                            if (parsed == null || (parsed.scheme != "http" && parsed.scheme != "https")) {
                                status = "URL inválida (debe empezar por http:// o https://)"
                                statusError = true
                                return@SheetButton
                            }
                            testing = true
                            status = null
                            scope.launch {
                                val healthUrl = parsed.newBuilder().addPathSegment("health").build()
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        Http.client.newCall(Request.Builder().url(healthUrl).build()).execute().use { resp ->
                                            if (resp.isSuccessful) "OK (${resp.code}): servidor en línea"
                                            else "Respuesta HTTP ${resp.code}"
                                        }
                                    }
                                }
                                result.onSuccess {
                                    status = it
                                    statusError = !it.startsWith("OK")
                                }.onFailure {
                                    status = "Sin conexión: ${it.message ?: it.javaClass.simpleName}"
                                    statusError = true
                                }
                                testing = false
                            }
                        },
                    )
                }
                status?.let {
                    Text(
                        it,
                        color = if (statusError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            SheetButton(
                text = "Guardar",
                enabled = !testing,
                onClick = {
                    val trimmedUrl = url.trim().trimEnd('/')
                    if (trimmedUrl.isNotEmpty()) {
                        val parsed = trimmedUrl.toHttpUrlOrNull()
                        if (parsed == null || (parsed.scheme != "http" && parsed.scheme != "https")) {
                            status = "URL inválida (debe empezar por http:// o https://)"
                            statusError = true
                            return@SheetButton
                        }
                    }
                    AppSettings.updatePlayback {
                        it.copy(
                            audioRelayUrl = trimmedUrl,
                            audioRelayToken = token.trim(),
                            audioRelayQuality = quality,
                        )
                    }
                    StreamResolver.clearRelayCache()
                    onDismiss()
                },
            )
        },
        dismissButton = { SheetButton("Cancelar", onClick = onDismiss, closes = true) },
    )
}
