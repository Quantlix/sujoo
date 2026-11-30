package com.quantlix.sujoo.client

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import com.quantlix.sujoo.core.coreVersion

// Empty root screen; the full Android app replaces it with SujooNavHost.
@Composable
fun App() {
    BasicText("Sujoo ${coreVersion()}")
}
