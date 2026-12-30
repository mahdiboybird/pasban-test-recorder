package com.mahdiboybird.pasbantestrecorder

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale
import com.mahdiboybird.pasbantestrecorder.data.FileRecordInfo
import com.mahdiboybird.pasbantestrecorder.data.StorageManager
import com.mahdiboybird.pasbantestrecorder.model.AppMode
import com.mahdiboybird.pasbantestrecorder.service.RecorderService
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

class MainActivity : ComponentActivity() {
    
    private var service: RecorderService? = null
    private var serviceStatus by mutableStateOf<AppMode>(AppMode.IDLE)
    private var isBound by mutableStateOf(false)
    
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, binder: IBinder) {
            val localBinder = binder as RecorderService.LocalBinder
            service = localBinder.getService()
            isBound = true
            
            // مشاهده وضعیت سرویس
            service?.let { svc ->
                MainScope().launch {
                    svc.status.collect { status ->
                        serviceStatus = status.mode
                    }
                }
            }
        }
        
        override fun onServiceDisconnected(arg0: ComponentName) {
            service = null
            isBound = false
        }
    }
    
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // اگر foreground location گرفته شد، حالا background رو بگیر
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (fineGranted) {
            requestBackgroundLocation()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        setContent {
            MaterialTheme {
                MainScreen(
                    currentMode = serviceStatus,
                    onStartRecording = { filename ->
                        RecorderService.startRecording(this@MainActivity, filename)
                    },
                    onStopRecording = {
                        RecorderService.stopRecording(this@MainActivity)
                    },
                    onStartPlayback = { filePath, interval ->
                        RecorderService.startPlayback(this@MainActivity, filePath, interval)
                    },
                    onStopPlayback = {
                        RecorderService.stopPlayback(this@MainActivity)
                    },
                    onRequestPermissions = {
                        requestPermissions()
                    }
                )
            }
        }
    }
    
    override fun onStart() {
        super.onStart()
        Intent(this, RecorderService::class.java).also {
            bindService(it, connection, Context.BIND_AUTO_CREATE)
        }
    }
    
    override fun onStop() {
        super.onStop()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
    }
    
    @OptIn(ExperimentalPermissionsApi::class)
    private fun requestPermissions() {
        // مرحله ۱: درخواست مجوزهای foreground (بدون background!)
        val foregroundPermissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS
        )
        
        val toRequest = foregroundPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        } else {
            // اگر foreground گرفته شده، حالا background رو جداگانه بگیر
            requestBackgroundLocation()
        }
    }
    
    /**
     * درخواست مجوز Background Location به صورت جداگانه
     * Android 11+ اجازه نمی‌دهد همراه با foreground در یک درخواست باشد
     */
    private fun requestBackgroundLocation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                // باید جداگانه درخواست شود
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun MainScreen(
    currentMode: AppMode,
    onStartRecording: (String?) -> Unit,
    onStopRecording: () -> Unit,
    onStartPlayback: (String, Int) -> Unit,
    onStopPlayback: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    
    val permissionsState = rememberMultiplePermissionsState(
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS
        )
    )
    
    // بررسی مجوزها در شروع
    DisposableEffect(Unit) {
        if (!permissionsState.allPermissionsGranted) {
            onRequestPermissions()
        }
        onDispose {}
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pasban Test Recorder") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = "ضبط") },
                    label = { Text("ضبط") },
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "پخش") },
                    label = { Text("پخش") },
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Folder, contentDescription = "فایل‌ها") },
                    label = { Text("فایل‌ها") },
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Settings, contentDescription = "تنظیمات") },
                    label = { Text("تنظیمات") },
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            when (selectedTab) {
                0 -> RecordingTab(
                    currentMode = currentMode,
                    onStartRecording = onStartRecording,
                    onStopRecording = onStopRecording,
                    hasPermissions = permissionsState.allPermissionsGranted
                )
                1 -> PlaybackTab(
                    currentMode = currentMode,
                    onStartPlayback = onStartPlayback,
                    onStopPlayback = onStopPlayback
                )
                2 -> FilesTab()
                3 -> SettingsTab()
            }
        }
    }
}

