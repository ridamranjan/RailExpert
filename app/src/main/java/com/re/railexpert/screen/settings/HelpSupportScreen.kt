package com.re.railexpert.screen.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.re.railexpert.BuildConfig
import com.re.railexpert.Hero

@Composable
internal fun HelpSupportScreen(openPolicies: () -> Unit, openLicense: () -> Unit) {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<GitHubPage?>(null) }
    var error by rememberSaveable { mutableStateOf(false) }
    Hero("Support", "Help & Support", "Policies, bug reports, and project information.")
    SettingsRow("Policies and Legal", "Privacy and use of railway information", SettingsGlyph.LEGAL, openPolicies)
    SettingsRow("Report a Bug", "Open the GitHub issue form", SettingsGlyph.BUG) {
        error = false
        pending = GitHubPage.ISSUES
    }
    SettingsRow("Source Code", "Open the project repository", SettingsGlyph.CODE) {
        error = false
        pending = GitHubPage.REPOSITORY
    }
    SettingsRow("License", "Project license and third-party notices", SettingsGlyph.LICENSE, openLicense)

    pending?.let { page ->
        val url = page.url
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (url == null) "GitHub link unavailable" else "Open GitHub?") },
            text = {
                Text(when {
                    url == null -> "This build has no GitHub repository configured."
                    error -> "No browser is available to open GitHub."
                    page == GitHubPage.ISSUES -> "Continue to the RailExpert issue form on GitHub."
                    else -> "Continue to the RailExpert source repository on GitHub."
                })
            },
            confirmButton = {
                if (url != null) TextButton({
                    if (openProjectLink(context, url)) pending = null else error = true
                }) { Text("Open GitHub") }
                else TextButton({ pending = null }) { Text("Close") }
            },
            dismissButton = {
                if (url != null) TextButton({ pending = null }) { Text("Cancel") }
            }
        )
    }
}

internal enum class GitHubPage(private val suffix: String) {
    REPOSITORY(""), ISSUES("/issues/new"), LICENSE("/blob/HEAD/LICENSE");

    val url get() = BuildConfig.GITHUB_REPO_URL.takeIf(String::isNotBlank)?.plus(suffix)
}

internal fun openProjectLink(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    true
} catch (_: ActivityNotFoundException) {
    false
}
