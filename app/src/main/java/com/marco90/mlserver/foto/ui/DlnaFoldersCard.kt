package com.marco90.mlserver.foto.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.marco90.mlserver.foto.data.AppSettings
import com.marco90.mlserver.foto.data.ROOT
import com.marco90.mlserver.share.PhoneTree

/** Le cartelle che la TV può vedere. */
@Composable
fun DlnaFoldersCard(s: AppSettings, editable: Boolean) {
    var picking by remember { mutableStateOf(false) }
    val folders = s.netDlnaFolders.lines().filter { it.isNotBlank() }
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Cartelle visibili sulla TV", style = MaterialTheme.typography.titleSmall)
        if (folders.isEmpty()) Text("Nessuna: la TV non vede niente.", style = MaterialTheme.typography.bodySmall)
        folders.forEach { path ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Folder, null)
                Text(path, Modifier.weight(1f).padding(start = 12.dp))
                IconButton(onClick = { s.netDlnaFolders = (folders - path).joinToString("\n") }, enabled = editable) {
                    Icon(Icons.Outlined.Close, "Togli $path")
                }
            }
        }
        OutlinedButton(onClick = { picking = true }, enabled = editable, modifier = Modifier.fillMaxWidth()) {
            Text("Aggiungi cartella")
        }
    }
    if (picking) FolderPicker(onDismiss = { picking = false }) { path ->
        s.netDlnaFolders = (folders + path).distinct().joinToString("\n")
        picking = false
    }
}

@Composable
private fun FolderPicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var path by remember { mutableStateOf("") }
    val tree = remember { PhoneTree(ROOT, false) }
    val inside = remember(path) {
        tree.resolve("/$path")?.let { dir -> tree.list(dir).filter { it.second.isDirectory }.map { it.first } }
            .orEmpty().sortedBy { it.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("/$path") },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                if (path.isNotEmpty()) item {
                    Text("‹ Indietro", Modifier.fillMaxWidth().clickable { path = path.substringBeforeLast('/', "") }.padding(vertical = 12.dp))
                }
                items(inside) { name ->
                    Row(
                        Modifier.fillMaxWidth().clickable { path = if (path.isEmpty()) name else "$path/$name" }.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Folder, null)
                        Text(name)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(path) }, enabled = path.isNotEmpty()) { Text("Scegli questa") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
