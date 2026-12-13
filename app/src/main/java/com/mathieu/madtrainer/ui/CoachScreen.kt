package com.mathieu.madtrainer.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mathieu.madtrainer.AppViewModel
import com.mathieu.madtrainer.CoachState
import com.mathieu.madtrainer.StravaState
import com.mathieu.madtrainer.strava.sportLabel
import com.mathieu.madtrainer.coach.Goal
import com.mathieu.madtrainer.coach.Level
import com.mathieu.madtrainer.coach.SavedPlan
import com.mathieu.madtrainer.coach.Sex
import com.mathieu.madtrainer.coach.UserProfile
import com.mathieu.madtrainer.data.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CoachScreen(vm: AppViewModel, onStartWorkout: () -> Unit) {
    val profile by vm.repo.profile.collectAsStateWithLifecycle()
    val globalPlan by vm.repo.globalPlan.collectAsStateWithLifecycle()
    val plans by vm.repo.plans.collectAsStateWithLifecycle()
    val coach by vm.coach.collectAsStateWithLifecycle()
    val settings by vm.settingsStore.settings.collectAsStateWithLifecycle()
    // Plan commun ; à défaut, ancien plan propre au sport
    val plan = globalPlan ?: plans[settings.sport]
    val context = LocalContext.current
    var editingProfile by remember { mutableStateOf(false) }
    var pasted by remember { mutableStateOf("") }
    var showAiSettings by remember { mutableStateOf(false) }
    var confirmRulePlan by remember { mutableStateOf(false) }
    var showStrength by remember { mutableStateOf(false) }
    val player by vm.player.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader("Mon coach", eyebrow = "Plan d'entraînement et renfo")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!showStrength, { showStrength = false }, label = { Text("Plan cardio commun") })
            FilterChip(showStrength, { showStrength = true }, label = { Text("Renfo & douleurs") })
        }
        if (showStrength || player.session != null) {
            StrengthSection(vm)
        } else {

        // ---------------------------------------------------------------- profil
        if (editingProfile) {
            ProfileEditor(profile, onSave = {
                vm.saveProfile(it)
                editingProfile = false
            }, onCancel = { editingProfile = false })
        } else {
            NightCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Profil", modifier = Modifier.weight(1f))
                    TextButton(onClick = { editingProfile = true }) { Text("Modifier") }
                }
                SummaryGrid(
                    listOf(
                        "Âge" to "${profile.age} ans",
                        "Poids" to "${fmtNum(profile.weightKg)} kg",
                        "IMC" to "%.1f".format(profile.bmi),
                    ),
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Pill(profile.goal.label, Night.AccentText, Night.AccentContainer)
                    Pill(profile.level.label)
                    Pill("${profile.sessionsPerWeek} × ${profile.sessionMinutes} min / sem.")
                    Pill("${profile.horizonWeeks} semaines")
                    profile.vmaKmh?.let { Pill("VMA ${fmtNum(it)} km/h") }
                }
                val zones = profile.hrZones
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Zones cardio · " + if (zones.custom) (profile.hrZonesSource ?: "personnalisées") else "FC max ${zones.max} bpm",
                        style = MaterialTheme.typography.labelMedium,
                        color = Night.Muted,
                        modifier = Modifier.weight(1f),
                    )
                    if (zones.custom) TextButton(onClick = { vm.resetHrZones() }) { Text("Réinitialiser") }
                }
                ZoneStrip(zones)
            }
        }

        StravaCard(vm)

        // ---------------------------------------------------------------- génération
        NightCard(highlight = true) {
            Eyebrow("Générer mon programme", Night.AccentText)
            Text("Course + elliptique, calé sur ton profil, tes séances, tes zones et ton poids.", style = MaterialTheme.typography.bodyMedium, color = Night.Soft)
            // Plan par règles d'entraînement : instantané, sans clé API
            Button(
                onClick = { if (globalPlan != null) confirmRulePlan = true else vm.generateRulePlan() },
                enabled = coach != CoachState.Generating,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Filled.Calculate, null, Modifier.size(18.dp))
                Text("  Générer sans IA", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { vm.generateWithApi() },
                enabled = settings.anthropicKey.isNotBlank() && coach != CoachState.Generating,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
                Text(if (settings.anthropicKey.isBlank()) "  Avec Claude (clé API requise)" else "  Générer avec Claude")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmRulePlan) {
                    AlertDialog(
                        onDismissRequest = { confirmRulePlan = false },
                        title = { Text("Remplacer le plan actuel ?") },
                        text = { Text("Les séances du plan actuel seront remplacées par le nouveau plan. Les séances déjà faites restent dans l'historique.") },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmRulePlan = false
                                vm.generateRulePlan()
                            }) { Text("Remplacer") }
                        },
                        dismissButton = { TextButton(onClick = { confirmRulePlan = false }) { Text("Annuler") } },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        copyToClipboard(context, vm.buildCoachPrompt())
                        Toast.makeText(context, "Prompt copié : colle-le dans Claude", Toast.LENGTH_LONG).show()
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp))
                        Text(" Copier le prompt")
                    }
                    OutlinedButton(onClick = { sharePrompt(context, vm.buildCoachPrompt()) }) {
                        Icon(Icons.Filled.Share, null, Modifier.size(18.dp))
                    }
                }
                when (val c = coach) {
                    CoachState.Generating -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("  Claude prépare ton programme (1 à 3 min)…")
                    }
                    is CoachState.Done -> Column {
                        Text("Plan importé : ${c.workouts} séances ajoutées dans Programmes", fontWeight = FontWeight.SemiBold)
                        if (c.truncated) {
                            Text(
                                "La réponse de l'IA était coupée : seules les séances complètes ont été importées. " +
                                    "Demande « continue » à l'IA et réimporte la réponse complète si besoin.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    is CoachState.Error -> Text(c.message, color = MaterialTheme.colorScheme.error)
                    CoachState.Idle -> Unit
                }
                TextButton(onClick = { showAiSettings = !showAiSettings }) {
                    Text(if (showAiSettings) "Masquer les réglages IA" else "Réglages IA (aussi dans Moi › Réglages)")
                }
                if (showAiSettings) {
                    OutlinedTextField(
                        value = settings.anthropicKey,
                        onValueChange = { v -> vm.settingsStore.update { it.copy(anthropicKey = v.trim()) } },
                        label = { Text("Clé API Anthropic (sk-ant-…)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = settings.anthropicModel,
                        onValueChange = { v -> vm.settingsStore.update { it.copy(anthropicModel = v.trim()) } },
                        label = { Text("Modèle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Clé à créer sur console.anthropic.com (facturation à l'usage, quelques centimes par plan). Elle reste stockée sur ce téléphone.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // ---------------------------------------------------------------- import manuel
        NightCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("Importer une réponse d'IA")
                Text(
                    "Après avoir collé le prompt dans Claude (ou une autre IA), copie toute sa réponse et colle-la ici.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = pasted,
                    onValueChange = { pasted = it },
                    placeholder = { Text("Réponse de l'IA…") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 220.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pasted = readClipboard(context) ?: pasted }) {
                        Icon(Icons.Filled.ContentPaste, null, Modifier.size(18.dp))
                        Text(" Coller")
                    }
                    Button(onClick = {
                        vm.importCoachResponse(pasted)
                        pasted = ""
                    }, enabled = pasted.isNotBlank()) { Text("Importer le plan") }
                }
            }
        }

        // ---------------------------------------------------------------- plan actuel
        plan?.let { PlanView(it, vm, onStartWorkout) }
        Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PlanView(saved: SavedPlan, vm: AppViewModel, onStartWorkout: () -> Unit) {
    val p = saved.plan
    val workouts by vm.repo.workouts.collectAsStateWithLifecycle()
    val planWorkouts = workouts.filter { it.id in saved.workoutIds }
    NightCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow("Plan en cours", Night.AccentText)
            Text(p.plan_name, style = MaterialTheme.typography.titleLarge)
            Text(
                "Créé le " + SimpleDateFormat("d MMMM yyyy", Locale.FRANCE).format(Date(saved.createdAt)),
                style = MaterialTheme.typography.bodySmall,
            )
            if (p.summary.isNotBlank()) Text(p.summary)
            if (p.weekly_structure.isNotBlank()) {
                SectionTitle("Organisation de la semaine")
                Text(p.weekly_structure)
            }
            Bullets("Conseils d'entraînement", p.advice)
            Bullets("Nutrition & hydratation", p.nutrition)
            Bullets("Récupération", p.recovery)
            if (p.progression.isNotBlank()) {
                SectionTitle("Et après ?")
                Text(p.progression)
            }
            if (p.warnings.isNotEmpty()) {
                SectionTitle("Signaux d'alerte")
                p.warnings.forEach { Text("• $it", color = Night.Bad) }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Séances du programme")
            planWorkouts.groupBy { it.planWeek ?: 0 }.toSortedMap().forEach { (week, list) ->
                Eyebrow(if (week > 0) "Semaine $week" else "Séances", Night.AccentText, Modifier.padding(top = 6.dp))
                list.forEach { w ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        SportBadge(w.sport)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(w.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOfNotNull(w.planDay?.takeIf { it.isNotBlank() }, formatDuration(w.totalSec), w.notes.takeIf { it.isNotBlank() })
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        PlayButton(onClick = {
                            vm.setSport(w.sport)
                            vm.launchWorkout(w)
                            onStartWorkout()
                        }, size = 44)
                    }
                }
            }
            if (planWorkouts.isEmpty()) Text("Les séances de ce plan ont été supprimées de Programmes.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Bullets(title: String, items: List<String>) {
    if (items.isEmpty()) return
    SectionTitle(title)
    items.forEach { Text("• $it") }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditor(initial: UserProfile, onSave: (UserProfile) -> Unit, onCancel: () -> Unit) {
    var p by remember { mutableStateOf(initial) }
    var age by remember { mutableStateOf(initial.age.toString()) }
    var weight by remember { mutableStateOf(fmtNum(initial.weightKg)) }
    var height by remember { mutableStateOf(initial.heightCm.toString()) }
    var target by remember { mutableStateOf(initial.targetWeightKg?.let { fmtNum(it) } ?: "") }
    var resting by remember { mutableStateOf(initial.restingHr?.toString() ?: "") }
    var maxHr by remember { mutableStateOf(initial.maxHr?.toString() ?: "") }
    var perWeek by remember { mutableStateOf(initial.sessionsPerWeek.toString()) }
    var minutes by remember { mutableStateOf(initial.sessionMinutes.toString()) }
    var weeks by remember { mutableStateOf(initial.horizonWeeks.toString()) }

    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mon profil", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(p.firstName, { p = p.copy(firstName = it) }, label = { Text("Prénom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Sexe", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Sex.entries.forEach { s -> FilterChip(p.sex == s, { p = p.copy(sex = s) }, label = { Text(s.label) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Âge", age, { age = it }, Modifier.weight(1f))
                NumField("Poids (kg)", weight, { weight = it }, Modifier.weight(1f), decimal = true)
                NumField("Taille (cm)", height, { height = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Poids visé", target, { target = it }, Modifier.weight(1f), decimal = true)
                NumField("FC repos", resting, { resting = it }, Modifier.weight(1f))
                NumField("FC max", maxHr, { maxHr = it }, Modifier.weight(1f))
            }
            Text("Objectif", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Goal.entries.forEach { g -> FilterChip(p.goal == g, { p = p.copy(goal = g) }, label = { Text(g.label) }) }
            }
            Text("Niveau", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Level.entries.forEach { l -> FilterChip(p.level == l, { p = p.copy(level = l) }, label = { Text(l.label) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Séances/sem.", perWeek, { perWeek = it }, Modifier.weight(1f))
                NumField("Minutes", minutes, { minutes = it }, Modifier.weight(1f))
                NumField("Semaines", weeks, { weeks = it }, Modifier.weight(1f))
            }
            OutlinedTextField(
                p.preferences, { p = p.copy(preferences = it) },
                label = { Text("Préférences") },
                placeholder = { Text("ex. j'aime les intervalles, séances le matin, pas plus de 45 min…") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                p.runningInfo, { p = p.copy(runningInfo = it) },
                label = { Text("Repères running") },
                placeholder = { Text("ex. 10 km en 55 min, 15 km par semaine, objectif semi en avril…") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                p.constraints, { p = p.copy(constraints = it) },
                label = { Text("Contraintes / limites") },
                placeholder = { Text("ex. genou fragile, reprise après une pause…") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCancel) { Text("Annuler") }
                Spacer(Modifier.width(4.dp))
                Button(onClick = {
                    onSave(
                        p.copy(
                            age = age.toIntOrNull()?.coerceIn(10, 100) ?: p.age,
                            weightKg = num(weight)?.coerceIn(30.0, 250.0) ?: p.weightKg,
                            heightCm = height.toIntOrNull()?.coerceIn(100, 230) ?: p.heightCm,
                            targetWeightKg = num(target)?.coerceIn(30.0, 250.0),
                            restingHr = resting.toIntOrNull()?.coerceIn(30, 120),
                            maxHr = maxHr.toIntOrNull()?.coerceIn(100, 230),
                            sessionsPerWeek = perWeek.toIntOrNull()?.coerceIn(1, 7) ?: p.sessionsPerWeek,
                            sessionMinutes = minutes.toIntOrNull()?.coerceIn(10, 180) ?: p.sessionMinutes,
                            horizonWeeks = weeks.toIntOrNull()?.coerceIn(1, 16) ?: p.horizonWeeks,
                        ),
                    )
                }) { Text("Enregistrer") }
            }
        }
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier, decimal: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }.take(6)) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}

internal fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Prompt coach", text))
}

internal fun readClipboard(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}

internal fun sharePrompt(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Envoyer le prompt à…").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}


private val StravaOrange = androidx.compose.ui.graphics.Color(0xFFFC4C02)

@Composable
private fun StravaCard(vm: AppViewModel) {
    val settings by vm.settingsStore.settings.collectAsStateWithLifecycle()
    val cache by vm.repo.strava.collectAsStateWithLifecycle()
    val state by vm.stravaState.collectAsStateWithLifecycle()
    val profile by vm.repo.profile.collectAsStateWithLifecycle()
    var showSetup by remember { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Strava", fontWeight = FontWeight.Bold, color = StravaOrange, modifier = Modifier.weight(1f))
                if (settings.stravaConnected) {
                    Text("Inclure dans le prompt ", style = MaterialTheme.typography.bodySmall)
                    Switch(settings.includeStrava, { v -> vm.settingsStore.update { it.copy(includeStrava = v) } })
                }
            }
            if (settings.stravaConnected) {
                Text(cache.athleteName.ifBlank { "Compte connecté" }, fontWeight = FontWeight.SemiBold)
                if (cache.lastSync > 0) {
                    val byS = cache.activities.groupBy { sportLabel(it.sport) }.mapValues { it.value.size }
                    Text(
                        "${cache.activities.size} activités sur 90 jours · synchro " +
                            SimpleDateFormat("d MMM HH:mm", Locale.FRANCE).format(Date(cache.lastSync)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (byS.isNotEmpty()) {
                        Text(byS.entries.sortedByDescending { it.value }.joinToString(" · ") { "${it.key} ${it.value}" }, style = MaterialTheme.typography.bodySmall)
                    }
                }
                cache.hrZoneLows?.let { lows ->
                    if (lows != profile.hrZoneLows) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Zones cardio Strava")
                                Text(com.mathieu.madtrainer.data.HrZones.of(profile.estimatedMaxHr, lows).describe(), style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { vm.useStravaHrZones() }) { Text("Utiliser") }
                        }
                    }
                }
                cache.weightKg?.let { w ->
                    if (kotlin.math.abs(w - profile.weightKg) >= 0.1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Poids Strava : ${fmtNum(w)} kg", modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.useStravaWeight() }) { Text("Utiliser") }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.syncStrava() }, enabled = state != StravaState.Working) { Text("Synchroniser") }
                    TextButton(onClick = { vm.disconnectStrava() }) { Text("Déconnecter") }
                }
            } else {
                Text(
                    "Connecte Strava pour que le coach tienne compte de toutes tes activités (course, vélo, marche…) des 90 derniers jours.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { showSetup = !showSetup }) {
                    Text(if (showSetup) "Masquer la configuration" else "Configurer (une seule fois)")
                }
                if (showSetup || (settings.stravaClientId.isNotBlank() && settings.stravaClientSecret.isBlank())) {
                    Text(
                        "1. Sur strava.com/settings/api, crée une application (nom : MAD Personal Trainer, site : http://localhost).\n" +
                            "2. Authorization Callback Domain : localhost\n" +
                            "3. Recopie ici le Client ID et le Client Secret.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        settings.stravaClientId, { v -> vm.settingsStore.update { it.copy(stravaClientId = v.trim()) } },
                        label = { Text("Client ID") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        settings.stravaClientSecret, { v -> vm.settingsStore.update { it.copy(stravaClientSecret = v.trim()) } },
                        label = { Text("Client Secret") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
                Button(
                    onClick = { vm.connectStrava() },
                    enabled = settings.stravaClientId.isNotBlank() && settings.stravaClientSecret.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Se connecter avec Strava") }
            }
            when (val st = state) {
                StravaState.Working -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("  Synchronisation Strava…", style = MaterialTheme.typography.bodySmall)
                }
                is StravaState.Ok -> Text(st.message, style = MaterialTheme.typography.bodySmall)
                is StravaState.Error -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                StravaState.Idle -> Unit
            }
        }
    }
}

/** Les 5 zones cardio en couleur, avec leur borne basse. */
@Composable
fun ZoneStrip(zones: com.mathieu.madtrainer.data.HrZones) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..5).forEach { z ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxWidth().height(8.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                        .background(zoneColor(z)),
                )
                Text("Z$z", style = MaterialTheme.typography.labelSmall, color = Night.Soft, modifier = Modifier.padding(top = 4.dp))
                Text("${zones.range(z).first}+", style = MaterialTheme.typography.labelSmall, color = Night.Muted)
            }
        }
    }
}
