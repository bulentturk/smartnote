package com.bulent.smartnote.ui.common

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bulent.smartnote.R
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.core.model.TemplateKind

/** Yerleşik şablonlardan birini seçtiren yatay çip şeridi. */
@Composable
fun TemplatePicker(
    selected: PageTemplate,
    onSelect: (PageTemplate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PageTemplate.builtIns.forEach { template ->
            FilterChip(
                selected = template.id == selected.id,
                onClick = { onSelect(template) },
                label = { Text(templateLabel(template.kind)) },
                modifier = Modifier.testTag(
                    "$TEMPLATE_CHIP_TAG_PREFIX-${template.kind.storageKey}",
                ),
            )
        }
    }
}

@Composable
private fun templateLabel(kind: TemplateKind): String = stringResource(
    when (kind) {
        TemplateKind.BLANK -> R.string.template_blank
        TemplateKind.RULED -> R.string.template_ruled
        TemplateKind.GRID -> R.string.template_grid
        TemplateKind.DOT -> R.string.template_dot
        TemplateKind.CORNELL -> R.string.template_cornell
        TemplateKind.ENGINEERING -> R.string.template_engineering
        TemplateKind.ISOMETRIC -> R.string.template_isometric
        TemplateKind.DAILY_PLANNER -> R.string.template_daily_planner
        TemplateKind.WEEKLY_PLANNER -> R.string.template_weekly_planner
    },
)

const val TEMPLATE_CHIP_TAG_PREFIX = "template-chip"
