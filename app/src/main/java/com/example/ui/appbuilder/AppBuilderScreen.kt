package com.example.ui.appbuilder

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.repository.AppBuilderResult
import com.example.ui.theme.FontCatalog
import com.example.ui.theme.SunsetOrange
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBuilderScreen(
    viewModel: AppBuilderViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("Mere liye ek Calculator App banao") }
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("AI App Builder") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe the App to Build") },
                placeholder = { Text("e.g., Mere liye ek Calculator App banao") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_builder_prompt")
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Mere liye ek Calculator App banao" to "Calculator",
                    "Ek Daily Todo List App banao" to "Todo App",
                    "Pomodoro Focus Timer App banao" to "Focus Timer",
                    "Unit Converter Km to Miles App banao" to "Converter",
                    "Tally Tasbeeh / Habit Counter banao" to "Counter"
                ).forEach { (preset, label) ->
                    FilterChip(
                        selected = prompt == preset,
                        onClick = { prompt = preset },
                        label = { Text(label) }
                    )
                }
            }

            Button(
                onClick = { viewModel.buildApp(prompt) },
                enabled = uiState !is UiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("app_builder_build_btn")
            ) {
                Icon(Icons.Filled.Build, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (uiState is UiState.Loading) "Generating Code & Preview..." else "Build App Code + Design")
            }

            when (val state = uiState) {
                is UiState.Loading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = SunsetOrange)
                        Spacer(Modifier.width(10.dp))
                        Text("Architecting Jetpack Compose UI & Kotlin logic...")
                    }
                }
                is UiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_builder_error_banner")
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val app = state.data
                    Text(app.appTitle, style = MaterialTheme.typography.titleLarge, color = SunsetOrange)
                    Text(app.tagline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Live Preview") })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Kotlin Code") })
                    }

                    if (selectedTab == 0) {
                        InteractivePhonePreview(app = app)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("App Code", app.kotlinCode))
                                        Toast.makeText(context, "Code copied!", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Code")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, app.kotlinCode)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Generated App Code"))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                            Surface(
                                color = Color(0xFF0B0414),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                            ) {
                                Text(
                                    text = app.kotlinCode,
                                    fontFamily = FontCatalog.JetBrainsMono,
                                    fontSize = 12.sp,
                                    color = Color(0xFFE9D5FF),
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun InteractivePhonePreview(app: AppBuilderResult) {
    val accentColor = remember(app.primaryHex) {
        runCatching { Color(android.graphics.Color.parseColor(app.primaryHex)) }.getOrDefault(SunsetOrange)
    }
    val bgColor = remember(app.surfaceHex) {
        runCatching { Color(android.graphics.Color.parseColor(app.surfaceHex)) }.getOrDefault(Color(0xFF160C2E))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(bgColor)
            .border(3.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(30.dp))
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mock phone notch bar
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.25f))
                    .align(Alignment.CenterHorizontally)
            )

            Text(
                text = app.appTitle,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            when (app.templateType.uppercase()) {
                "CALCULATOR" -> InteractiveCalculatorPreview(accentColor)
                "TODO" -> InteractiveTodoPreview(accentColor, app.actionLabels)
                "TIMER" -> InteractiveTimerPreview(accentColor)
                "CONVERTER" -> InteractiveConverterPreview(accentColor)
                "QUIZ" -> InteractiveQuizPreview(accentColor)
                else -> InteractiveCounterPreview(accentColor)
            }
        }
    }
}

@Composable
private fun InteractiveCalculatorPreview(accent: Color) {
    var display by remember { mutableStateOf("0") }
    var firstOperand by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetNext by remember { mutableStateOf(false) }

    fun pressDigit(d: String) {
        display = if (resetNext || display == "0") {
            resetNext = false
            d
        } else {
            display + d
        }
    }

    fun applyOp(op: String) {
        firstOperand = display.toDoubleOrNull() ?: 0.0
        pendingOp = op
        resetNext = true
    }

    fun evaluate() {
        val a = firstOperand ?: return
        val b = display.toDoubleOrNull() ?: 0.0
        val res = when (pendingOp) {
            "+" -> a + b
            "-" -> a - b
            "×" -> a * b
            "÷" -> if (b != 0.0) a / b else Double.NaN
            else -> b
        }
        display = if (res.isNaN()) "Error" else if (res % 1.0 == 0.0) res.toLong().toString() else "%.4f".format(res).trimEnd('0').trimEnd('.')
        firstOperand = null
        pendingOp = null
        resetNext = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(16.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(
                text = display,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
        }
        val rows = listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "-"),
            listOf("C", "0", "=", "+")
        )
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val isOp = key in listOf("÷", "×", "-", "+", "=")
                    Button(
                        onClick = {
                            when (key) {
                                "C" -> {
                                    display = "0"
                                    firstOperand = null
                                    pendingOp = null
                                }
                                "=" -> evaluate()
                                "+", "-", "×", "÷" -> applyOp(key)
                                else -> pressDigit(key)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOp) accent else Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(key, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveTodoPreview(accent: Color, initialLabels: List<String>) {
    val items = remember {
        mutableStateListOf<Pair<String, Boolean>>().apply {
            val seed = initialLabels.ifEmpty { listOf("Record Reel", "Edit 9:16 Video", "Publish on Instagram") }
            seed.forEach { add(it to false) }
        }
    }
    var newTask by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newTask,
                onValueChange = { newTask = it },
                placeholder = { Text("New task...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (newTask.isNotBlank()) {
                        items.add(newTask.trim() to false)
                        newTask = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text("Add")
            }
        }
        items.forEachIndexed { idx, (label, done) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = done,
                    onCheckedChange = { items[idx] = label to it }
                )
                Text(label, color = Color.White, modifier = Modifier.weight(1f))
                if (done) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accent)
            }
        }
    }
}

@Composable
private fun InteractiveTimerPreview(accent: Color) {
    var secondsLeft by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        if (secondsLeft == 0) running = false
    }

    val mm = secondsLeft / 60
    val ss = secondsLeft % 60
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "%02d:%02d".format(mm, ss),
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { running = !running },
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(if (running) "Pause" else "Start")
            }
            OutlinedButton(onClick = {
                running = false
                secondsLeft = 25 * 60
            }) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Text("Reset")
            }
        }
    }
}

@Composable
private fun InteractiveConverterPreview(accent: Color) {
    var kmInput by remember { mutableStateOf("10") }
    val km = kmInput.toDoubleOrNull() ?: 0.0
    val miles = km * 0.621371
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = kmInput,
            onValueChange = { kmInput = it },
            label = { Text("Kilometers (km)") },
            modifier = Modifier.fillMaxWidth()
        )
        Card(colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.2f)), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "%.2f Miles".format(miles),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun InteractiveQuizPreview(accent: Color) {
    var score by remember { mutableIntStateOf(0) }
    var answered by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Q: Which AI powers Himanshu AI?", color = Color.White, style = MaterialTheme.typography.titleMedium)
        listOf("Gemini AI", "Legacy Bot", "Static Script").forEach { option ->
            OutlinedButton(
                onClick = {
                    if (!answered) {
                        if (option == "Gemini AI") score++
                        answered = true
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(option, color = Color.White)
            }
        }
        Text("Score: $score / 1", color = accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InteractiveCounterPreview(accent: Color) {
    var count by remember { mutableIntStateOf(0) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("$count", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { if (count > 0) count-- }) { Text("-1") }
            Button(
                onClick = { count++ },
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) { Text("+1 Tap") }
            OutlinedButton(onClick = { count = 0 }) { Text("Reset") }
        }
    }
}
