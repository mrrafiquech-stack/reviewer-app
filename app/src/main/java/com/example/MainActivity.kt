package com.example

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.example.ui.EditorScreen
import com.example.ui.EditorViewModel
import com.example.ui.theme.ClearCutTheme

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ClearCutTheme {
                var externalMessage by remember { mutableStateOf<String?>(null) }

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.loadPhotoFromUri(uri)
                    }
                }

                EditorScreen(
                    viewModel = viewModel,
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenWhatsApp = {
                        val url = getString(R.string.whatsapp_url)
                        openExternalUrl(url) {
                            externalMessage = getString(R.string.error_no_link_handler)
                        }
                    },
                    onShareUri = { shareUri ->
                        shareHdImage(shareUri)
                    },
                    externalMessage = externalMessage,
                    onExternalMessageConsumed = { externalMessage = null }
                )
            }
        }
    }

    private fun openExternalUrl(url: String, onError: () -> Unit) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            onError()
        }
    }

    private fun shareHdImage(uri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, getString(R.string.share_hd))
        try {
            startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            // No share target available
        }
    }
}
