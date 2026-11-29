package com.deviceoptimizer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.deviceoptimizer.app.ui.DashboardScreen
import com.deviceoptimizer.app.ui.ScanScreen
import com.deviceoptimizer.app.ui.theme.DeviceOptimizerTheme
import com.deviceoptimizer.app.viewmodel.DashboardViewModel
import com.deviceoptimizer.app.viewmodel.ScanViewModel

class MainActivity : ComponentActivity() {

    private val dashboardViewModel: DashboardViewModel by viewModels()
    private val scanViewModel: ScanViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DeviceOptimizerTheme {
                RootScreen(dashboardViewModel, scanViewModel, this)
            }
        }
    }
}

@Composable
private fun RootScreen(
    dashboardViewModel: DashboardViewModel,
    scanViewModel: ScanViewModel,
    activity: ComponentActivity
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.Memory, contentDescription = "Panel") },
                    label = { Text("Panel") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.Security, contentDescription = "Tarama") },
                    label = { Text("Tarama") }
                )
            }
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> DashboardScreen(
                    viewModel = dashboardViewModel,
                    onRequestFullPowerMode = {
                        activity.startActivity(dashboardViewModel.buildFullPowerModeIntent())
                    },
                    onForceStopApp = { packageName ->
                        activity.startActivity(dashboardViewModel.buildForceStopIntentFor(packageName))
                    }
                )
                1 -> ScanScreen(
                    viewModel = scanViewModel,
                    onRequestUninstall = { packageName ->
                        activity.startActivity(scanViewModel.buildUninstallIntentFor(packageName))
                    }
                )
            }
        }
    }
}
