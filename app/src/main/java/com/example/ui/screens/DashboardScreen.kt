package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.AuthState
import com.example.ui.viewmodel.RecentActivity
import com.example.utils.LocalAppLanguage
import com.example.utils.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: AppViewModel, onQuickAction: (Int) -> Unit) {
    val S = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val stats by viewModel.dashboardStats.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val searchQ by viewModel.dashboardSearchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val recentActivities by viewModel.recentActivities.collectAsState()

    var isSearching by remember { mutableStateOf(false) }
    var showOverviewStats by remember { mutableStateOf(false) }
    var showPinCheckForOverview by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showOverviewStats = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Premium Header Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(0.dp)
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 5.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        val greetingName = viewModel.getUserName().ifBlank {
                            when (val auth = authState) {
                                is AuthState.Authenticated -> auth.name
                                else -> "Tractor Partner"
                            }
                        }
                        Text(
                            text = "${S.greetingHello}, $greetingName 👋",
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "TractorMate",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val isFirebaseConnected by viewModel.isFirebaseConnected.collectAsState()
                        val firebaseSyncStatus by viewModel.firebaseSyncStatus.collectAsState()
                        if (isFirebaseConnected) {
                            IconButton(
                                onClick = {
                                    viewModel.syncWithFirebase()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                if (firebaseSyncStatus == "SYNCING") {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = "Cloud Synced",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Icon(
                            imageVector = Icons.Default.Agriculture,
                            contentDescription = "App Icon",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(46.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search field
                TextField(
                    value = searchQ,
                    onValueChange = {
                        viewModel.dashboardSearchQuery.value = it
                        isSearching = it.isNotBlank()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_input"),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                    placeholder = { Text(S.searchPlaceholderDashboard, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = S.search, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = if (isSearching) {
                        {
                            IconButton(onClick = {
                                viewModel.dashboardSearchQuery.value = ""
                                isSearching = false
                            }) {
                                Icon(Icons.Default.Close, contentDescription = S.clear, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.onPrimary,
                        unfocusedContainerColor = MaterialTheme.colorScheme.onPrimary,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )
            }
        }

        // Search Results list
        if (isSearching) {
            Text(
                text = "${S.searchResultsFor} \"$searchQ\"",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
            )

            if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.SearchOff, contentDescription = "No results", modifier = Modifier.size(48.dp), tint = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(S.noMatchingTransactions, color = Color.Gray, fontSize = 14.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(searchResults) { result ->
                        ActivityRowItem(result)
                    }
                }
            }
        } else {
            // Standard Responsive Dashboard View
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                val isCompactWidth = maxWidth < 360.dp
                val horizontalPad = if (isCompactWidth) 14.dp else 20.dp
                val useTwoByTwoQuickActions = maxWidth < 360.dp

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = horizontalPad),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 92.dp)
                ) {
                    // Key Metrics
                    item {
                        Text(S.todaySummary, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricCard(
                                title = S.todayWork,
                                value = "₹${formatCurrency(stats.todayWork)}",
                                icon = Icons.Default.TrendingUp,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                isCompact = isCompactWidth,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                onClick = { onQuickAction(1) }
                            )
                            MetricCard(
                                title = S.todayCash,
                                value = "₹${formatCurrency(stats.todayCollection)}",
                                icon = Icons.Default.Payments,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                isCompact = isCompactWidth,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                onClick = { onQuickAction(2) }
                            )
                        }
                    }

                    // Balance Sheet Overview
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(if (isCompactWidth) 14.dp else 18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(S.overview, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    IconButton(
                                        onClick = {
                                            if (showOverviewStats) {
                                                showOverviewStats = false
                                            } else {
                                                if (viewModel.getSecurityPin().isNotEmpty()) {
                                                    showPinCheckForOverview = true
                                                } else {
                                                    showOverviewStats = true
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (showOverviewStats) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle Overview Stats",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))

                                val statFontSize = if (isCompactWidth) 14.sp else 16.sp
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(S.totalFarmers, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (showOverviewStats) "${stats.totalFarmersCount}" else "••",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = statFontSize,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(S.pendingPayment, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (showOverviewStats) "₹${formatCurrency(stats.totalPendingAmount)}" else "₹ ••••",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = statFontSize,
                                            color = Color(0xFFC62828),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(S.thisMonthWork, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (showOverviewStats) "₹${formatCurrency(stats.monthlyIncome)}" else "₹ ••••",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = statFontSize,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(S.totalRevenue, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (showOverviewStats) "₹${formatCurrency(stats.totalIncome)}" else "₹ ••••",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = statFontSize,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(S.totalExpenses, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (showOverviewStats) "₹${formatCurrency(stats.totalExpenses)}" else "₹ ••••",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = statFontSize,
                                            color = Color(0xFFC62828),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(S.netProfit, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (showOverviewStats) "₹${formatCurrency(stats.profit)}" else "₹ ••••",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = statFontSize,
                                            color = if (stats.profit >= 0) MaterialTheme.colorScheme.primary else Color.Red,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick Actions Module
                    item {
                        Text(S.quickActions, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
                    }

                    item {
                        val primaryAccent = MaterialTheme.colorScheme.primary
                        val paymentAccent = Color(0xFF2E7D32)
                        val farmerAccent = MaterialTheme.colorScheme.secondary
                        val expenseAccent = Color(0xFFC62828)

                        if (useTwoByTwoQuickActions) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionBtn(
                                        label = S.actionNewWork,
                                        icon = Icons.Default.PostAdd,
                                        accentColor = primaryAccent,
                                        onClick = { onQuickAction(1) },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                    QuickActionBtn(
                                        label = S.actionPaymentRecv,
                                        icon = Icons.Default.AccountBalanceWallet,
                                        accentColor = paymentAccent,
                                        onClick = { onQuickAction(2) },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionBtn(
                                        label = S.actionAddFarmer,
                                        icon = Icons.Default.PersonAdd,
                                        accentColor = farmerAccent,
                                        onClick = { onQuickAction(0) },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                    QuickActionBtn(
                                        label = S.actionAddExpense,
                                        icon = Icons.Default.LocalGasStation,
                                        accentColor = expenseAccent,
                                        onClick = { onQuickAction(3) },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                QuickActionBtn(
                                    label = S.actionNewWork,
                                    icon = Icons.Default.PostAdd,
                                    accentColor = primaryAccent,
                                    onClick = { onQuickAction(1) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                QuickActionBtn(
                                    label = S.actionPaymentRecv,
                                    icon = Icons.Default.AccountBalanceWallet,
                                    accentColor = paymentAccent,
                                    onClick = { onQuickAction(2) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                QuickActionBtn(
                                    label = S.actionAddFarmer,
                                    icon = Icons.Default.PersonAdd,
                                    accentColor = farmerAccent,
                                    onClick = { onQuickAction(0) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                QuickActionBtn(
                                    label = S.actionAddExpense,
                                    icon = Icons.Default.LocalGasStation,
                                    accentColor = expenseAccent,
                                    onClick = { onQuickAction(3) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }

                    // Recent Activities
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(S.recentActivity, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    if (recentActivities.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = "Empty", modifier = Modifier.size(42.dp), tint = Color.LightGray)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(S.noRecordsEnteredYet, color = Color.Gray, fontSize = 13.sp)
                                    Text(S.useBottomButtonsToAdd, color = Color.Gray, fontSize = 11.sp)
                                }
                            }
                        }
                    } else {
                        items(recentActivities) { activity ->
                            ActivityRowItem(activity)
                        }
                    }
                }
            }
        }
    }

    if (showPinCheckForOverview) {
        PinVerificationDialog(
            correctPin = viewModel.getSecurityPin(),
            onDismiss = { showPinCheckForOverview = false },
            onVerified = {
                showPinCheckForOverview = false
                showOverviewStats = true
            }
        )
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Card(
        modifier = cardModifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isCompact) 12.dp else 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                Text(
                    title,
                    fontSize = 11.sp,
                    color = textColor.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    value,
                    fontSize = if (isCompact) 15.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor.copy(alpha = 0.55f),
                modifier = Modifier.size(if (isCompact) 22.dp else 26.dp)
            )
        }
    }
}

@Composable
fun QuickActionBtn(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 84.dp)
            .testTag("quick_add_${label.replace(" ", "_").lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = accentColor.copy(alpha = 0.13f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
fun ActivityRowItem(activity: RecentActivity) {
    val S = LocalAppStrings.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = when (activity.type) {
                "WORK" -> Icons.Default.Agriculture
                "PAYMENT" -> Icons.Default.Payments
                "FARMER" -> Icons.Default.Person
                "FIELD" -> Icons.Default.LocationOn
                "EXPENSE" -> Icons.Default.MoneyOff
                else -> Icons.Default.Info
            }
            val color = when (activity.type) {
                "WORK" -> MaterialTheme.colorScheme.primary
                "PAYMENT" -> Color(0xFF2E7D32)
                "FARMER" -> MaterialTheme.colorScheme.secondary
                "FIELD" -> Color(0xFF8D6E63)
                "EXPENSE" -> Color(0xFFC62828)
                else -> Color.Gray
            }
            
            val hasAmount = activity.type != "FIELD"

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .size(40.dp)
                    .background(color.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activity.subtitle,
                    fontSize = 11.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasAmount) {
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    val amtPrefix = when (activity.type) {
                        "WORK" -> "₹"
                        "PAYMENT" -> "+ ₹"
                        "EXPENSE" -> "- ₹"
                        "FARMER" -> "${S.balanceShort}: ₹"
                        else -> "₹"
                    }
                    val amtColor = when (activity.type) {
                        "WORK" -> MaterialTheme.colorScheme.onSurface
                        "PAYMENT" -> Color(0xFF2E7D32)
                        "EXPENSE" -> Color(0xFFC62828)
                        "FARMER" -> if (activity.amount > 0) Color(0xFFC62828) else Color(0xFF2E7D32)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = "$amtPrefix${formatCurrency(activity.amount)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = amtColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatDate(activity.date),
                        fontSize = 9.sp,
                        color = Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = S.field,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = color
                    )
                    Text(
                        text = formatDate(activity.date),
                        fontSize = 9.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}
