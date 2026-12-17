package com.yertaypert.foodrescue.presentation.screens

import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun rememberInboxTarget(targetId: String?, loading: Boolean, indexOf: (String) -> Int?): LazyListState {
    val list = rememberLazyListState()
    val context = LocalContext.current
    var handled by rememberSaveable(targetId) { mutableStateOf(false) }
    LaunchedEffect(targetId, loading) {
        if (targetId == null || loading || handled) return@LaunchedEffect
        val index = indexOf(targetId)
        if (index != null) list.scrollToItem(index)
        else Toast.makeText(context, "This item is no longer available.", Toast.LENGTH_SHORT).show()
        handled = true
    }
    return list
}
