package com.example.codingtimer

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                CodingTimerApp()
            }
        }
    }
}

data class CodingSession(
    val startTime: String,
    val endTime: String,
    val durationSeconds: Long,
    val durationHms: String
)

private const val FILE_NAME = "coding_sessions.json"
private const val GOAL_HOURS = 10_000.0

private fun nowIsoString(): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    return formatter.format(Date())
}

private fun todayDateString(): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    return formatter.format(Date())
}

private fun formatSeconds(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, secs)
}

private fun loadSessions(context: Context): MutableList<CodingSession> {
    return try {
        val jsonText = context.openFileInput(FILE_NAME).bufferedReader().use { it.readText() }
        val jsonArray = JSONArray(jsonText)
        MutableList(jsonArray.length()) { index ->
            val obj = jsonArray.getJSONObject(index)
            CodingSession(
                startTime = obj.getString("startTime"),
                endTime = obj.getString("endTime"),
                durationSeconds = obj.getLong("durationSeconds"),
                durationHms = obj.getString("durationHms")
            )
        }
    } catch (_: Exception) {
        mutableListOf()
    }
}

private fun saveSessions(context: Context, sessions: List<CodingSession>) {
    val jsonArray = JSONArray()
    sessions.forEach { session ->
        val obj = JSONObject().apply {
            put("startTime", session.startTime)
            put("endTime", session.endTime)
            put("durationSeconds", session.durationSeconds)
            put("durationHms", session.durationHms)
        }
        jsonArray.put(obj)
    }

    context.openFileOutput(FILE_NAME, Context.MODE_PRIVATE).bufferedWriter().use {
        it.write(jsonArray.toString(2))
    }
}

private fun totalSeconds(sessions: List<CodingSession>): Long {
    return sessions.sumOf { it.durationSeconds }
}

private fun todaySeconds(sessions: List<CodingSession>): Long {
    val today = todayDateString()
    return sessions
        .filter { it.startTime.startsWith(today) }
        .sumOf { it.durationSeconds }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodingTimerApp() {
    val context = LocalContext.current
    val sessions = remember { mutableStateListOf<CodingSession>().apply { addAll(loadSessions(context)) } }

    var isRunning by rememberSaveable { mutableStateOf(false) }
    var startTimeIso by rememberSaveable { mutableStateOf<String?>(null) }
    var startTimestampMillis by rememberSaveable { mutableLongStateOf(0L) }
    var elapsedSeconds by rememberSaveable { mutableLongStateOf(0L) }

    LaunchedEffect(isRunning, startTimestampMillis) {
        while (isRunning) {
            elapsedSeconds = (System.currentTimeMillis() - startTimestampMillis) / 1000
            delay(1000)
        }
    }

    val allSeconds = totalSeconds(sessions)
    val todayTotal = todaySeconds(sessions)
    val allHours = allSeconds / 3600.0
    val remainingHours = (GOAL_HOURS - allHours).coerceAtLeast(0.0)
    val progress = (allHours / GOAL_HOURS).coerceIn(0.0, 1.0)

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("⏱️ Таймер кодинга") })
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Мини-приложение для учета времени кодинга и движения к 10 000 часам мастерства.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            val nowIso = nowIsoString()
                            isRunning = true
                            startTimeIso = nowIso
                            startTimestampMillis = System.currentTimeMillis()
                            elapsedSeconds = 0L
                        },
                        enabled = !isRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🚀 Начать работу")
                    }

                    Button(
                        onClick = {
                            val start = startTimeIso ?: return@Button
                            val duration = ((System.currentTimeMillis() - startTimestampMillis) / 1000).coerceAtLeast(0)
                            val newSession = CodingSession(
                                startTime = start,
                                endTime = nowIsoString(),
                                durationSeconds = duration,
                                durationHms = formatSeconds(duration)
                            )
                            sessions.add(0, newSession)
                            saveSessions(context, sessions)

                            isRunning = false
                            startTimeIso = null
                            startTimestampMillis = 0L
                            elapsedSeconds = 0L
                        },
                        enabled = isRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🌿 Пойти отдыхать")
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Текущая сессия", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Прошло времени: ${if (isRunning) formatSeconds(elapsedSeconds) else "00:00:00"}")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            if (isRunning) {
                                "Сессия идет с $startTimeIso"
                            } else {
                                "Сейчас ты отдыхаешь или готовишься к новой сессии."
                            }
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Статистика", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Сегодня: ${formatSeconds(todayTotal)}")
                        Text("Всего: ${formatSeconds(allSeconds)}")
                        Text("До 10 000 часов: ${"%.2f".format(remainingHours)} ч")
                        Text("Прогресс: ${"%.4f".format(progress * 100)}%")
                    }
                }
            }

            item {
                Text("История сессий", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (sessions.isEmpty()) {
                item {
                    Text("Пока нет ни одной сохраненной сессии.")
                }
            } else {
                items(sessions) { session ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Дата: ${session.startTime.take(10)}", fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Старт: ${session.startTime.replace('T', ' ')}")
                            Text("Финиш: ${session.endTime.replace('T', ' ')}")
                            Text("Длительность: ${session.durationHms}")
                            Text("Секунды: ${session.durationSeconds}")
                        }
                    }
                }
            }

            item {
                HorizontalDivider()
            }

            item {
                Text("Вот так будет храниться хроника:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = buildString {
                        append("[\n")
                        sessions.forEachIndexed { index, session ->
                            append("  { startTime: ${session.startTime}, endTime: ${session.endTime}, durationSeconds: ${session.durationSeconds}, durationHms: ${session.durationHms} }")
                            if (index != sessions.lastIndex) append(",")
                            append("\n")
                        }
                        append("]")
                    }
                )
            }
        }
    }
}
