package com.example.feature.planner.import

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.HonestEmptyState
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.feature.planner.PlannerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryImportScreen(
    viewModel: PlannerViewModel,
    onBack: () -> Unit,
    onReadyForReview: () -> Unit
) {
    BackHandler(onBack = onBack)

    val activeJob by viewModel.activeImportJob.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val pages = activeJob?.pages.orEmpty()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.ingestGalleryUris(uris, isScreenshot = false)
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.ingestDocumentUri(uri, onTextReadyForReview = onReadyForReview)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("gallery_import_screen")
    ) {
        TopAppBar(
            title = { Text("Upload from Gallery & Files") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (statusMessage != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(statusMessage!!, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.clearStatusMessage() }) { Text("OK") }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Text(
                            text = "Zero-Permission File Selection",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pick up to 6 diary photos or screenshots via Android Photo Picker, or open a study plan PDF / .txt document.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NovaTactileButton(
                                text = "Photos / Screenshots",
                                leadingIcon = Icons.Rounded.PhotoLibrary,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                testTag = "pick_gallery_photos_button",
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    documentLauncher.launch(
                                        arrayOf("application/pdf", "text/plain", "text/markdown", "image/*")
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pick_document_file_button")
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF / Doc")
                            }
                        }
                    }
                }
            }

            if (pages.isEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        HonestEmptyState(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = "No Material Selected Yet",
                            description = "Select gallery photos, screenshots, or a PDF above. Encrypted or corrupt PDFs will report a clear message instead of guessing."
                        )
                    }
                }
            } else {
                items(pages, key = { it.id }) { page ->
                    val bmp = remember(page.localFilePath, page.rotationDegrees) {
                        BitmapFactory.decodeFile(page.localFilePath)
                    }
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${page.pageIndex + 1}. ${page.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.rotatePage(page) }) {
                                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate 90 degrees")
                                }
                                IconButton(onClick = { viewModel.removePage(page) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Page")
                                }
                            }
                            if (bmp != null) {
                                Spacer(Modifier.height(6.dp))
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = page.displayName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        if (isBusy) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Processing ${pages.size} page(s) with NOVA AI...")
                            }
                        } else {
                            NovaTactileButton(
                                text = "Extract Weekly Plan (${pages.size} Page${if (pages.size > 1) "s" else ""})",
                                leadingIcon = Icons.Rounded.AutoAwesome,
                                onClick = { viewModel.processActiveImageJob(onReadyForReview) },
                                testTag = "gallery_extract_button"
                            )
                        }
                    }
                }
            }
        }
    }
}
