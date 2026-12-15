package org.psychiatryreference.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.psychiatryreference.design.SoftSurface

private const val APA_MEASURES = "https://www.psychiatry.org/psychiatrists/practice/dsm/educational-resources/assessment-measures/"
internal const val ASSESSMENTS_PIN = "shortcut:assessments"
private data class Measure(val title: String, val detail: String, val link: String)
private val measures = listOf(
    Measure("Adult self-report", "Level 1 · Official form and instructions",
        "https://www.psychiatry.org/getContentAsset/e0b4b299-95b3-407b-b8c2-caa871ca218d/dfc3d011-8f63-43f6-9ed8-4b444333a1d0/APA-DSM5TR-Level1MeasureAdult?language=en"),
    Measure("Parent or guardian report", "Level 1 · Ages 6–17 · Official form and instructions",
        "https://www.psychiatry.org/getContentAsset/1e799501-f718-4d06-817e-ce98e35c6bdd/dfc3d011-8f63-43f6-9ed8-4b444333a1d0/APA-DSM5TR-Level1MeasureParentOrGuardianOfChildAge6To17?language=en"),
    Measure("Child self-report", "Level 1 · Ages 11–17 · Official form and instructions",
        "https://www.psychiatry.org/getContentAsset/9352851c-d69f-411a-8933-3212e8c29063/dfc3d011-8f63-43f6-9ed8-4b444333a1d0/APA-DSM5TR-Level1MeasureChildAge11To17?language=en"),
    Measure("Level 2 follow-up measures", "APA directory by symptom domain and age group", APA_MEASURES)
)

@Composable
internal fun AssessmentScreen(settings: LocalSettings) {
    val uri = LocalUriHandler.current
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val pinned = ASSESSMENTS_PIN in settings.pinned
            androidx.compose.material3.TextButton(
                onClick = { settings.togglePin(ASSESSMENTS_PIN) },
                enabled = pinned || settings.pinned.size < 4
            ) { Text(if (pinned) "Unpin assessment forms" else "Pin assessment forms") }
        }
        items(measures, key = { it.title }) { measure ->
            SoftSurface(Modifier.fillMaxWidth().clickable(role = Role.Button) { uri.openUri(measure.link) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(measure.title, style = MaterialTheme.typography.titleMedium)
                    Text(measure.detail, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { Text("Forms and scoring instructions open on the APA website.", style = MaterialTheme.typography.bodySmall) }
    }
}
