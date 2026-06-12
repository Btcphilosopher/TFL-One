package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.DecimalFormat

data class NetworkLine(
    val id: String,
    val name: String,
    val status: String, // "Good Service", "Minor Delays", "Severe Delays", "Part Suspended", "Planned Closure"
    val colorHex: String,
    val description: String,
    val crowding: String, // "Low", "Moderate", "High"
    val delayReason: String? = null
)

data class MicromobilityHubItem(
    val name: String,
    val type: String, // "Cycle Hire", "E-Scooter", "E-Bike"
    val availableBikes: Int,
    val availableDocks: Int,
    val costPrompt: String,
    val distance: String
)

data class ExplorerTheme(
    val title: String,
    val subtitle: String,
    val iconName: String,
    val rating: String,
    val stops: List<String>
)

data class EventInfo(
    val name: String,
    val location: String,
    val impact: String,
    val status: String
)

class TfLViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.tflDao()
    private val geminiRepo = GeminiRepository()

    // Database Flows
    val wallet: StateFlow<OysterWallet> = dao.getWallet()
        .filterNotNull()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = OysterWallet()
        )

    val favoriteRoutes: StateFlow<List<FavoriteRoute>> = dao.getFavoriteRoutes()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val travelHistory: StateFlow<List<TravelActivity>> = dao.getTravelHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val commuteProfile: StateFlow<CommuteProfile> = dao.getCommuteProfile()
        .filterNotNull()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CommuteProfile()
        )

    // UI Input States
    var startStation = MutableStateFlow("Ealing Broadway")
    var endStation = MutableStateFlow("Canary Wharf")
    var searchUiState = MutableStateFlow<List<JourneyOption>>(emptyList())
    
    // AI state
    var isAiLoading = MutableStateFlow(false)
    var aiAdviceText = MutableStateFlow<String?>(null)

    // Line Statuses State
    private val _networkLines = MutableStateFlow<List<NetworkLine>>(emptyList())
    val networkLines: StateFlow<List<NetworkLine>> = _networkLines.asStateFlow()

    // Live operational metrics state (Transport control center)
    val networkPerformanceLoad = MutableStateFlow(84) // % load
    val averageHeadwaySecs = MutableStateFlow(118) // Headway reliability metric
    val activeTrainCount = MutableStateFlow(534)
    val powerGridStatus = MutableStateFlow("99.9% Normal Grid")

    init {
        // Pre-populate DB with defaults if they don't exist
        viewModelScope.launch {
            // Setup default wallet
            dao.saveWallet(OysterWallet(id = 0))
            // Setup default commute profile
            dao.saveCommuteProfile(CommuteProfile(id = 0))
            
            // Add initial favorite if empty
            val favorites = dao.getFavoriteRoutes().first()
            if (favorites.isEmpty()) {
                dao.insertFavoriteRoute(FavoriteRoute(startStation = "Waterloo", endStation = "Bank", mode = "Underground"))
                dao.insertFavoriteRoute(FavoriteRoute(startStation = "Paddington", endStation = "Canary Wharf", mode = "Elizabeth Line"))
            }

            // Add initial history if empty
            val history = dao.getTravelHistory().first()
            if (history.isEmpty()) {
                dao.insertTravelActivity(TravelActivity(
                    startStation = "South Kensington",
                    endStation = "Covert Garden",
                    fare = 2.80,
                    dateString = "Yesterday 18:32",
                    transportMode = "Underground",
                    durationMins = 12,
                    carbonSavedKg = 1.12
                ))
                dao.insertTravelActivity(TravelActivity(
                    startStation = "Ealing Broadway",
                    endStation = "Canary Wharf",
                    fare = 4.30,
                    dateString = "Thursday 08:24",
                    transportMode = "Elizabeth Line",
                    durationMins = 24,
                    carbonSavedKg = 2.80
                ))
            }
        }

        // Initialize Line values
        _networkLines.value = listOf(
            NetworkLine("central", "Central Line", "Good Service", "0xFFDC241F", "Ealing/West Ruislip to Epping/Loughton", "High"),
            NetworkLine("piccadilly", "Piccadilly Line", "Minor Delays", "0xFF003688", "Cockfosters to Heathrow/Uxbridge", "Moderate", "Signal failure at Acton Town"),
            NetworkLine("district", "District Line", "Good Service", "0xFF008543", "Upminster to Richmond/Ealing/Wimbledon", "High"),
            NetworkLine("jubilee", "Jubilee Line", "Good Service", "0xFF868F98", "Stanmore to Stratford", "Moderate"),
            NetworkLine("elizabeth", "Elizabeth Line", "Good Service", "0xFF9B00CD", "Reading/Heathrow to Abbey Wood/Shenfield", "Low"),
            NetworkLine("northern", "Northern Line", "Minor Delays", "0xFF000000", "High Barnet/Mill Hill East to Morden", "High", "Train fault at Camden Town"),
            NetworkLine("victoria", "Victoria Line", "Good Service", "0xFF00A0E2", "Walthamstow Central to Brixton", "High"),
            NetworkLine("dlr", "DLR", "Good Service", "0xFF00A4A7", "Bank/Tower Gateway to Lewisham/Beckton", "Moderate"),
            NetworkLine("overground", "London Overground", "Planned Closure", "0xFFEE7C0E", "Circular orbital routes across London suburbs", "Low", "Engineering weekend track renewal"),
            NetworkLine("bakerloo", "Bakerloo Line", "Good Service", "0xFF894E24", "Harrow & Wealdstone to Elephant & Castle", "Moderate")
        )

        // Generate default routes
        searchRoutes()
    }

    // Interactive updates
    fun updateWallet(newBalance: Double) {
        viewModelScope.launch {
            val current = wallet.value
            dao.saveWallet(current.copy(balance = newBalance))
        }
    }

    fun makeRefundClaim() {
        viewModelScope.launch {
            val current = wallet.value
            dao.saveWallet(current.copy(balance = current.balance + 4.30))
            dao.insertTravelActivity(TravelActivity(
                startStation = "TfL Refund",
                endStation = "Delay Repay Credit",
                fare = -4.30,
                dateString = "Just Now",
                transportMode = "Automatic Credit",
                durationMins = 0,
                carbonSavedKg = 0.0
            ))
        }
    }

    fun addFavoriteRoute(start: String, end: String, mode: String) {
        viewModelScope.launch {
            dao.insertFavoriteRoute(FavoriteRoute(startStation = start, endStation = end, mode = mode))
        }
    }

    fun removeFavoriteRoute(route: FavoriteRoute) {
        viewModelScope.launch {
            dao.deleteFavoriteRoute(route)
        }
    }

    fun updateCommuteSettings(home: String, work: String, time: String, enabled: Boolean) {
        viewModelScope.launch {
            dao.saveCommuteProfile(CommuteProfile(id = 0, homeStation = home, workStation = work, preferredTime = time, enabled = enabled))
        }
    }

    // Search and routing algorithm simulation
    fun searchRoutes() {
        val start = startStation.value.trim()
        val end = endStation.value.trim()

        if (start.isEmpty() || end.isEmpty()) return

        // Standard dynamic route generator
        searchUiState.value = listOf(
            JourneyOption(
                mode = "Elizabeth Line",
                durationMins = 24,
                cost = 4.30,
                changes = 0,
                crowdedness = "Low",
                stepFree = true,
                description = "Direct high speed transit via Crossrail.",
                carbonSavedKg = 2.4,
                iconHex = "0xFF9B00CD",
                scenic = false
            ),
            JourneyOption(
                mode = "Central Line",
                durationMins = 32,
                cost = 3.40,
                changes = 0,
                crowdedness = "High",
                stepFree = false,
                description = "Direct Underground route. Fast but crowded.",
                carbonSavedKg = 1.9,
                iconHex = "0xFFDC241F",
                scenic = false
            ),
            JourneyOption(
                mode = "District Line to Jubilee Line",
                durationMins = 44,
                cost = 3.40,
                changes = 1,
                crowdedness = "Moderate",
                stepFree = true,
                description = "Scenic route via Westminster. Swap at Westminster station.",
                carbonSavedKg = 2.1,
                iconHex = "0xFF008543",
                scenic = true
            ),
            JourneyOption(
                mode = "Santander Cycles + Walk",
                durationMins = 65,
                cost = 1.65,
                changes = 0,
                crowdedness = "None",
                stepFree = true,
                description = "Active wellness travel via Thames Cycle Superhighway.",
                carbonSavedKg = 4.8,
                iconHex = "0xFF00A2E2",
                scenic = true
            )
        )
    }

    fun triggerAiRoutingQuery() {
        val start = startStation.value
        val end = endStation.value
        val queryPrompt = "Calculate next generation multimodal route from $start to $end for traveler profile. Consider crowding levels, engineering disruptions, cost capping, and step-free convenience."
        
        isAiLoading.value = true
        viewModelScope.launch {
            val advice = geminiRepo.getJourneyRoutingAdvice(queryPrompt)
            aiAdviceText.value = advice
            isAiLoading.value = false
        }
    }

    fun triggerVoiceQuery(customPrompt: String) {
        isAiLoading.value = true
        viewModelScope.launch {
            val advice = geminiRepo.getJourneyRoutingAdvice(customPrompt)
            aiAdviceText.value = advice
            isAiLoading.value = false
        }
    }

    // Toggle service state to simulate events
    fun toggleLineDisruption(lineId: String) {
        _networkLines.value = _networkLines.value.map { line ->
            if (line.id == lineId) {
                if (line.status == "Good Service") {
                    line.copy(status = "Severe Delays", delayReason = "Track signal issue near North Acton", crowding = "High")
                } else {
                    line.copy(status = "Good Service", delayReason = null, crowding = "Moderate")
                }
            } else {
                line
            }
        }
    }

    // Stations list for searchable items
    val availableStations = listOf(
        "Ealing Broadway", "Canary Wharf", "Heathrow Airport", "Westminster", "Waterloo", "King's Cross St. Pancras",
        "Bank", "Paddington", "Liverpool Street", "Piccadilly Circus", "Brixton", "Stratford", "Wembley Park",
        "Holborn", "South Kensington", "Elephant & Castle", "Canning Town", "Shenfield", "Reading"
    )

    // Micromobility Docks status
    val micromobilityItems = listOf(
        MicromobilityHubItem("Ealing Broadway Station Dock", "Cycle Hire", 14, 6, "£1.65/30m", "0.1 mi"),
        MicromobilityHubItem("Uxbridge Road Hub", "E-Scooter", 5, 12, "£1.00 + £0.15/m", "0.3 mi"),
        MicromobilityHubItem("Sloane Square Central", "Cycle Hire", 22, 2, "£1.65/30m", "0.2 mi"),
        MicromobilityHubItem("Westminster Pier Docking", "E-Bike", 8, 10, "£1.00 + £0.20/m", "0.1 mi"),
        MicromobilityHubItem("Stratford Gate Cycleway", "Cycle Hire", 0, 24, "£1.65/30m", "0.4 mi")
    )

    // Explorer themed itineraries
    val explorerItineraries = listOf(
        ExplorerTheme("Historic London Highway", "Explore Royal history and iconic architecture", "castle", "4.8", 
            listOf("Tower Hill (Start)", "London Bridge (HMS Belfast)", "Westminster Abbey", "Buckingham Palace")),
        ExplorerTheme("Modern Skylines & Docks", "Tour futuristic architect designs in Eastern Docks", "domain", "4.7", 
            listOf("Elizabeth Line Greenwich", "Canary Wharf Plaza", "IFS Cloud Cable Car", "Royal Albert Dock")),
        ExplorerTheme("Art & Museum Trail", "Vanguard design, luxury halls, and world heritage sights", "palette", "4.9", 
            listOf("South Kensington Stn", "V&A Museum", "Science Museum", "Natural History Hall"))
    )

    // London Major Events
    val majorEvents = listOf(
        EventInfo("FA Cup Final @ Wembley", "Wembley Stadium", "Severe delays expected on Metropolitan & Jubilee lines", "Active Status Alert"),
        EventInfo("BST British Summer Time", "Hyde Park", "Lanes congested. Station crowd restrictions at Hyde Park Corner", "Crowd Limit Active"),
        EventInfo("New Year Chime Fireworks", "Westminster Pier", "Stations closed post 22:00: Westminster, Embankment", "Disruption Scheduled")
    )

    // Custom Canvas simulation items for the Live Grid Map
    val mapTrains = listOf(
        MapVehicle("Central T1", "Central Line", 150f, 320f, "E12", "Ealing Broadway"),
        MapVehicle("District T2", "District Line", 110f, 400f, "D04", "Richmond"),
        MapVehicle("Elizabeth T4", "Elizabeth Line", 250f, 210f, "Z20", "Reading"),
        MapVehicle("Jubilee T1", "Jubilee Line", 400f, 440f, "J11", "Stanmore")
    )

    fun executeJourneyTap(option: JourneyOption) {
        viewModelScope.launch {
            dao.insertTravelActivity(TravelActivity(
                startStation = startStation.value,
                endStation = endStation.value,
                fare = option.cost,
                dateString = "Just Now",
                transportMode = option.mode,
                durationMins = option.durationMins,
                carbonSavedKg = option.carbonSavedKg
            ))
            
            // Deduct from wallet balance
            val currentWallet = wallet.value
            dao.saveWallet(currentWallet.copy(
                balance = (currentWallet.balance - option.cost).coerceAtLeast(0.0),
                weeklyCapSpent = currentWallet.weeklyCapSpent + option.cost
            ))
        }
    }
}

data class JourneyOption(
    val mode: String,
    val durationMins: Int,
    val cost: Double,
    val changes: Int,
    val crowdedness: String,
    val stepFree: Boolean,
    val description: String,
    val carbonSavedKg: Double,
    val iconHex: String,
    val scenic: Boolean
)

data class MapVehicle(
    val id: String,
    val line: String,
    val x: Float,
    val y: Float,
    val tag: String,
    val destination: String
)
