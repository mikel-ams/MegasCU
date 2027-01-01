package com.ams.megascu.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ams.megascu.data.ussd.LineProfile
import com.ams.megascu.data.ussd.LineType
import com.ams.megascu.data.ussd.SimOperatorUtils

@Composable
internal fun R26LineTypeSelector(slot: Int) {
    val context = LocalContext.current
    val subscription = SimOperatorUtils.getSubscriptionIdForSlot(context, slot) ?: return
    var selected by remember(subscription) { mutableStateOf(LineProfile.type(context, subscription)) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tipo de línea · SIM $slot", style = MaterialTheme.typography.titleSmall)
        val choose: (LineType) -> Unit = { type ->
            if (subscription == SimOperatorUtils.getSubscriptionIdForSlot(context, slot) && selected != type) {
                LineProfile.set(context, subscription, type)
                selected = type
            }
        }
        // Compact/large type: preserve minimum target and allow complete labels to wrap.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 300.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) {
                ConnectedSegmentedGroup(
                    items = LineType.entries.map { SegmentOption(it, it.label) },
                    selectedValue = selected,
                    onItemSelected = choose,
                    showDotIndicator = false
                )
            } else {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    LineType.entries.forEachIndexed { index, type ->
                        val active = selected == type
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = if (active || index == 0) 24.dp else 6.dp,
                                topEnd = if (active || index == 0) 24.dp else 6.dp,
                                bottomStart = if (active || index == LineType.entries.lastIndex) 24.dp else 6.dp,
                                bottomEnd = if (active || index == LineType.entries.lastIndex) 24.dp else 6.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(active, role = Role.RadioButton, onClick = { choose(type) })
                        ) {
                            Text(type.label, Modifier.padding(14.dp))
                        }
                    }
                }
            }
        }
        if (selected == LineType.Corporate)
            Text("Compatibilidad experimental. Actualiza manualmente esta SIM desde Inicio antes de activar sus consultas automáticas.",
                style = MaterialTheme.typography.bodySmall)
    }
}
