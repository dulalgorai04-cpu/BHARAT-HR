package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.export.PdfPrintEngine
import com.example.export.PrintableFormSpec
import com.example.i18n.tr
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.StatusSuccess

@Composable
fun PrintPreviewDialog(
    spec: PrintableFormSpec,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            try {
                PdfPrintEngine.writePdfToUri(context, uri, spec)
                exportMessage = "Saved A4 PDF successfully"
            } catch (e: Exception) {
                exportMessage = "PDF save failed: ${e.message}"
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Print Preview (${if (spec.landscape) "A4 Landscape" else "A4 Portrait"})", "प्रिंट पूर्वावलोकन (A4)"),
                            style = MaterialTheme.typography.titleMedium,
                            color = BharatNavy
                        )
                        Text(
                            text = "${spec.formCode} • ${spec.rows.size} rows",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_print_preview")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Print Preview")
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Paper Sheet Preview
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                        .background(Color.White, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BharatNavy, RoundedCornerShape(6.dp))
                                .padding(10.dp)
                        ) {
                            Column {
                                Text(spec.title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(spec.subtitle, color = Color(0xFFDCEBFF), style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        spec.metaLines.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                pair.forEach { (k, v) ->
                                    Text(
                                        text = "$k: $v",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF1E293B),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = BharatBlue)

                        // Horizontally scrollable table preserving exact column order
                        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Row(
                                modifier = Modifier
                                    .background(Color(0xFF1E3A5F))
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                            ) {
                                spec.columns.forEachIndexed { idx, col ->
                                    val w = ((spec.columnWeights.getOrElse(idx) { 1.5f }) * 48f).dp
                                    Text(
                                        text = col,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(w).padding(horizontal = 3.dp)
                                    )
                                }
                            }

                            spec.rows.forEachIndexed { rIdx, row ->
                                Row(
                                    modifier = Modifier
                                        .background(if (rIdx % 2 == 1) Color(0xFFF4F7FB) else Color.White)
                                        .padding(vertical = 5.dp, horizontal = 4.dp)
                                ) {
                                    row.forEachIndexed { cIdx, cell ->
                                        val w = ((spec.columnWeights.getOrElse(cIdx) { 1.5f }) * 48f).dp
                                        Text(
                                            text = cell,
                                            color = Color(0xFF0F172A),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(w).padding(horizontal = 3.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                            }

                            if (spec.totalsRow != null) {
                                Row(
                                    modifier = Modifier
                                        .background(Color(0xFFE6F0FC))
                                        .padding(vertical = 6.dp, horizontal = 4.dp)
                                ) {
                                    spec.totalsRow.forEachIndexed { cIdx, cell ->
                                        val w = ((spec.columnWeights.getOrElse(cIdx) { 1.5f }) * 48f).dp
                                        Text(
                                            text = cell,
                                            color = BharatNavy,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(w).padding(horizontal = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(spec.footerNote, style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                    }
                }

                if (exportMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(exportMessage!!, style = MaterialTheme.typography.bodySmall, color = StatusSuccess)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { savePdfLauncher.launch("${spec.fileNamePrefix}.pdf") },
                        colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                        modifier = Modifier.weight(1f).testTag("save_pdf_button")
                    ) {
                        Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Save PDF", "PDF सहेजें"), maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { PdfPrintEngine.printPdfWithAndroidPrintManager(context, spec) },
                        modifier = Modifier.weight(1f).testTag("print_pdf_button")
                    ) {
                        Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Print", "प्रिंट"), maxLines = 1)
                    }
                    IconButton(
                        onClick = {
                            val file = PdfPrintEngine.renderToPdfFile(context, spec)
                            PdfPrintEngine.sharePdfFile(context, file)
                        },
                        modifier = Modifier.testTag("share_pdf_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share PDF", tint = BharatBlue)
                    }
                }
            }
        }
    }
}
