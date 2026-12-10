package com.example.vocabmaster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vocabmaster.*
import com.example.vocabmaster.data.WordRepository

// ===================== חיפוש =====================

@Composable
fun SearchScreen(vm: VocabVM, speaker: Speaker) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.tick
    var cat by rememberSaveable { mutableStateOf(WordRepository.ALL) }
    var lvl by rememberSaveable { mutableIntStateOf(-1) }
    val q = vm.query.trim()
    val results = remember(q, cat, lvl, vm.tick) {
        vm.repo.words.filter {
            (cat == WordRepository.ALL || it.category == cat) &&
                (lvl < 0 || vm.store.level(it.en) == lvl) &&
                (q.isEmpty() || it.en.contains(q, true) || it.he.contains(q) || it.he.replace("־", " ").replace("״", "\"").contains(q.replace("־", " ")))
        }.sortedWith(compareBy({ if (q.isNotEmpty() && it.en.startsWith(q, true)) 0 else 1 }, { it.en.lowercase() }))
    }
    Column(Modifier.fillMaxSize()) {
        TabHeader("חיפוש")
        OutlinedTextField(
            value = vm.query, onValueChange = { vm.query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("חפש מתוך ${vm.repo.words.size} מילים") }, singleLine = true, shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (vm.query.isNotEmpty()) IconButton(onClick = { vm.query = "" }) { Icon(Icons.Default.Close, "נקה") } }
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(WordRepository.ALL) + vm.repo.categories, key = { it }) { c ->
                FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text("${WordRepository.emoji(c)} $c") })
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val names = listOf("כל הרמות", "חדשות", "קשות", "בלמידה", "נלמדו")
            items(names.size) { i -> FilterChip(selected = lvl == i - 1, onClick = { lvl = i - 1 }, label = { Text(names[i]) }) }
        }
        Spacer(Modifier.height(6.dp))
        if (results.isEmpty()) EmptyState("לא נמצאו מילים", "נסה חיפוש אחר או קטגוריה אחרת", Icons.Default.Search)
        else LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "count") { Text("${results.size} מילים", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            items(results, key = { it.en }) { WordRow(it, vm, speaker) }
        }
    }
}

// ===================== מועדפים =====================

@Composable
fun FavoritesScreen(vm: VocabVM, speaker: Speaker) {
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    val fav = vm.store.favorites(vm.repo.words)
    Column(Modifier.fillMaxSize()) {
        TabHeader("מועדפים")
        if (fav.isEmpty()) EmptyState("עדיין אין מועדפים", "סמן מילים בלב, בכרטיסיות או בחיפוש, והן יופיעו כאן")
        else {
            Button(
                onClick = { vm.startLearn(fav, "המועדפים שלי") },
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)
            ) { Icon(Icons.Default.Style, null); Spacer(Modifier.width(8.dp)); Text("תרגל ${fav.size} מועדפים") }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(fav, key = { it.en }) { WordRow(it, vm, speaker) }
            }
        }
    }
}

// ===================== התקדמות =====================

