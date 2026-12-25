package net.eggc.ryoikumemo.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector

sealed interface TimelineItem {
    val timestamp: Long
}

data class StampItem(
    override val timestamp: Long,
    val type: StampType,
    val note: String,
    val operatorName: String? = null,
) : TimelineItem

sealed interface TimelineFilter {
    data object All : TimelineFilter
    data class StampOnly(val type: StampType) : TimelineFilter
}

enum class StampType(val label: String, val icon: ImageVector) {
    SLEEP("ねる", Icons.Default.Bedtime),
    WAKE_UP("おきる", Icons.Default.WbSunny),
    MEDICATION("おくすり", Icons.Default.Medication),
    PAINFUL("つらい", Icons.Default.SentimentVeryDissatisfied),
    FUN("たのしい", Icons.Filled.SentimentSatisfiedAlt),
    TANTRUM("かんしゃく", Icons.Default.LocalFireDepartment),
    POO("うんち", Icons.Filled.Hexagon),
    PEE("おしっこ", Icons.Default.WaterDrop),
    OUTING("おでかけ", Icons.AutoMirrored.Filled.DirectionsWalk),
    MEAL("ごはん", Icons.Default.Restaurant),
    BATH("おふろ", Icons.Default.Bathtub),
    PLAY("あそび", Icons.Default.SportsSoccer),
    MEMO("メモ", Icons.AutoMirrored.Filled.StickyNote2),
}

data class Task(
    val id: String,
    val name: String,
    val isCompleted: Boolean,
    val timestamp: Long
)
