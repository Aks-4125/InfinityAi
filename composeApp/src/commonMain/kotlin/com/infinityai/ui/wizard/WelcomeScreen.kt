package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.GlassSurface
import androidx.compose.material3.MaterialTheme
import com.infinityai.ui.theme.GlassTypography
import infinityai.composeapp.generated.resources.Res
import infinityai.composeapp.generated.resources.welcome_button
import infinityai.composeapp.generated.resources.welcome_subtitle
import infinityai.composeapp.generated.resources.welcome_title
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource
import com.infinityai.common.AppStrings

@OptIn(ExperimentalResourceApi::class)
@Composable
fun WelcomeScreen(viewModel: WizardViewModel) {
    val currentLanguage by viewModel.currentLanguage.collectAsState()
    val workspaces by viewModel.workspaces.collectAsState()

    Row(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        // Left: New Project & Intro
        GlassSurface(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(Res.string.welcome_title),
                    style = GlassTypography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(Res.string.welcome_subtitle),
                    style = GlassTypography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(48.dp))

                GlassButton(onClick = { viewModel.nextStep() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.welcome_button), style = GlassTypography.labelLarge)
                    }
                }

                Spacer(Modifier.height(48.dp))

                // Language Switcher
                Row {
                    TextButton(onClick = { viewModel.setLanguage("en") }) {
                        Text(AppStrings.Language.ENGLISH, color = if (currentLanguage == "en") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { viewModel.setLanguage("fr") }) {
                        Text(AppStrings.Language.FRENCH, color = if (currentLanguage == "fr") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Right: Recent History (if exists)
        if (workspaces.isNotEmpty()) {
            Spacer(Modifier.width(24.dp))
            GlassSurface(modifier = Modifier.width(350.dp).fillMaxHeight()) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(AppStrings.Message.RECENT_PROJECTS, style = GlassTypography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(16.dp))
                    ProjectHistoryList(workspaces) { workspace ->
                        viewModel.selectProject(workspace.rootPath)
                    }
                }
            }
        }
    }
}