@Composable
fun StatsScreen(vm: VocabVM) {
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    val s = vm.store; val words = vm.repo.words
    val attempts = s.attempts(); val ok = s.successes()
    val acc = if (attempts == 0) 0 else ok * 100 / attempts
    val weak = s.weakWords(words).take(8)
    val learned = s.learnedCount(words)
    val week = s.lastDays(7)
    val counts = s.levelCounts(words)
    val letters = listOf("ב", "ג", "ד", "ה", "ו", "ש", "א")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        TabHeader("ההתקדמות שלי")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // כרטיס ראשי
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Indigo, Violet)))) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { learned.toFloat() / words.size }, modifier = Modifier.size(96.dp), strokeWidth = 10.dp,
                            color = Amber, trackColor = Color.White.copy(alpha = 0.25f)
                        )
                        Text("${learned * 100 / words.size}%", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    }
                    Spacer(Modifier.width(18.dp))
                    Column {
                        Text("$learned מילים נלמדו", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                        Text("מתוך ${words.size} במאגר", color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.height(6.dp))
                        Text("🔥 רצף ${s.streak()} · שיא ${s.bestStreak()}", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("דיוק בחידונים", "$acc%", Modifier.weight(1f))
                StatCard("תרגולים היום", "${s.todayCount()}/${vm.goal}", Modifier.weight(1f), Success)
                StatCard("סה״כ תרגולים", "${s.reviews()}", Modifier.weight(1f), Amber)
            }

            // 7 ימים אחרונים
            Text("7 ימים אחרונים", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Card(shape = RoundedCornerShape(24.dp), colors = cardColors(), elevation = cardElevation()) {
                val maxV = maxOf(vm.goal, week.maxOf { it.second }, 1)
                Row(Modifier.fillMaxWidth().padding(16.dp).height(150.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    week.forEach { (d, c) ->
                        val h = (100f * c / maxV).coerceAtLeast(4f)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text("$c", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier.width(28.dp).height(h.dp).clip(RoundedCornerShape(10.dp))
                                    .background(if (c >= vm.goal) Success else if (c > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(letters[d.dayOfWeek.value - 1], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // רמות שליטה
            Text("רמת שליטה", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Card(shape = RoundedCornerShape(24.dp), colors = cardColors(), elevation = cardElevation()) {
                val colors = listOf(Color(0xFF9CA3AF), Danger, Amber, Success)
                val names = listOf("חדשות", "קשות", "בלמידה", "נלמדו")
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(120.dp)) {
                        val total = counts.sum().coerceAtLeast(1)
                        val stroke = 22.dp.toPx()
                        var start = -90f
                        counts.forEachIndexed { i, c ->
                            val sweep = 360f * c / total
                            if (c > 0) drawArc(
                                color = colors[i], startAngle = start, sweepAngle = sweep, useCenter = false,
                                topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke),
                                style = Stroke(width = stroke)
                            )
                            start += sweep
                        }
                    }
                    Spacer(Modifier.width(24.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        names.forEachIndexed { i, n ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(colors[i]))
                                Spacer(Modifier.width(10.dp))
                                Text("$n · ${counts[i]}")
                            }
                        }
                    }
                }
            }

            Text("לפי קטגוריה", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Card(shape = RoundedCornerShape(24.dp), colors = cardColors(), elevation = cardElevation()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    vm.repo.categories.forEach { c ->
                        val l = vm.repo.inCategory(c); val n = s.learnedCount(l)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${WordRepository.emoji(c)} $c"); Text("$n/${l.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            LinearProgressIndicator(
                                progress = { n.toFloat() / l.size }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                color = catGradient(c)[0], trackColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
            if (weak.isNotEmpty()) {
                Text("המילים הקשות שלי", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                Card(shape = RoundedCornerShape(24.dp), colors = cardColors(), elevation = cardElevation()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        weak.forEach { w ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(w.en, fontWeight = FontWeight.Bold); Text(w.he, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(onClick = { vm.startWeak() }, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) { Text("תרגל אותן עכשיו") }
                    }
                }
            }
        }
    }
}

// ===================== הגדרות =====================

@Composable
fun SettingsScreen(vm: VocabVM) {
    var confirm by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val exporter = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportData().toByteArray(Charsets.UTF_8)) } != null
            } catch (_: Exception) { false }
            android.widget.Toast.makeText(ctx, if (ok) "ההתקדמות יוצאה בהצלחה" else "הייצוא נכשל", android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val importer = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val ok = try {
                val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                text != null && vm.importData(text)
            } catch (_: Exception) { false }
            android.widget.Toast.makeText(ctx, if (ok) "ההתקדמות שוחזרה בהצלחה" else "הקובץ לא תקין, לא בוצע שינוי", android.widget.Toast.LENGTH_LONG).show()
        }
    }
    ScreenScaffold("הגדרות", onBack = { vm.screen = Screen.HOME }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SettingsCard("מראה") {
                ChipRow(listOf("לפי המערכת", "בהיר", "כהה"), vm.themeMode) { vm.setTheme(it) }
            }
            SettingsCard("יעד יומי (תרגולים)") {
                val goals = listOf(10, 20, 30, 50, 100)
                ChipRow(goals.map { "$it" }, goals.indexOf(vm.goal)) { vm.updateGoal(goals[it]) }
            }
            SettingsCard("אורך סבב") {
                val ll = listOf(10, 20, 30, 50)
                Text("כרטיסיות בכל סבב לימוד", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                ChipRow(ll.map { "$it" }, ll.indexOf(vm.learnLen)) { vm.updateLearnLen(ll[it]) }
                val ql = listOf(10, 20, 30)
                Text("שאלות בכל חידון", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                ChipRow(ql.map { "$it" }, ql.indexOf(vm.quizLen)) { vm.updateQuizLen(ql[it]) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("דלג על מילים שכבר נלמדו", Modifier.weight(1f))
                    Switch(checked = vm.skipLearned, onCheckedChange = { vm.updateSkipLearned(it) })
                }
            }
            SettingsCard("קול") {
                val rates = listOf(0.7f, 0.9f, 1.1f)
                Text("מהירות הקראה", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                ChipRow(listOf("איטית", "רגילה", "מהירה"), rates.indexOfFirst { it >= vm.rate - 0.01f }.coerceAtLeast(0)) { vm.updateRate(rates[it]) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("השמעה אוטומטית בכרטיסיות", Modifier.weight(1f))
                    Switch(checked = vm.autoSpeak, onCheckedChange = { vm.updateAutoSpeak(it) })
                }
            }
            SettingsCard("כיוון כרטיסיות") {
                ChipRow(listOf("אנגלית ← עברית", "עברית ← אנגלית"), if (vm.heFirst) 1 else 0) { if ((it == 1) != vm.heFirst) vm.toggleDirection() }
            }
            SettingsCard("נתונים") {
                OutlinedButton(onClick = { exporter.launch("lingofy-progress-${java.time.LocalDate.now()}.json") }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Upload, null); Spacer(Modifier.width(8.dp)); Text("ייצוא התקדמות לקובץ")
                }
                OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text("ייבוא התקדמות מקובץ")
                }
                OutlinedButton(onClick = { confirm = true }, Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)) {
                    Icon(Icons.Default.DeleteForever, null); Spacer(Modifier.width(8.dp)); Text("איפוס כל ההתקדמות")
                }
                Text("הכול נשמר רק במכשיר ועובד בלי אינטרנט.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Text("Lingofy · גרסה 2.7", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("לאפס את ההתקדמות?") },
        text = { Text("כל ההתקדמות, המועדפים והרצף יימחקו. אי אפשר לבטל. מומלץ לייצא קודם גיבוי לקובץ.") },
        confirmButton = { TextButton(onClick = { vm.reset(); confirm = false }) { Text("איפוס", color = Danger) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("ביטול") } }
    )
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = cardColors(), elevation = cardElevation()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ChipRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, l -> FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(l) }) }
    }
}
