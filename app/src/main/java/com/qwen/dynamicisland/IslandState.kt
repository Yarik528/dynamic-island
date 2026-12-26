package com.qwen.dynamicisland

sealed interface IslandState {
    val widthDp: Float
    val heightDp: Float

    data object Idle : IslandState {
        override val widthDp = 126f
        override val heightDp = 36f
    }

    data object Music : IslandState {
        override val widthDp = 216f
        override val heightDp = 40f
    }

    data class Charging(val level: Int) : IslandState {
        override val widthDp = 224f
        override val heightDp = 42f
    }

    data class Notif(val info: NotifInfo) : IslandState {
        override val widthDp = 316f
        override val heightDp = 60f
    }

    data object TimerCompact : IslandState {
        override val widthDp = 178f
        override val heightDp = 40f
    }

    data object Player : IslandState {
        override val widthDp = 360f
        override val heightDp = 196f
    }

    data object Dashboard : IslandState {
        override val widthDp = 360f
        override val heightDp = 236f
    }

    data object TimerDone : IslandState {
        override val widthDp = 300f
        override val heightDp = 132f
    }
}
