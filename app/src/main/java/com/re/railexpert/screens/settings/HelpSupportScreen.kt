package com.re.railexpert.screens.settings

import androidx.compose.runtime.Composable
import com.re.railexpert.Hero

@Composable
internal fun HelpSupportScreen() {
    Hero("Support", "Help & Support", "Support options for RailExpert. These entries are placeholders.")
    SettingsRow("Policies and Legal", "Privacy policy and terms of use", SettingsGlyph.LEGAL)
    SettingsRow("Report a Bug", "Report a problem with the app", SettingsGlyph.BUG)
    SettingsRow("Source Code", "Project repository", SettingsGlyph.CODE)
    SettingsRow("License", "Project license and notices", SettingsGlyph.LICENSE)
}
