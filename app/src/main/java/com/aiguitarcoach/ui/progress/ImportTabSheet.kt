package com.aiguitarcoach.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.MonospaceTabTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportTabSheet(
    errorText: String?,
    onDismiss: () -> Unit,
    onImport: (title: String, raw: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var rawTab by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = GuitarShapes.BottomSheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Importér ASCII-tab eller JSON",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titel på øvelse") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rawTab,
                onValueChange = { rawTab = it },
                label = { Text("ASCII-tab (f.eks. E|--0--3--5--|) eller JSON") },
                textStyle = MonospaceTabTextStyle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            )
            errorText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(
                onClick = { onImport(title, rawTab) },
                modifier = Modifier.fillMaxWidth(),
                shape = GuitarShapes.Pill
            ) {
                Text("Gem øvelse i bibliotek")
            }
        }
    }
}
