package com.example.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementStore
import com.example.entitlement.FinoraProPresenter
import com.example.entitlement.INITIAL_CREDITS
import com.example.entitlement.MONTHLY_CREDITS
import com.example.entitlement.ProPresentation
import com.example.entitlement.ProStatus
import com.example.entitlement.SystemEntitlementClock
import com.example.data.LocalGuestFinanceRepository
import com.example.ui.theme.FinoraSpacing
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.ProText
import com.example.util.formatLocalizedDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Reading this snapshot never creates a key, trial, or entitlement. */
suspend fun readFinoraProPresentation(context: Context): ProPresentation = withContext(Dispatchers.IO) {
    try {
        val read = LocalGuestFinanceRepository.getInstance(context)
            .readEntitlementForPresentation(EntitlementStore(context))
        FinoraProPresenter.present(read, SystemEntitlementClock.now())
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        ProPresentation(ProStatus.RECOVERY)
    }
}

@Composable
fun FinoraProSettingsEntry(onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("settings_finora_pro"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.padding(FinoraSpacing.x4),
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(ProText.TITLE.localized(language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(ProText.SETTINGS.localized(language), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun FinoraProScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    var presentation by remember(context) { mutableStateOf<ProPresentation?>(null) }
    var revision by remember(context) { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences(EntitlementStore.LEDGER_PREFERENCES, Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(context, owner, revision) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            presentation = null
            while (isActive) {
                val latest = readFinoraProPresentation(context)
                presentation = latest
                delay(minOf(60_000L, latest.trialRemainingMillis ?: 60_000L).coerceAtLeast(1L))
            }
        }
    }
    FinoraProContent(presentation, LocalAppLanguage.current, onBack)
}

@Composable
fun FinoraProContent(presentation: ProPresentation?, language: AppLanguage, onBack: () -> Unit) {
    fun text(key: ProText, vararg args: String) = key.localized(language, *args)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 680.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(FinoraSpacing.x4),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x4)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("finora_pro_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = text(ProText.BACK))
                }
                Text(text(ProText.TITLE), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(FinoraSpacing.x6), verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
                    Text(text(ProText.TITLE), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(text(ProText.INTRO), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.fillMaxWidth().padding(FinoraSpacing.x4), verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)) {
                    Text(text(ProText.BENEFITS), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    listOf(ProText.UNLIMITED, ProText.FEATURES, ProText.LIFETIME, ProText.NO_RENEWAL).forEach { benefit ->
                        Row(horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(text(benefit), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    HorizontalDivider()
                    Text(text(ProText.PRICE), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(text(ProText.PREVIEW), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(FinoraSpacing.x4).testTag("finora_pro_status"),
                    verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
                ) {
                    Text(text(ProText.STATUS), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    if (presentation == null) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        ProStatusContent(presentation, language)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProStatusContent(state: ProPresentation, language: AppLanguage) {
    fun text(key: ProText, vararg args: String) = key.localized(language, *args)
    fun digits(value: String) = formatLocalizedDigits(value, language)
    val label = when (state.status) {
        ProStatus.INACTIVE -> ProText.INACTIVE
        ProStatus.TRIAL -> ProText.TRIAL
        ProStatus.INITIAL -> ProText.INITIAL
        ProStatus.MONTHLY -> ProText.MONTHLY
        ProStatus.OWNED -> ProText.PRO
        ProStatus.OWNER_PRO -> ProText.OWNER_PRO
        ProStatus.RECOVERY -> ProText.RECOVERY
    }
    Text(text(label), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    when (state.status) {
        ProStatus.TRIAL -> state.trialRemainingMillis?.let {
            Text(text(ProText.TRIAL_TIME, FinoraProPresenter.trialTime(it, language)))
        }
        ProStatus.INITIAL, ProStatus.MONTHLY -> {
            val total = if (state.status == ProStatus.INITIAL) INITIAL_CREDITS else MONTHLY_CREDITS
            state.remainingCredits?.let { Text(text(ProText.CREDITS, digits(it.toString()), digits(total.toString()))) }
            state.monthKey?.let { Text(text(ProText.MONTH, digits(it))) }
            if (state.trialEnded) Text(text(ProText.TRIAL_ENDED), style = MaterialTheme.typography.bodyMedium)
            if (state.status == ProStatus.MONTHLY) {
                Text(text(if (state.remainingCredits == 0) ProText.MONTHLY_END else ProText.INITIAL_END), style = MaterialTheme.typography.bodyMedium)
            }
        }
        ProStatus.OWNED, ProStatus.OWNER_PRO -> Text(text(ProText.PRO_ACCESS))
        ProStatus.RECOVERY -> Text(text(ProText.RECOVERY_DETAIL), style = MaterialTheme.typography.bodyMedium)
        ProStatus.INACTIVE -> Unit
    }
}
