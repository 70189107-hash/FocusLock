package com.ashannauman.focuslock.screens

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.ashannauman.focuslock.ui.appusage.AppUsageScreen
import com.ashannauman.focuslock.ui.appusage.AppUsageStats
import com.ashannauman.focuslock.ui.appusage.AppUsageViewModel
import com.ashannauman.focuslock.ui.whitelist.WhitelistScreen
import com.ashannauman.focuslock.ui.whitelist.WhitelistViewModel

@Composable
fun UsageScreenWrapper(
    context: Context,
    usageStatsManager: UsageStatsManager,
    launcherApps: LauncherApps,
    packageManager: PackageManager,
    currentPackageName: String,
    onAppClick: (AppUsageStats) -> Unit
) {
    val viewModel: AppUsageViewModel = viewModel(
        key = "app_usage_viewmodel",
        factory = object: ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T: ViewModel> create(modelClass: Class<T>): T =
                AppUsageViewModel(
                    context,
                    usageStatsManager,
                    launcherApps,
                    packageManager,
                    currentPackageName
                ) as T
        }
    )
    AppUsageScreen(viewModel, onAppClick)
}

@Composable
fun WhitelistScreenWrapper(
    navController: NavController,
    launcherApps: LauncherApps,
    packageManager: PackageManager,
    currentPackageName: String
) {
    val viewModel: WhitelistViewModel = viewModel(
        factory = object: ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T: ViewModel> create(modelClass: Class<T>): T =
                WhitelistViewModel(launcherApps, packageManager, currentPackageName) as T
        }
    )

    WhitelistScreen(
        onBackPress = { navController.popBackStack() },
        uiState = viewModel.uiState.value,
        onToggle = viewModel::toggleWhitelist,
        searchQuery = viewModel.searchQuery.value,
        onSearchQueryChange = viewModel::onSearchQueryChange
    )
}
