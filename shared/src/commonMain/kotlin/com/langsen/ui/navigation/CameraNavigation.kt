package com.langsen.ui.navigation

import androidx.navigation.NavGraphBuilder

expect fun NavGraphBuilder.cameraRoute(onBack: () -> Unit)
