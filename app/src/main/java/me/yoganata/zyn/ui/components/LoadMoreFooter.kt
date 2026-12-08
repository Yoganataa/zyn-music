package me.yoganata.zyn.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R

/**
 * List footer that requests one more page when it becomes visible. The manual
 * button remains as a fallback when the request fails, so a failed page does
 * not cause a retry burst.
 *
 * @param itemCount Current list size; a change re-arms the auto-load.
 */
@Composable
fun LoadMoreFooter(
    itemCount: Int,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit
) {
    var autoLoaded by remember(itemCount) { mutableStateOf(false) }
    LaunchedEffect(itemCount, isLoadingMore) {
        if (!isLoadingMore && !autoLoaded) {
            autoLoaded = true
            onLoadMore()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoadingMore) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            TextButton(onClick = onLoadMore) {
                Text(stringResource(R.string.load_more))
            }
        }
    }
}
