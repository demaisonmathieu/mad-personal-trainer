package com.mathieu.madtrainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mathieu.madtrainer.AppViewModel

/** Tous les réglages de l'appli au même endroit : coach vocal et séance, IA, mise à jour. */
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val settings by vm.settingsStore.settings.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader("Réglages")
        NightCard {
            Eyebrow("Pendant la séance")
            SettingSwitch("Coach vocal", "Étapes annoncées, préavis 30 s avant chaque changement", settings.voice) { vm.setVoice(it) }
            SettingSwitch("Alerte cardio trop élevé", "Vibration et annonce au-dessus de la zone visée", settings.hrAlerts) { vm.setHrAlerts(it) }
            SettingSwitch(
                "Continuer en libre à la fin",
                "La séance continue en prolongation libre après le programme",
                settings.continueAfterEnd,
            ) { on -> vm.settingsStore.update { it.copy(continueAfterEnd = on) } }
        }
        NightCard {
            Eyebrow("IA (Claude)")
            Text(
                "Sert au coach, à l'analyse des séances et à la reconnaissance des repas en photo. Clé à créer sur console.anthropic.com " +
                    "(facturation à l'usage), stockée seulement sur ce téléphone.",
                style = MaterialTheme.typography.bodySmall,
                color = Night.Muted,
            )
            OutlinedTextField(
                value = settings.anthropicKey,
                onValueChange = { v -> vm.settingsStore.update { it.copy(anthropicKey = v.trim()) } },
                label = { Text("Clé API (sk-ant-…)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
            OutlinedTextField(
                value = settings.anthropicModel,
                onValueChange = { v -> vm.settingsStore.update { it.copy(anthropicModel = v.trim()) } },
                label = { Text("Modèle") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppUpdateCard(vm)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingSwitch(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = Night.Muted)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
