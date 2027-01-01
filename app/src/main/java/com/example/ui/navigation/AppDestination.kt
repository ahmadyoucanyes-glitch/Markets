package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.ui.graphics.vector.ImageVector

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val POS = "pos"
    const val INVENTORY = "inventory"
    const val FINANCE = "finance"
    const val REPORTS = "reports"
    const val ARCHITECTURE = "architecture"
    const val PURCHASES = "purchases"
    const val CUSTOMERS = "customers"
    const val RETURNS = "returns"
    const val SHIFTS = "shifts"
}

data class PrimaryNavItem(
    val route: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

val primaryNavItems = listOf(
    PrimaryNavItem(
        route = AppRoutes.DASHBOARD,
        labelAr = "الرئيسية",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_dashboard",
    ),
    PrimaryNavItem(
        route = AppRoutes.POS,
        labelAr = "البيع",
        selectedIcon = Icons.Rounded.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        testTag = "nav_pos",
    ),
    PrimaryNavItem(
        route = AppRoutes.INVENTORY,
        labelAr = "المخزون",
        selectedIcon = Icons.Rounded.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_inventory",
    ),
    PrimaryNavItem(
        route = AppRoutes.REPORTS,
        labelAr = "التقارير",
        selectedIcon = Icons.Rounded.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        testTag = "nav_reports",
    ),
    PrimaryNavItem(
        route = AppRoutes.ARCHITECTURE,
        labelAr = "البنية",
        selectedIcon = Icons.Rounded.Architecture,
        unselectedIcon = Icons.Outlined.Architecture,
        testTag = "nav_architecture",
    ),
)
