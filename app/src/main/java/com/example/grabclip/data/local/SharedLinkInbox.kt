package com.example.grabclip.data.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SharedLinkInbox {
    private val pending: MutableStateFlow<String?> = MutableStateFlow(null)

    val text: StateFlow<String?> = pending

    fun clear() {
        pending.value = null
    }

    fun put(text: String) {
        pending.value = text
    }
}
