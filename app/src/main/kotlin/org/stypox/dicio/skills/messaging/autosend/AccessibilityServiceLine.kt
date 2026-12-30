package org.stypox.dicio.skills.messaging.autosend

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.stypox.dicio.R

/**
 * Tells that the accessibility service for automatic sending is disabled, with a button to open
 * the accessibility settings, like [org.stypox.dicio.settings.PermissionLine] does for
 * permissions. Shows nothing once the service is enabled, which is checked again on resume.
 */
@Composable
fun AccessibilityServiceLine(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var isEnabled by remember { mutableStateOf(isMessagingAccessibilityServiceEnabled(context)) }
    LifecycleResumeEffect(null) {
        isEnabled = isMessagingAccessibilityServiceEnabled(context)
        onPauseOrDispose {}
    }
    if (isEnabled) {
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.pref_messaging_auto_send_service_disabled),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.0f)
                .padding(end = 8.dp),
        )
        ElevatedButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
        ) {
            Text(text = stringResource(R.string.pref_messaging_auto_send_open_settings))
        }
    }
}
