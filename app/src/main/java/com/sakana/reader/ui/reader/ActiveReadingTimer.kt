package com.sakana.reader.ui.reader

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sakana.reader.ReaderApplication
import com.sakana.reader.data.repository.BookRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Accurate foreground-only active reading time tracker:
 * - Only ticks while the Activity lifecycle is RESUMED (pauses immediately on screen lock or background).
 * - Pauses automatically if the reader sits completely idle (no touch/page turn) for > 2 minutes.
 * - Uses monotonic SystemClock.elapsedRealtime() delta instead of naive fixed delay addition.
 * - Flushes accumulated seconds every 5s and immediately on pause/exit so time is never over- or under-counted.
 */
@Composable
fun ActiveReadingTracker(
    bookId: String,
    bookTitle: String = "",
    coverColorArgb: Int = 0xFF3A4A5E.toInt(),
    lastInteractionElapsedMs: Long,
    repo: BookRepository,
    onGoalCrossed: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val appScope = remember(context) {
        (context.applicationContext as? ReaderApplication)?.applicationScope
    }
    val latestInteractionMs by rememberUpdatedState(lastInteractionElapsedMs)
    val latestOnGoalCrossed by rememberUpdatedState(onGoalCrossed)
    val latestBookTitle by rememberUpdatedState(bookTitle)
    val latestCoverColor by rememberUpdatedState(coverColorArgb)

    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    // Track pending un-flushed seconds cleanly across pause/dispose
    val pendingSecondsRef = remember(bookId) { intArrayOf(0) }

    fun flushPending(useAppScope: Boolean = false) {
        val toSave = pendingSecondsRef[0]
        if (toSave <= 0) return
        pendingSecondsRef[0] = 0
        val titleSnap = latestBookTitle
        val colorSnap = latestCoverColor
        val targetScope = if (useAppScope && appScope != null) appScope else scope
        targetScope.launch {
            val crossed = runCatching {
                repo.recordReadingSeconds(
                    deltaSeconds = toSave,
                    bookId = bookId,
                    bookTitle = titleSnap,
                    coverColorArgb = colorSnap,
                )
            }.getOrDefault(false)
            if (crossed && !useAppScope) {
                withContext(Dispatchers.Main) { latestOnGoalCrossed() }
            }
        }
    }

    DisposableEffect(lifecycleOwner, bookId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isResumed = false
                    flushPending(useAppScope = true)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            flushPending(useAppScope = true)
        }
    }

    LaunchedEffect(bookId, isResumed) {
        if (!isResumed) return@LaunchedEffect
        var lastTick = SystemClock.elapsedRealtime()
        while (isResumed) {
            delay(1_000L)
            if (!isResumed) break
            val now = SystemClock.elapsedRealtime()
            val deltaSec = ((now - lastTick) / 1000L).toInt()
            lastTick = now
            // Guard against huge jumps after sleep/doze and idle screen sitting untouched > 2 min
            val idleMs = now - latestInteractionMs
            if (deltaSec in 1..3 && idleMs <= 120_000L) {
                pendingSecondsRef[0] += deltaSec
                if (pendingSecondsRef[0] >= 5) {
                    flushPending()
                }
            }
        }
    }
}
