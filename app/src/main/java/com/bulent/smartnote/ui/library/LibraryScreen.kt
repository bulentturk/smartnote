package com.bulent.smartnote.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.bulent.smartnote.R
import com.bulent.smartnote.core.ui.component.EmptyState
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar

/**
 * Kütüphane ekranı. Defter listesi henüz veriye bağlı değil (S4); bu yüzden boş durum
 * gösterilir ve işlevsiz "defter oluştur" düğmesi konmaz.
 */
@Composable
fun LibraryScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(TAG),
        topBar = {
            SmartnoteTopBar(
                title = stringResource(R.string.library_title),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            EmptyState(
                title = stringResource(R.string.library_empty_title),
                message = stringResource(R.string.library_empty),
            )
        }
    }
}

const val TAG = "screen-library"
