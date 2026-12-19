package com.enoogo.tapstamp.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.enoogo.tapstamp.BuildConfig
import com.enoogo.tapstamp.R

private const val REPOSITORY = "https://github.com/Enoogo/Tapstamp"

@Composable
internal fun TapstampMark(modifier: Modifier, description: String? = null) {
    Box(modifier.clip(RoundedCornerShape(24)).background(Color(0xFF0F3E46)),
        contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_symbol), description, Modifier.fillMaxSize(0.82f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("About") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), "Back")
                }
            },
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            TapstampMark(Modifier.size(128.dp))
            Spacer(Modifier.height(20.dp))
            Text("Tapstamp", style = MaterialTheme.typography.headlineLarge)
            Text("time stamped log", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            Text("© 2026 Enoogo", style = MaterialTheme.typography.bodyMedium)
            TextButton(
                modifier = Modifier.testTag("repository_link"),
                onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, REPOSITORY.toUri()))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                Text("github.com/Enoogo/Tapstamp")
                Spacer(Modifier.width(6.dp))
                Icon(painterResource(R.drawable.ic_open_in_new), null, Modifier.size(16.dp))
            }
            Spacer(Modifier.weight(2f))
            Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
