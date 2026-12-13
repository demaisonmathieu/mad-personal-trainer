package com.mathieu.madtrainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mathieu.madtrainer.AppViewModel
import com.mathieu.madtrainer.coach.StrengthPlayer
import com.mathieu.madtrainer.coach.StrengthSession
import com.mathieu.madtrainer.data.StepMode
import com.mathieu.madtrainer.data.WeekPlanner
import com.mathieu.madtrainer.data.Sport
import com.mathieu.madtrainer.data.formatPace
import com.mathieu.madtrainer.data.Workout
import com.mathieu.madtrainer.data.WorkoutStep
import com.mathieu.madtrainer.data.formatDuration
import java.util.UUID

@Composable
fun WorkoutsScreen(vm: AppViewModel, onStart: () -> Unit) {
    val allWorkouts by vm.repo.workouts.collectAsStateWithLifecycle()
    val settings by vm.settingsStore.settings.collectAsStateWithLifecycle()
    val sport = settings.sport
    val workouts = allWorkouts.filter { it.sport == sport }
    var editing by remember { mutableStateOf<Workout?>(null) }
    val customStrength by vm.repo.customStrength.collectAsStateWithLifecycle()
    val strengthProfile by vm.repo.strengthProfile.collectAsStateWithLifecycle()
    // Séance de renfo en cours d'édition : index (null = nouvelle) + contenu
    var editingStrength by remember { mutableStateOf<Pair<Int?, StrengthSession>?>(null) }
    var toStart by remember { mutableStateOf<StrengthSession?>(null) }
    // Suppression en attente de confirmation : nom affiché et action
    var toDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    editingStrength?.let { (idx, sess) ->
        StrengthSessionEditor(
            initial = sess,
            catalog = vm.exerciseCatalog,
            profile = strengthProfile,
            onSave = {
                vm.saveCustomStrength(idx, it)
                editingStrength = null
            },
            onCancel = { editingStrength = null },
            allowNoDay = true,
        )
        return
    }
    toStart?.let { sess ->
        StrengthStartDialog(sess, strengthProfile.painLevel, onStart = { vm.startStrength(sess, it) }, onDismiss = { toStart = null })
    }

    editing?.let { w ->
        WorkoutEditor(
            initial = w,
            onSave = {
                vm.saveWorkout(it)
                editing = null
            },
            onCancel = { editing = null },
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { ScreenHeader("Mes programmes", eyebrow = "${sport.label} · ${workouts.size} séance(s)") }
            if (workouts.isEmpty()) {
                item {
                    Text(
                        "Aucune séance de ${sport.label.lowercase()} : touche « Nouveau » pour en créer une, ou génère ton plan dans Plan › Coach.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Night.Muted,
                    )
                }
            }
            items(workouts, key = { it.id }) { w ->
                NightCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SportBadge(w.sport)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(w.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            Text(
                                "${w.steps.size} étapes" +
                                    (if (w.totalDistanceM > 0) " · ${"%.1f".format(w.totalDistanceM / 1000.0)} km" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = Night.Muted,
                            )
                        }
                        Text(formatDuration(w.totalSec), fontFamily = Display, fontWeight = FontWeight.Bold, style = NumberStyle, modifier = Modifier.padding(end = 10.dp))
                        PlayButton(onClick = {
                            vm.launchWorkout(w)
                            onStart()
                        })
                    }
                    WorkoutProfile(w, Modifier.fillMaxWidth().height(32.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        w.planWeek?.let { Pill("Plan · semaine $it") }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { editing = w }) { Icon(Icons.Filled.Edit, "Modifier", tint = Night.Muted) }
                        Box {
                            var menu by remember { mutableStateOf(false) }
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Plus", tint = Night.Muted) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (w.sport == Sport.RUNNING) "Faire sur l'elliptique" else "Faire en course") },
                                    leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) },
                                    onClick = {
                                        menu = false
                                        vm.runOnOtherSport(w)
                                        onStart()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Dupliquer") },
                                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                    onClick = {
                                        menu = false
                                        vm.saveWorkout(w.copy(id = UUID.randomUUID().toString(), name = w.name + " (copie)"))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Supprimer") },
                                    leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                    onClick = {
                                        menu = false
                                        toDelete = w.name to { vm.deleteWorkout(w.id) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            item {
                ScreenHeader("Renfo", eyebrow = "${customStrength.size} séance(s) perso", modifier = Modifier.padding(top = 12.dp)) {
                    OutlinedButton(onClick = { editingStrength = null to StrengthSession(name = "") }) {
                        Icon(Icons.Filled.Add, null)
                        Text(" Créer")
                    }
                }
            }
            if (customStrength.isEmpty()) {
                item {
                    Text(
                        "Construis ta séance à partir de la banque de 876 exercices : recherche, filtres par muscle et matériel, " +
                            "et conseils d'association en direct.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Night.Muted,
                    )
                }
            }
            itemsIndexed(customStrength) { i, sess ->
                NightCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SportBadge(null)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(sess.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            Text(
                                "${sess.exercises.size} exercices · " +
                                    sess.exercises.take(3).joinToString { it.name } + if (sess.exercises.size > 3) "…" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = Night.Muted,
                                maxLines = 2,
                            )
                        }
                        Text(
                            formatDuration(StrengthPlayer.estimatedSeconds(sess)),
                            fontFamily = Display, fontWeight = FontWeight.Bold, style = NumberStyle,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                        PlayButton(onClick = { toStart = sess })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill(
                            if (WeekPlanner.dayIndex(sess.day) >= 0) "Chaque ${sess.day.lowercase()}" else "Non planifiée",
                            if (WeekPlanner.dayIndex(sess.day) >= 0) Night.AccentText else Night.Muted,
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { editingStrength = i to sess }) { Icon(Icons.Filled.Edit, "Modifier", tint = Night.Muted) }
                        IconButton(onClick = { vm.saveCustomStrength(null, sess.copy(name = sess.name + " (copie)")) }) {
                            Icon(Icons.Filled.ContentCopy, "Dupliquer", tint = Night.Muted)
                        }
                        IconButton(onClick = { toDelete = sess.name to { vm.deleteCustomStrength(i) } }) { Icon(Icons.Filled.Delete, "Supprimer", tint = Night.Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        ExtendedFloatingActionButton(
            onClick = {
                editing = if (sport == Sport.RUNNING) {
                    Workout(
                        sport = Sport.RUNNING,
                        steps = listOf(
                            WorkoutStep("Échauffement", 600, StepMode.HR_ZONE, 2.0),
                            WorkoutStep("Bloc principal", 1200, StepMode.PACE, 360.0),
                            WorkoutStep("Retour au calme", 300, StepMode.FREE, 0.0),
                        ),
                    )
                } else {
                    Workout(
                        steps = listOf(
                            WorkoutStep("Échauffement", 300, StepMode.RESISTANCE, 3.0),
                            WorkoutStep("Effort", 600, StepMode.RESISTANCE, 8.0),
                            WorkoutStep("Retour au calme", 300, StepMode.RESISTANCE, 2.0),
                        ),
                    )
                }
            },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("Nouveau", fontWeight = FontWeight.SemiBold) },
            containerColor = Night.Accent,
            contentColor = Night.Bg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    toDelete?.let { (name, action) ->
        ConfirmDeleteDialog("Supprimer « $name » ?", "La séance sera retirée de tes programmes.", onConfirm = action, onDismiss = { toDelete = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkoutEditor(initial: Workout, onSave: (Workout) -> Unit, onCancel: () -> Unit) {
    val reorder = rememberReorderState()
    var name by remember { mutableStateOf(initial.name) }
    var steps by remember { mutableStateOf(initial.steps) }
    var repeatCount by remember { mutableStateOf("4") }
    BackHandler { onCancel() }

    fun update(i: Int, s: WorkoutStep) {
        steps = steps.toMutableList().also { it[i] = s }
    }

    val run = initial.sport == Sport.RUNNING
    var day by remember { mutableStateOf(initial.planDay) }
    val preview = initial.copy(name = name, steps = steps, planDay = day)

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Éditeur de séance", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onCancel) { Text("Annuler") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onSave(preview) }, enabled = name.isNotBlank() && steps.isNotEmpty()) { Text("Enregistrer") }
            }
        }
        item {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (initial.planWeek != null) {
            item {
                Column {
                    Text("Jour (semaine ${initial.planWeek} du plan)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        com.mathieu.madtrainer.data.WeekPlanner.DAYS.forEach { d ->
                            FilterChip(
                                selected = com.mathieu.madtrainer.data.WeekPlanner.dayIndex(day) == com.mathieu.madtrainer.data.WeekPlanner.dayIndex(d),
                                onClick = { day = d },
                                label = { Text(d.take(3)) },
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Durée totale : ${formatDuration(preview.totalSec)}", fontWeight = FontWeight.SemiBold)
                    WorkoutProfile(preview, Modifier.fillMaxWidth().height(56.dp).padding(top = 8.dp))
                }
            }
        }
        itemsIndexed(steps) { i, s ->
            StepEditor(
                index = i,
                step = s,
                count = steps.size,
                reorder = reorder,
                running = run,
                onChange = { update(i, it) },
                onDelete = { steps = steps.toMutableList().also { l -> l.removeAt(i) } },
                onSwap = { a, b -> steps = steps.swapped(a, b) },
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                OutlinedButton(
                    onClick = {
                        steps = steps + if (run) WorkoutStep("Étape ${steps.size + 1}", 300, StepMode.HR_ZONE, 2.0)
                        else WorkoutStep("Étape ${steps.size + 1}", 120, StepMode.RESISTANCE, 5.0)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, null)
                    Text("  Ajouter une étape")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            val n = repeatCount.toIntOrNull()?.coerceIn(1, 50) ?: 0
                            val block = buildList {
                                repeat(n) { k ->
                                    if (run) {
                                        add(WorkoutStep("400 m ${k + 1}", 120, StepMode.HR_ZONE, 4.0, distanceM = 400))
                                        add(WorkoutStep("Récup ${k + 1}", 90, StepMode.FREE, 0.0))
                                    } else {
                                        add(WorkoutStep("Effort ${k + 1}", 60, StepMode.RESISTANCE, 10.0))
                                        add(WorkoutStep("Récup ${k + 1}", 60, StepMode.RESISTANCE, 3.0))
                                    }
                                }
                            }
                            steps = steps + block
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Ajouter des intervalles ×") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = repeatCount,
                        onValueChange = { repeatCount = it.filter(Char::isDigit).take(2) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(80.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepEditor(
    index: Int,
    step: WorkoutStep,
    count: Int,
    reorder: ReorderState,
    running: Boolean,
    onChange: (WorkoutStep) -> Unit,
    onDelete: () -> Unit,
    onSwap: (Int, Int) -> Unit,
) {
    Card(Modifier.fillMaxWidth().reorderItem(reorder, index)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Appui long sur ⋮⋮ puis glisser pour changer l'ordre des étapes
                DragHandle(reorder, index, count, onSwap)
                Text("${index + 1}.", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = step.name,
                    onValueChange = { onChange(step.copy(name = it)) },
                    singleLine = true,
                    label = { Text("Nom de l'étape") },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Supprimer") }
            }
            val modes = if (running) {
                listOf(StepMode.PACE to "Allure", StepMode.HR_ZONE to "Zone cardio", StepMode.FREE to "Libre")
            } else {
                listOf(StepMode.RESISTANCE to "Résistance", StepMode.POWER to "Watts", StepMode.HR_ZONE to "Zone", StepMode.FREE to "Libre")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { (m, label) ->
                    FilterChip(
                        selected = step.mode == m,
                        onClick = {
                            val t = if (step.mode == m) {
                                step.target
                            } else {
                                when (m) {
                                    StepMode.POWER -> 100.0
                                    StepMode.RESISTANCE -> 5.0
                                    StepMode.PACE -> 360.0
                                    StepMode.HR_ZONE -> 2.0
                                    StepMode.FREE -> 0.0
                                }
                            }
                            onChange(step.copy(mode = m, target = t))
                        },
                        label = { Text(label) },
                    )
                }
            }
            if (running) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(step.distanceM == null, { onChange(step.copy(distanceM = null)) }, label = { Text("Durée") })
                    FilterChip(step.distanceM != null, { onChange(step.copy(distanceM = step.distanceM ?: 1000)) }, label = { Text("Distance") })
                }
            }
            if (running && step.distanceM != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        label = "Mètres",
                        value = step.distanceM,
                        onValue = { d ->
                            val pace = if (step.mode == StepMode.PACE) step.target else 390.0
                            onChange(step.copy(distanceM = d.coerceAtLeast(50), durationSec = (d / 1000.0 * pace).toInt().coerceAtLeast(10)))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    RunTargetField(step, onChange, Modifier.weight(1f))
                }
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(
                    label = "Minutes",
                    value = step.durationSec / 60,
                    onValue = { onChange(step.copy(durationSec = it * 60 + step.durationSec % 60)) },
                    modifier = Modifier.weight(1f),
                )
                NumberField(
                    label = "Secondes",
                    value = step.durationSec % 60,
                    onValue = { onChange(step.copy(durationSec = (step.durationSec / 60) * 60 + it.coerceIn(0, 59))) },
                    modifier = Modifier.weight(1f),
                )
                if (running || step.mode == StepMode.HR_ZONE) {
                    RunTargetField(step, onChange, Modifier.weight(1f))
                } else if (step.mode != StepMode.FREE) {
                    NumberField(
                        label = if (step.mode == StepMode.POWER) "Watts" else "Niveau",
                        value = step.target.toInt(),
                        onValue = { onChange(step.copy(target = it.toDouble())) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Champ numérique entier : la valeur est conservée en texte pendant la saisie. */
@Composable
internal fun NumberField(label: String, value: Int, onValue: (Int) -> Unit, modifier: Modifier = Modifier) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            text = v.filter(Char::isDigit).take(4)
            text.toIntOrNull()?.let(onValue)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

/** Consigne running : allure (m:ss) ou zone cardio (1-5). */
@Composable
private fun RunTargetField(step: WorkoutStep, onChange: (WorkoutStep) -> Unit, modifier: Modifier) {
    when (step.mode) {
        StepMode.PACE -> {
            var text by remember(step.target) { mutableStateOf(formatPace(step.target.toInt()).replace("'", ":").removeSuffix("\"")) }
            OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    text = v.filter { it.isDigit() || it == ':' }.take(5)
                    val parts = text.split(':')
                    val sec = if (parts.size == 2) {
                        val m = parts[0].toIntOrNull()
                        val s = parts[1].toIntOrNull()
                        if (m != null && s != null && s < 60) m * 60 + s else null
                    } else null
                    sec?.takeIf { it in 150..900 }?.let { onChange(step.copy(target = it.toDouble())) }
                },
                label = { Text("Allure /km (m:ss)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = modifier,
            )
        }
        StepMode.HR_ZONE -> NumberField(
            label = "Zone (1-5)",
            value = step.target.toInt(),
            onValue = { onChange(step.copy(target = it.coerceIn(1, 5).toDouble())) },
            modifier = modifier,
        )
        else -> Spacer(modifier)
    }
}
