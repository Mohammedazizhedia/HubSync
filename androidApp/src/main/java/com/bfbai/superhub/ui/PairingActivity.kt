// Built with BFB.AI — Built For Benefits, by AI
package com.bfbai.superhub.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bfbai.superhub.service.ThemeEngine
import com.bfbai.superhub.sync.SyncPrefs
import com.bfbai.superhub.sync.SyncManager
import com.bfbai.superhub.utils.HistoryRepository

/** Direct entry point for QR/device pairing from the shelf overflow menu. */
class PairingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeEngine.init(this)
        SyncPrefs.init(this)
        HistoryRepository.init(this)
        // Pairing UI can be opened without the clipboard service task being foregrounded.
        // Start the transport manager idempotently so pairing is not UI-only.
        SyncManager.start(this)
        setContent {
            AppRoot {
                Column(Modifier.fillMaxSize()) {
                    Header(t("ربط جهاز", "Pair a device"), onBack = { finish() })
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                    ) {
                        SyncContent()
                    }
                }
            }
        }
    }
}
