package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.*
import com.example.data.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlin.math.hypot

sealed class AppTab(
    val route: String, 
    val title: String, 
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector, 
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector
) {
    object Home : AppTab("home", "Home", Icons.Filled.Home, Icons.Outlined.Home)
    object Planner : AppTab("planner", "Planner", Icons.Filled.Search, Icons.Outlined.Search)
    object NetworkMap : AppTab("map", "Live Map", Icons.Filled.Place, Icons.Outlined.Place)
    object Status : AppTab("status", "Status", Icons.Filled.Warning, Icons.Outlined.Warning)
    object Profile : AppTab("profile", "Profile", Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
}

data class StationNode(
    val name: String,
    val x: Float,
    val y: Float,
    val lineIds: List<String>
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TfLMainContainer(
    viewModel: TfLViewModel = viewModel()
) {
    var selectedTab by remember { mutableStateOf<AppTab>(AppTab.Home) }

    val wallet by viewModel.wallet.collectAsState()
    val favoriteRoutes by viewModel.favoriteRoutes.collectAsState()
    val travelHistory by viewModel.travelHistory.collectAsState()
    val commuteProfile by viewModel.commuteProfile.collectAsState()
    val networkLines by viewModel.networkLines.collectAsState()
    val searchUiState by viewModel.searchUiState.collectAsState()

    Scaffold(
        bottomBar = {
            NavigationBar(
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("bottom_nav_bar"),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                val tabs = listOf(AppTab.Home, AppTab.Planner, AppTab.NetworkMap, AppTab.Status, AppTab.Profile)
                tabs.forEach { tab ->
                    val isSelected = selectedTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.title,
                                tint = if (isSelected) TflRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = {
                            Text(
                                text = tab.title,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            Crossfade(targetState = selectedTab, label = "TabTransition") { tab ->
                when (tab) {
                    AppTab.Home -> HomeScreen(viewModel, wallet, favoriteRoutes, commuteProfile, onGoToPlanner = { selectedTab = AppTab.Planner })
                    AppTab.Planner -> JourneyPlannerScreen(viewModel, searchUiState)
                    AppTab.NetworkMap -> LiveNetworkMapScreen(viewModel)
                    AppTab.Status -> NetworkStatusCentreScreen(viewModel, networkLines)
                    AppTab.Profile -> PersonalProfileScreen(viewModel, wallet, travelHistory)
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    viewModel: TfLViewModel,
    wallet: OysterWallet,
    favoriteRoutes: List<FavoriteRoute>,
    commuteProfile: CommuteProfile,
    onGoToPlanner: () -> Unit
) {
    var showAutocompleteFrom by remember { mutableStateOf(false) }
    var showAutocompleteTo by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Roundel Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "TfL One",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TflRed,
                        fontFamily = FontFamily.SansSerif
                    )
                    Text(
                        text = "London mobility operating system",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(45.dp)
                        .background(TflBlue, CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(38.dp)) {
                        val canvasSize = size.width
                        drawCircle(
                            color = Color.Red,
                            radius = canvasSize / 2f - 3f,
                            style = Stroke(width = 4f)
                        )
                        drawRect(
                            color = Color(0xFF003688),
                            topLeft = Offset(2f, canvasSize / 2f - 4f),
                            size = androidx.compose.ui.geometry.Size(canvasSize - 4f, 8f)
                        )
                    }
                }
            }
        }

        // Search Widget
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_container"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Where would you like to go?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TflBlue,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Origin Station Input
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = viewModel.startStation.collectAsState().value,
                            onValueChange = {
                                viewModel.startStation.value = it
                                showAutocompleteFrom = true
                            },
                            label = { Text("From (Origin)") },
                            leadingIcon = { Icon(Icons.Filled.Place, contentDescription = "Origin", tint = TflBlue) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("origin_input_field"),
                            maxLines = 1,
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (showAutocompleteFrom && viewModel.startStation.collectAsState().value.isNotEmpty()) {
                            val filtered = viewModel.availableStations.filter {
                                it.contains(viewModel.startStation.value, ignoreCase = true) && it != viewModel.startStation.value
                            }
                            if (filtered.isNotEmpty()) {
                                Card(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(top = 58.dp)
                                        .fillMaxWidth()
                                        .zIndex(2f),
                                    elevation = CardDefaults.cardElevation(8.dp)
                                ) {
                                    Column {
                                        filtered.take(3).forEach { station ->
                                            Text(
                                                text = station,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.startStation.value = station
                                                        showAutocompleteFrom = false
                                                    }
                                                    .padding(12.dp),
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Destination Station Input
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = viewModel.endStation.collectAsState().value,
                            onValueChange = {
                                viewModel.endStation.value = it
                                showAutocompleteTo = true
                            },
                            label = { Text("To (Destination)") },
                            leadingIcon = { Icon(Icons.Filled.Place, contentDescription = "Destination", tint = TflRed) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("destination_input_field"),
                            maxLines = 1,
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (showAutocompleteTo && viewModel.endStation.collectAsState().value.isNotEmpty()) {
                            val filtered = viewModel.availableStations.filter {
                                it.contains(viewModel.endStation.value, ignoreCase = true) && it != viewModel.endStation.value
                            }
                            if (filtered.isNotEmpty()) {
                                Card(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(top = 58.dp)
                                        .fillMaxWidth()
                                        .zIndex(2f),
                                    elevation = CardDefaults.cardElevation(8.dp)
                                ) {
                                    Column {
                                        filtered.take(3).forEach { station ->
                                            Text(
                                                text = station,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.endStation.value = station
                                                        showAutocompleteTo = false
                                                    }
                                                    .padding(12.dp),
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            viewModel.searchRoutes()
                            onGoToPlanner()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TflRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("plan_journey_submit_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Search Multi-Modal Routing", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Oyster Card / Wallet Status Widget
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = TflBlue),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "oyster",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                        Text(
                            text = wallet.cardNumber,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(text = "Card Balance", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "£${String.format("%.2f", wallet.balance)}",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.updateWallet(wallet.balance + 10.00) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.25f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("+£10", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.updateWallet(wallet.balance + 20.00) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.25f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("+£20", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Progress bar representing capping
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Weekly Zone 1-2 Cap Spent: £${String.format("%.2f", wallet.weeklyCapSpent)}",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                "Cap: £${String.format("%.2f", wallet.weeklyCapLimit)}",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = (wallet.weeklyCapSpent / wallet.weeklyCapLimit).toFloat().coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = AccentTeal,
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                    }
                }
            }
        }

        // Commuter Intelligence Widget
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = StatusAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Smart Commuter Intel",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Good news! Your typical morning commute line (${commuteProfile.homeStation} to ${commuteProfile.workStation}) is fully green and has low platform congestion.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { viewModel.startStation.value = commuteProfile.homeStation; viewModel.endStation.value = commuteProfile.workStation; onGoToPlanner() }) {
                            Text("Fast Plan Commute", color = TflBlue)
                        }
                    }
                }
            }
        }

        // Favorites Station list
        item {
            Text(
                text = "Favorite Saved Routes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TflBlue,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        if (favoriteRoutes.isEmpty()) {
            item {
                Text(
                    "You have no saved favorites yet. Search routes and click favorite to save them here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(favoriteRoutes) { route ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        viewModel.startStation.value = route.startStation
                        viewModel.endStation.value = route.endStation
                        viewModel.searchRoutes()
                        onGoToPlanner()
                    },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = "Fav", tint = StatusAmber)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${route.startStation} to ${route.endStation}",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Primary mode: ${route.mode}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.removeFavoriteRoute(route) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color.Gray)
                        }
                    }
                }
            }
        }

        // Contactless Card caps banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = TflRed)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Auto-linking Contactless Card",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TflRed
                        )
                        Text(
                            text = "Pay as you go contactless limits synced across device levels.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JourneyPlannerScreen(
    viewModel: TfLViewModel,
    options: List<JourneyOption>
) {
    var optimizeChoice by remember { mutableStateOf("Fastest") }
    val startStationVal by viewModel.startStation.collectAsState()
    val endStationVal by viewModel.endStation.collectAsState()

    val wordSearchQuery = remember { mutableStateOf("") }
    val aiAdviceTextState by viewModel.aiAdviceText.collectAsState()
    val isAiLoadingState by viewModel.isAiLoading.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Upper search edit widget
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Journey Planner Engine",
                        fontWeight = FontWeight.ExtraBold,
                        color = TflBlue,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startStationVal,
                            onValueChange = { viewModel.startStation.value = it },
                            label = { Text("Origin") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        Icon(Icons.Filled.Refresh, contentDescription = "Swap", modifier = Modifier.clickable {
                            val temp = viewModel.startStation.value
                            viewModel.startStation.value = viewModel.endStation.value
                            viewModel.endStation.value = temp
                            viewModel.searchRoutes()
                        })
                        OutlinedTextField(
                            value = endStationVal,
                            onValueChange = { viewModel.endStation.value = it },
                            label = { Text("Destination") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.searchRoutes() },
                            colors = ButtonDefaults.buttonColors(containerColor = TflRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Recalculate")
                        }
                        IconButton(
                            onClick = { viewModel.addFavoriteRoute(startStationVal, endStationVal, "Elizabeth Line") },
                            colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = "Save Favorite", tint = StatusAmber)
                        }
                    }
                }
            }
        }

        // Optimization filters
        item {
            Text("Optimize Routing Matrix For:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf("Fastest", "Step-Free", "Cheapest", "Low Crowding", "Scenic")
                filters.forEach { filter ->
                    val selected = optimizeChoice == filter
                    FilterChip(
                        selected = selected,
                        onClick = { optimizeChoice = filter },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TflBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // AI Assistant Routing terminal
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)),
                border = BorderStroke(1.dp, TflBlue.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = TflBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("TfL AI Routing Engine", fontWeight = FontWeight.Bold, color = TflBlue)
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Ask London AI helper for crowding forecasts, step-free lifts, or specialized routes.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = wordSearchQuery.value,
                            onValueChange = { wordSearchQuery.value = it },
                            placeholder = { Text("E.g: fastest route with fewest escalators") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (wordSearchQuery.value.trim().isNotEmpty()) {
                                    viewModel.triggerVoiceQuery(wordSearchQuery.value)
                                } else {
                                    viewModel.triggerAiRoutingQuery()
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(containerColor = TflBlue)
                        ) {
                            Icon(Icons.Filled.Send, contentDescription = "Query AI", tint = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SuggestionChip(onClick = { wordSearchQuery.value = "Avoid crowded train times to Wembley stadium" }, label = { Text("Crowd forecast", fontSize = 10.sp) })
                        SuggestionChip(onClick = { wordSearchQuery.value = "Best scenic Thames river routes" }, label = { Text("Scenic options", fontSize = 10.sp) })
                        SuggestionChip(onClick = { wordSearchQuery.value = "Step-free route avoiding stairs at Waterloo" }, label = { Text("Step-free stairs", fontSize = 10.sp) })
                    }

                    if (isAiLoadingState) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = TflBlue)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Consulting operational database...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (aiAdviceTextState != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("AI Advisor Intelligence Response:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Gray)
                                    Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp).clickable { viewModel.aiAdviceText.value = null })
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = aiAdviceTextState!!,
                                    fontSize = 13.sp,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Found Transport Journey Options", fontWeight = FontWeight.Bold, color = TflBlue)
        }

        // Apply filters
        val filteredOptions = options.filter { option ->
            when (optimizeChoice) {
                "Step-Free" -> option.stepFree
                "Cheapest" -> option.cost <= 3.50
                "Scenic" -> option.scenic
                "Low Crowding" -> option.crowdedness == "Low" || option.crowdedness == "Moderate"
                else -> true
            }
        }

        if (filteredOptions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    Text(
                        "No options match this criteria filter. Tap another matrix filter above.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(filteredOptions) { option ->
                val lineBorderCol = try { Color(java.lang.Long.decode(option.iconHex)) } catch(e: Exception) { TflBlue }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journey_option_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(2.dp, lineBorderCol),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { viewModel.executeJourneyTap(option) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(lineBorderCol, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = option.mode,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                            Text(
                                text = "£${String.format("%.2f", option.cost)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TflBlue
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column {
                                Text("TIMING", fontSize = 10.sp, color = Color.Gray)
                                Text("${option.durationMins} mins", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Column {
                                Text("CHANGES", fontSize = 10.sp, color = Color.Gray)
                                Text("${option.changes} transfers", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Column {
                                Text("CROWDS", fontSize = 10.sp, color = Color.Gray)
                                Text(
                                    text = option.crowdedness,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (option.crowdedness == "High") TflRed else StatusGreen
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = option.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (option.stepFree) {
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("Step-Free Access", fontSize = 9.sp) },
                                        leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(12.dp)) }
                                    )
                                }
                                if (option.scenic) {
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("Scenic River view", fontSize = 9.sp) },
                                        leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(12.dp)) }
                                    )
                                }
                            }
                            Text(
                                "TAP CARD TO RIDE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TflRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveNetworkMapScreen(
    viewModel: TfLViewModel
) {
    var mapOffsetX by remember { mutableStateOf(0f) }
    var mapOffsetY by remember { mutableStateOf(0f) }
    var scaleFactor by remember { mutableStateOf(1f) }
    var selectedNode by remember { mutableStateOf<StationNode?>(null) }

    val stationsList = listOf(
        StationNode("Heathrow Airport", 80f, 440f, listOf("piccadilly", "elizabeth")),
        StationNode("Ealing Broadway", 140f, 280f, listOf("central", "district", "elizabeth")),
        StationNode("Paddington", 280f, 240f, listOf("bakerloo", "elizabeth")),
        StationNode("South Kensington", 200f, 380f, listOf("piccadilly", "district")),
        StationNode("Piccadilly Circus", 340f, 300f, listOf("piccadilly", "bakerloo")),
        StationNode("Westminster", 380f, 380f, listOf("district", "jubilee")),
        StationNode("Waterloo", 440f, 440f, listOf("jubilee", "bakerloo")),
        StationNode("Holborn", 450f, 260f, listOf("central", "piccadilly")),
        StationNode("King's Cross", 450f, 150f, listOf("piccadilly", "northern", "victoria")),
        StationNode("Bank", 580f, 300f, listOf("central", "northern", "dlr")),
        StationNode("Canning Town", 700f, 360f, listOf("jubilee", "dlr")),
        StationNode("Canary Wharf", 750f, 420f, listOf("jubilee", "elizabeth")),
        StationNode("Stratford", 780f, 200f, listOf("central", "jubilee", "overground"))
    )

    var step by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        while (isActive) {
            step = (step + 0.015f) % 1.0f
            delay(100)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Live Active Network Map",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TflBlue
                )
                Text(
                    text = "Pinch to zoom, drag to explore, or tap nodes directly to plan instantly.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFFFCF9F1))
                .border(1.dp, Color.LightGray)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        mapOffsetX += dragAmount.x
                        mapOffsetY += dragAmount.y
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        var hitNode: StationNode? = null
                        val adjustedOffset = Offset(
                            (offset.x - mapOffsetX) / scaleFactor,
                            (offset.y - mapOffsetY) / scaleFactor
                        )
                        for (station in stationsList) {
                            val dist = hypot(adjustedOffset.x - station.x, adjustedOffset.y - station.y)
                            if (dist < 26) {
                                hitNode = station
                                break
                            }
                        }
                        selectedNode = hitNode
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize().testTag("live_canvas_network_map")) {
                // Draw Central Line (Red)
                val centralColor = Color(0xFFDC241F)
                val centralNodes = listOf(stationsList[1], stationsList[2], stationsList[7], stationsList[9], stationsList[12])
                drawLineChain(centralNodes, centralColor, mapOffsetX, mapOffsetY, scaleFactor)

                // Draw Elizabeth (Purple)
                val elizabethColor = Color(0xFF9B00CD)
                val elizabethNodes = listOf(stationsList[0], stationsList[1], stationsList[2], stationsList[7], stationsList[9], stationsList[11])
                drawLineChain(elizabethNodes, elizabethColor, mapOffsetX, mapOffsetY, scaleFactor)

                // Draw Piccadilly (Blue)
                val piccadillyColor = Color(0xFF003688)
                val piccadillyNodes = listOf(stationsList[3], stationsList[4], stationsList[7], stationsList[8])
                drawLineChain(piccadillyNodes, piccadillyColor, mapOffsetX, mapOffsetY, scaleFactor)

                // Draw Jubilee (Silver)
                val jubileeColor = Color(0xFF868F98)
                val jubileeNodes = listOf(stationsList[8], stationsList[10], stationsList[5], stationsList[11], stationsList[12])
                drawLineChain(jubileeNodes, jubileeColor, mapOffsetX, mapOffsetY, scaleFactor)

                // Draw District (Green)
                val districtColor = Color(0xFF008543)
                val districtNodes = listOf(stationsList[1], stationsList[3], stationsList[5], stationsList[9])
                drawLineChain(districtNodes, districtColor, mapOffsetX, mapOffsetY, scaleFactor)

                // Draw connecting path
                drawLine(
                    color = piccadillyColor,
                    start = Offset(stationsList[0].x * scaleFactor + mapOffsetX, stationsList[0].y * scaleFactor + mapOffsetY),
                    end = Offset(stationsList[3].x * scaleFactor + mapOffsetX, stationsList[3].y * scaleFactor + mapOffsetY),
                    strokeWidth = 6f * scaleFactor,
                    cap = StrokeCap.Round
                )

                // Draw Station Nodes
                stationsList.forEach { node ->
                    val cx = node.x * scaleFactor + mapOffsetX
                    val cy = node.y * scaleFactor + mapOffsetY
                    drawCircle(
                        color = Color.Black,
                        radius = 8f * scaleFactor,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 5f * scaleFactor,
                        center = Offset(cx, cy)
                    )
                }

                // Draw Central Train Vehicle
                if (centralNodes.size >= 2) {
                    val segmentIndex = (step * (centralNodes.size - 1)).toInt().coerceIn(0, centralNodes.size - 2)
                    val localProgress = (step * (centralNodes.size - 1)) - segmentIndex
                    val startNode = centralNodes[segmentIndex]
                    val endNode = centralNodes[segmentIndex + 1]

                    val tx = (startNode.x + (endNode.x - startNode.x) * localProgress) * scaleFactor + mapOffsetX
                    val ty = (startNode.y + (endNode.y - startNode.y) * localProgress) * scaleFactor + mapOffsetY

                    drawCircle(
                        color = centralColor,
                        radius = 12f * scaleFactor,
                        center = Offset(tx, ty)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 7f * scaleFactor,
                        center = Offset(tx, ty)
                    )
                }
            }

            // Map HUD controllers
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { scaleFactor = (scaleFactor + 0.2f).coerceAtMost(3f) },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.White)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom In", tint = TflBlue)
                }
                IconButton(
                    onClick = { scaleFactor = (scaleFactor - 0.2f).coerceAtLeast(0.5f) },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.White)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Zoom Out", tint = TflBlue)
                }
                IconButton(
                    onClick = { mapOffsetX = 0f; mapOffsetY = 0f; scaleFactor = 1.0f },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.White)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset", tint = TflBlue)
                }
            }

            // Floating Station Labels
            stationsList.forEach { node ->
                val labelX = node.x * scaleFactor + mapOffsetX
                val labelY = node.y * scaleFactor + mapOffsetY
                Box(
                    modifier = Modifier
                        .offset(x = (labelX / 1.7f).dp - 30.dp, y = (labelY / 1.35f).dp - 10.dp)
                        .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                        .border(1.dp, Color.Gray.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = node.name,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkGraphite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = selectedNode != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            val node = selectedNode
            if (node != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).background(TflRed, CircleShape))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = node.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = TflBlue)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "LIFT OUTAGE LOGS: Services fully operational.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(
                                onClick = {
                                    viewModel.startStation.value = node.name
                                    selectedNode = null
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TflBlue)
                            ) {
                                Text("Set Start", fontSize = 11.sp)
                            }
                            Button(
                                onClick = {
                                    viewModel.endStation.value = node.name
                                    selectedNode = null
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TflRed)
                            ) {
                                Text("Set Dest", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLineChain(
    nodes: List<StationNode>,
    col: Color,
    offsetX: Float,
    offsetY: Float,
    scale: Float
) {
    if (nodes.size < 2) return
    val path = Path()
    path.moveTo(nodes[0].x * scale + offsetX, nodes[0].y * scale + offsetY)
    for (i in 1 until nodes.size) {
        path.lineTo(nodes[i].x * scale + offsetX, nodes[i].y * scale + offsetY)
    }
    drawPath(
        path = path,
        color = col,
        style = Stroke(width = 6f * scale, cap = StrokeCap.Round)
    )
}

@Composable
fun NetworkStatusCentreScreen(
    viewModel: TfLViewModel,
    lines: List<NetworkLine>
) {
    var activeCategoryTab by remember { mutableStateOf("Line Status") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Operational stats
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkGraphite)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "TfL INTEGRATED STATUS CENTRE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentTeal
                        )
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF00FF66).copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("CONTROL ROOM", color = Color(0xFF00FF66), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("NETWORK LOAD", fontSize = 10.sp, color = Color.LightGray)
                            Text("${viewModel.networkPerformanceLoad.collectAsState().value}% load", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column {
                            Text("RELIABILITY INDEX", fontSize = 10.sp, color = Color.LightGray)
                            Text("${viewModel.averageHeadwaySecs.collectAsState().value}s head", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column {
                            Text("TRANSITS ACTIVE", fontSize = 10.sp, color = Color.LightGray)
                            Text("${viewModel.activeTrainCount.collectAsState().value} active", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        // Subcategory tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val categories = listOf("Line Status", "Events & Crowds", "Micromobility")
                categories.forEach { cat ->
                    val isSelected = activeCategoryTab == cat
                    Button(
                        onClick = { activeCategoryTab = cat },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) TflBlue else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(cat, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }

        when (activeCategoryTab) {
            "Line Status" -> {
                item {
                    Text(
                        "Click any line to simulate signal faults or delays logic.",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }

                items(lines) { line ->
                    val statusColor = when (line.status) {
                        "Good Service" -> StatusGreen
                        "Minor Delays" -> StatusAmber
                        "Severe Delays" -> TflRed
                        "Planned Closure" -> Color(0xFFF39C12)
                        else -> Color.DarkGray
                    }
                    val lineThemeCol = try { Color(java.lang.Long.decode(line.colorHex)) } catch (e: Exception) { TflBlue }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleLineDisruption(line.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp, 28.dp)
                                        .background(lineThemeCol, RoundedCornerShape(4.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = line.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = line.description,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (line.delayReason != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "ALERT: ${line.delayReason}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TflRed
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Box(
                                    modifier = Modifier
                                        .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = line.status.uppercase(),
                                        color = statusColor,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Crowds: ${line.crowding}",
                                    fontSize = 10.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            }

            "Events & Crowds" -> {
                item {
                    Text("London Mass Congregating Events", fontWeight = FontWeight.Bold, color = TflBlue)
                }

                items(viewModel.majorEvents) { event ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(event.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TflBlue)
                                Badge(containerColor = TflRed, contentColor = Color.White) {
                                    Text(event.status, fontSize = 10.sp, modifier = Modifier.padding(2.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Location: ${event.location}", fontSize = 12.sp, color = Color.Gray)
                            Text("Suggested Route Adjustment: ${event.impact}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            "Micromobility" -> {
                item {
                    Text("Nearby Dock & E-scooter Hub Availability", fontWeight = FontWeight.Bold, color = TflBlue)
                }

                items(viewModel.micromobilityItems) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentTeal)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("${item.type} • Dist: ${item.distance} • Fee: ${item.costPrompt}", fontSize = 11.sp, color = Color.Gray)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("BIKES", fontSize = 9.sp, color = Color.Gray)
                                    Text(
                                        "${item.availableBikes}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp,
                                        color = if (item.availableBikes == 0) TflRed else StatusGreen
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("DOCKS", fontSize = 9.sp, color = Color.Gray)
                                    Text("${item.availableDocks}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = TflBlue)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalProfileScreen(
    viewModel: TfLViewModel,
    wallet: OysterWallet,
    history: List<TravelActivity>
) {
    var showRefundClaimDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Upper stats banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = TflBlue)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "TRAVEL STATS & CONSERVATION RECORD",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentTeal
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("CARBON REDUCTION", fontSize = 10.sp, color = Color.LightGray)
                            Text("18.46 kg Saved", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                        Column {
                            Text("WEEK DISPLACEMENT", fontSize = 10.sp, color = Color.LightGray)
                            Text("48.2 miles", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                }
            }
        }

        // Active refunds button
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
                border = BorderStroke(1.dp, TflRed.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "TfL Delay Repay Simulator",
                        fontWeight = FontWeight.Bold,
                        color = TflRed
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Was your train delayed over 15 minutes? Touch below to file a smart automated Oyster refund directly to your active card.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.makeRefundClaim()
                            showRefundClaimDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TflRed)
                    ) {
                        Text("Simulate Oyster refund (+£4.30)")
                    }
                }
            }
        }

        // London Tourism Discoveries Explorer
        item {
            Text("London Explorer Walks & Sights", fontWeight = FontWeight.Bold, color = TflBlue)
        }

        items(viewModel.explorerItineraries) { theme ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(theme.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TflBlue)
                            Text(theme.subtitle, fontSize = 11.sp, color = Color.Gray)
                        }
                        Text("Rating: ${theme.rating} ★", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = StatusAmber)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        theme.stops.forEachIndexed { i, stop ->
                            Text("${i + 1}. $stop", fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // Historic log items
        item {
            Text("Your Oyster Ride History Logs", fontWeight = FontWeight.Bold, color = TflBlue)
        }

        if (history.isEmpty()) {
            item {
                Text("Your travel activity log list is empty. Tap standard journey planner options to simulate travel rides.", fontSize = 12.sp)
            }
        } else {
            items(history) { log ->
                val logColor = try {
                    if (log.transportMode.contains("Refun") || log.fare < 0) StatusGreen else TflRed
                } catch(e: Exception) { TflRed }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(logColor, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${log.startStation} → ${log.endStation}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${log.dateString} • ${log.transportMode} • ${log.durationMins}m",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }

                        Text(
                            text = if (log.fare < 0) "+£${String.format("%.2f", -log.fare)}" else "-£${String.format("%.2f", log.fare)}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = if (log.fare < 0) StatusGreen else DarkGraphite
                        )
                    }
                }
            }
        }
    }

    if (showRefundClaimDialog) {
        AlertDialog(
            onDismissRequest = { showRefundClaimDialog = false },
            title = { Text("Oyster Auto-Repay Dispatched") },
            text = { Text("Your Delay Repay refund is processed automatically. Credit of £4.30 has been refunded to your Oyster card wallet balance.") },
            confirmButton = {
                Button(onClick = { showRefundClaimDialog = false }) {
                    Text("Done")
                }
            }
        )
    }
}
