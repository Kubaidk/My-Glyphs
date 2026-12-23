package io.github.kubaidk.myglyphs.testing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking

/**
 * Stops everything the ViewModel still runs and waits for it. Call before resetMain(): work on
 * a background dispatcher that returns to Main afterwards would fail a random later test.
 */
fun ViewModel.cancelAndJoinScope() = runBlocking { viewModelScope.coroutineContext.job.cancelAndJoin() }