@Composable
fun RecordingTab(
    currentMode: AppMode,
    onStartRecording: (String?) -> Unit,
    onStopRecording: () -> Unit,
    hasPermissions: Boolean
) {
    var customFilename by remember { mutableStateOf("") }
    
    Text(
        text = "حالت ضبط",
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
    
    Spacer(modifier = Modifier.height(24.dp))
    
    if (!hasPermissions) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "⚠️ مجوزهای موقعیت لازم است",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFE65100)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "برای ضبط موقعیت، باید مجوزهای دسترسی به موقعیت را بدهید.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when (currentMode) {
                AppMode.RECORDING -> Color(0xFFFFEBEE)
                else -> MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = when (currentMode) {
                    AppMode.RECORDING -> "🔴 در حال ضبط..."
                    AppMode.PLAYBACK -> "▶️ در حال پخش است"
                    else -> "⏸️ آماده ضبط"
                },
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (currentMode == AppMode.RECORDING) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            if (currentMode != AppMode.RECORDING) {
                OutlinedTextField(
                    value = customFilename,
                    onValueChange = { customFilename = it },
                    label = { Text("نام فایل (اختیاری)") },
                    placeholder = { Text("خالی بگذارید تا خودکار ساخته شود") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = currentMode == AppMode.IDLE
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = { onStartRecording(customFilename.ifBlank { null }) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = currentMode == AppMode.IDLE && hasPermissions
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("شروع ضبط")
                }
            } else {
                Button(
                    onClick = { onStopRecording() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD32F2F)
                    )
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("توقف ضبط")
                }
            }
        }
    }
    
    Spacer(modifier = Modifier.height(24.dp))
    
    Text(
        text = """
            راهنما:
            1. دکمه "شروع ضبط" را بزنید
            2. مسیر واقعی را طی کنید و QR کدها را با اپ پاسبان اسکن کنید
            3. پس از پایان، "توقف ضبط" را بزنید
            
            تمام موقعیت‌ها و QR کدها در فایل JSON ذخیره می‌شوند.
        """.trimIndent(),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun PlaybackTab(
    currentMode: AppMode,
    onStartPlayback: (String, Int) -> Unit,
    onStopPlayback: () -> Unit
) {
    val context = LocalContext.current
    val storageManager = remember { StorageManager(context) }
    var selectedFile by remember { mutableStateOf<String?>(null) }
    var intervalMinutes by remember { mutableStateOf(50) }
    
    val recordings = remember { mutableStateOf<List<FileRecordInfo>>(emptyList()) }
    
    DisposableEffect(Unit) {
        recordings.value = storageManager.listRecordings()
        onDispose {}
    }
    
    Text(
        text = "حالت پخش",
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
    
    Spacer(modifier = Modifier.height(24.dp))
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when (currentMode) {
                AppMode.PLAYBACK -> Color(0xFFE8F5E9)
                else -> MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = when (currentMode) {
                    AppMode.PLAYBACK -> "▶️ در حال پخش خودکار..."
                    AppMode.RECORDING -> "🔴 در حال ضبط است"
                    else -> "⏸️ آماده پخش"
                },
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (currentMode == AppMode.PLAYBACK) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            if (recordings.value.isEmpty()) {
                Text(
                    text = "هیچ فایل ضبط‌شده‌ای وجود ندارد",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "انتخاب فایل:",
                    style = MaterialTheme.typography.titleMedium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                recordings.value.forEach { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { selectedFile = file.path },
                            modifier = Modifier.weight(1f),
                            enabled = currentMode == AppMode.IDLE
                        ) {
                            Column {
                                Text(file.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${file.formattedDate()} • ${file.formattedSize()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                        }
                        
                        if (selectedFile == file.path) {
                            Text(
                                text = "✓ انتخاب شد",
                                color = Color.Green,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "فاصله زمانی (دقیقه):",
                style = MaterialTheme.typography.titleMedium
            )
            
            OutlinedTextField(
                value = intervalMinutes.toString(),
                onValueChange = { 
                    intervalMinutes = it.toIntOrNull() ?: 50 
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = currentMode == AppMode.IDLE
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            if (currentMode != AppMode.PLAYBACK) {
                Button(
                    onClick = { 
                        selectedFile?.let { file ->
                            onStartPlayback(file, intervalMinutes)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedFile != null && currentMode == AppMode.IDLE
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("شروع پخش خودکار")
                }
            } else {
                Button(
                    onClick = { onStopPlayback() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD32F2F)
                    )
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("توقف پخش")
                }
            }
        }
    }
    
    Spacer(modifier = Modifier.height(24.dp))
    
    Text(
        text = """
            راهنما:
            1. یک فایل ضبط‌شده انتخاب کنید
            2. فاصله زمانی را تنظیم کنید (پیش‌فرض: ۵۰ دقیقه)
            3. "شروع پخش" را بزنید
            
            برنامه به صورت خودکار لوکیشن فیک ست می‌کند و داده‌ها را تکرار می‌کند.
            ⚠️ باید اپ را به عنوان Mock Location app در Developer Options انتخاب کرده باشید.
        """.trimIndent(),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun FilesTab() {
    Text(
        text = "فایل‌های ضبط‌شده",
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
    
    Spacer(modifier = Modifier.height(24.dp))
    
    Text(
        text = "این بخش به زودی اضافه می‌شود...",
        style = MaterialTheme.typography.bodyLarge,
        color = Color.Gray,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
}

@Composable
fun SettingsTab() {
    Text(
        text = "تنظیمات",
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
    
    Spacer(modifier = Modifier.height(24.dp))
    
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "فعال‌سازی Mock Location",
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = """
                    1. به Settings → About Phone بروید
                    2. ۷ بار روی Build Number ضربه بزنید
                    3. به Settings → System → Developer Options بروید
                    4. گزینه "Select mock location app" را پیدا کنید
                    5. Pasban Test Recorder را انتخاب کنید
                """.trimIndent(),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
