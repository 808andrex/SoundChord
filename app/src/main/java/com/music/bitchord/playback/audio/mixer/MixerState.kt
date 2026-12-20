package com.music.bitchord.playback.audio.mixer

import kotlinx.serialization.Serializable

@Serializable
enum class BusFocus(val native: Int) {
    All(MixerNative.FocusAll),
    Mid(MixerNative.FocusMid),
    Side(MixerNative.FocusSide),
    Left(MixerNative.FocusLeft),
    Right(MixerNative.FocusRight),
    Centre(MixerNative.FocusLane + 1),
    Lfe(MixerNative.FocusLane + 2),
    Rear(MixerNative.FocusLane + 3),
    Surround(MixerNative.FocusLane + 4),
    TopFront(MixerNative.FocusLane + 5),
    TopRear(MixerNative.FocusLane + 6),
    ;

    val surroundOnly: Boolean get() = native >= MixerNative.FocusLane
}

@Serializable
data class MixSlot(
    val uid: Long,
    val kind: String,
    val values: List<Float>,
    val bypass: Boolean = false,
    val revision: Int = 0,
)

@Serializable
data class MixBus(
    val id: Int,
    val name: String = "",
    val color: Int = 0,
    val songIn: Boolean = false,
    val focus: BusFocus = BusFocus.All,
    val gainDb: Float = 0f,
    val pan: Float = 0f,
    val mute: Boolean = false,
    val solo: Boolean = false,
    val sends: Map<Int, Float> = mapOf(MixerNative.Master to 1f),
    val slots: List<MixSlot> = emptyList(),
) {
    val isMaster: Boolean get() = id == MixerNative.Master

    val sendMask: Int
        get() = sends.entries.filter { it.value > 0f }.fold(0) { mask, (to, _) -> mask or (1 shl to) }
}

@Serializable
data class MixerState(
    val enabled: Boolean = false,
    val buses: List<MixBus> = listOf(MixBus(id = 0, songIn = true)),
    val master: MixBus = MixBus(id = MixerNative.Master, sends = emptyMap()),
    val nextUid: Long = 1,
    val presetId: String? = null,
) {
    fun bus(id: Int): MixBus? = if (id == MixerNative.Master) master else buses.firstOrNull { it.id == id }

    fun slot(uid: Long): MixSlot? = (buses + master).firstNotNullOfOrNull { b -> b.slots.firstOrNull { it.uid == uid } }

    fun withBus(id: Int, transform: (MixBus) -> MixBus): MixerState =
        if (id == MixerNative.Master) copy(master = transform(master))
        else copy(buses = buses.map { if (it.id == id) transform(it) else it })

    fun withSlot(uid: Long, transform: (MixSlot) -> MixSlot): MixerState {
        fun on(bus: MixBus) = bus.copy(slots = bus.slots.map { if (it.uid == uid) transform(it) else it })
        return copy(buses = buses.map(::on), master = on(master))
    }

    /** Returns true if routing [from] -> [to] does not close a feedback loop. */
    fun canSend(from: Int, to: Int): Boolean {
        if (from == to) return false
        if (to == MixerNative.Master) return true
        val seen = mutableSetOf<Int>()
        val stack = ArrayDeque(listOf(to))
        while (stack.isNotEmpty()) {
            val id = stack.removeLast()
            if (id == from) return false
            if (!seen.add(id)) continue
            bus(id)?.sends?.filter { it.value > 0f && it.key != MixerNative.Master }?.keys?.forEach(stack::addLast)
        }
        return true
    }

    fun activeSlotCount(): Int =
        (buses + master).sumOf { bus -> bus.slots.count { !it.bypass } }
}

@Serializable
data class MixPreset(val id: String, val name: String, val state: MixerState)
