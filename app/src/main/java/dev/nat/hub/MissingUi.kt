package dev.nat.hub

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import dev.nat.hub.core.MissingItem

/**
 * S3 — tandai peringatan sebagai TERLIHAT hanya saat banner benar-benar di layar: komposisi aktif DAN activity RESUMED.
 * Penghapusan data baru boleh terjadi 24 jam setelah tanda ini, jadi tidak boleh terpicu saat app di latar belakang.
 */
@Composable
fun MissingSeenEffect(store: Store, items: List<MissingItem>, onMarked: () -> Unit) {
    val ids = items.filter { !it.seen }.map { it.id }
    if (ids.isEmpty()) return
    val owner = LocalContext.current as? LifecycleOwner ?: return
    DisposableEffect(owner, ids) {
        fun mark() {
            store.markMissingSeen(ids, System.currentTimeMillis())
            onMarked()
        }
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mark()
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) mark() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
}
