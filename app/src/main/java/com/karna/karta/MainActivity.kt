package com.karna.karta

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karna.karta.ui.theme.KartaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            KartaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    KartaApp(intent = intent)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KartaApp(intent: Intent?) {
    var linkText by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("recipes") }
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    // Tag options matching your Google Sheets tabs
    val tagOptions = listOf("recipes", "tips", "remedies", "products", "brands")

    // Handle shared text from other apps
    LaunchedEffect(intent) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                linkText = sharedText
                statusMessage = "Link received from share!"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // App Header
//        Card(
//            modifier = Modifier.fillMaxWidth(),
//            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
//        ) {
//            Column(
//                modifier = Modifier.padding(20.dp),
//                horizontalAlignment = Alignment.CenterHorizontally
//            ) {
//                Text(
//                    text = "📖 Karta",
//                    fontSize = 28.sp,
//                    fontWeight = FontWeight.Bold,
//                    color = MaterialTheme.colorScheme.onPrimaryContainer
//                )
//                Text(
//                    text = "Link Collector",
//                    fontSize = 16.sp,
//                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
//                )
//            }
//        }

        Spacer(modifier = Modifier.height(8.dp))

        // Link Input Field
        OutlinedTextField(
            value = linkText,
            onValueChange = { linkText = it },
            label = { Text("Enter or paste link") },
            placeholder = { Text("https://example.com") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            singleLine = true
        )

        // Tag Selection Dropdown
        ExposedDropdownMenuBox(
            expanded = isDropdownExpanded,
            onExpandedChange = { isDropdownExpanded = it },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedTag,
                onValueChange = { },
                readOnly = true,
                label = { Text("Select category") },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null
                    )
                },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = isDropdownExpanded,
                onDismissRequest = { isDropdownExpanded = false }
            ) {
                tagOptions.forEach { tag ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${getTagEmoji(tag)} ${tag.capitalize()}",
                                fontSize = 16.sp
                            )
                        },
                        onClick = {
                            selectedTag = tag
                            isDropdownExpanded = false
                        }
                    )
                }
            }
        }

        // Save Button
        Button(
            onClick = {
                if (linkText.isNotBlank()) {
                    coroutineScope.launch {
                        saveLink(linkText, selectedTag) { message, success ->
                            statusMessage = message
                            if (success) {
                                linkText = ""
                            }
                            isLoading = false
                        }
                    }
                    isLoading = true
                    statusMessage = "Saving link..."
                } else {
                    statusMessage = "Please enter a link first!"
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = !isLoading && linkText.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = if (isLoading) "Saving..." else "Save Link",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Status Message
        if (statusMessage.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (statusMessage.contains("Error") || statusMessage.contains("failed"))
                        MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    text = statusMessage,
                    modifier = Modifier.padding(16.dp),
                    color = if (statusMessage.contains("Error") || statusMessage.contains("failed"))
                        MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Instructions
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "💡 How to use:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• Enter a link manually, or\n• Share any link from other apps to Karta\n• Select a category and save!",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    lineHeight = 18.sp
                )
            }
        }
    }
}

fun getTagEmoji(tag: String): String {
    return when (tag) {
        "recipes" -> "🍳"
        "tips" -> "💡"
        "remedies" -> "🌿"
        "products" -> "📦"
        "brands" -> "🏷️"
        else -> "🔗"
    }
}

suspend fun saveLink(link: String, tag: String, callback: (String, Boolean) -> Unit) {
    withContext(Dispatchers.IO) {
        try {
            // Replace with your actual Google Apps Script Web App URL
            val webAppUrl = "https://script.google.com/macros/s/AKfycbz_ltTcTSrQx32AxR6O3NRw3Cbwts2jHi7Rok9N1xp1nGRDw0lrA6QbfkGYTtcIRJY9ow/exec"

            val url = URL(webAppUrl)
            val connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true

            // Create JSON payload
            val jsonPayload = JSONObject().apply {
                put("link", link)
                put("tag", tag)
            }

            // Send the request
            connection.outputStream.use { outputStream ->
                outputStream.write(jsonPayload.toString().toByteArray())
            }

            // Read the response
            val responseCode = connection.responseCode
            val response = if (responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()?.use { it.readText() } ?: "Unknown error"
            }

            withContext(Dispatchers.Main) {
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val timestamp = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date())
                    callback("✅ Saved to ${tag.capitalize()} at $timestamp", true)
                } else {
                    callback("❌ Error: $response", false)
                }
            }

        } catch (e: Exception) {
            Log.e("Karta", "Error saving link", e)
            withContext(Dispatchers.Main) {
                callback("❌ Network error: ${e.localizedMessage}", false)
            }
        }
    }
}