package com.music.bitchord.playback.audio.mixer

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Singleton state & native sync manager for SoundChord's Melodic Dark Sound Mixer.
 * Defers loading `libsoundchord_mixer.so` until enabled or opened in UI.
 */
object MixerStore {
    const val MaxSlots = 16
    const val MinGainDb = -60f
    const val MaxGainDb = 12f
    const val BusColors = 8
    private const val SaveDelayMs = 600L

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var prefs: SharedPreferences? = null
    private var initialized = false
    private var saveJob: Job? = null
    private var bootJob: Job? = null

    private val _state = MutableStateFlow(MixerState())
    val state: StateFlow<MixerState> = _state.asStateFlow()

    private val _presets = MutableStateFlow<List<MixPreset>>(emptyList())
    val presets: StateFlow<List<MixPreset>> = _presets.asStateFlow()

    private val _builtins = MutableStateFlow<List<FxKind>>(emptyList())
    val builtins: StateFlow<List<FxKind>> = _builtins.asStateFlow()

    @Volatile
    var active: Boolean = false
        private set

    @Volatile
    private var nativeReady = false

    private var pushedShape: List<Any?>? = null
    private val pushedValues = HashMap<Long, List<Float>>()
    private val pushedBypass = HashMap<Long, Boolean>()
    private val pushedSends = HashMap<Pair<Int, Int>, Float>()
    private val pushedBuses = HashMap<Int, List<Any>>()

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val sp = context.applicationContext.getSharedPreferences("soundchord_mixer", Context.MODE_PRIVATE)
        prefs = sp
        sp.getString("state", null)?.let { raw ->
            runCatching { json.decodeFromString(MixerState.serializer(), raw) }.getOrNull()
        }?.let { _state.value = it }
        sp.getString("presets", null)?.let { raw ->
            runCatching { json.decodeFromString(ListSerializer(MixPreset.serializer()), raw) }.getOrNull()
        }?.let { _presets.value = it }
        if (_state.value.enabled) {
            ensureLoaded()
        }
    }

    fun ensureLoaded() {
        if (nativeReady || bootJob != null) return
        bootJob = scope.launch {
            val loaded = withContext(Dispatchers.Default) { MixerNative.loaded }
            if (loaded) {
                _builtins.value = withContext(Dispatchers.Default) { FxKind.parseAll(MixerNative.builtins()) }
                nativeReady = true
            }
            push()
        }
    }

    fun kindFor(slot: MixSlot): FxKind? = _builtins.value.firstOrNull { it.key == slot.kind }

    fun setEnabled(on: Boolean) {
        if (on) ensureLoaded()
        edit { it.copy(enabled = on) }
    }

    fun addBus() = edit { s ->
        val id = (0 until MixerNative.MaxBuses).firstOrNull { candidate -> s.buses.none { it.id == candidate } } ?: return@edit s
        s.copy(buses = s.buses + MixBus(id = id, color = id % BusColors))
    }

    fun removeBus(id: Int) = edit { s ->
        if (s.buses.size <= 1) return@edit s
        val left = s.buses.filter { it.id != id }.map { it.copy(sends = it.sends - id) }
        s.copy(buses = left)
    }

    fun renameBus(id: Int, name: String) = edit { s -> s.withBus(id) { it.copy(name = name.trim().take(24)) } }

    fun setBusColor(id: Int, color: Int) = edit { s -> s.withBus(id) { it.copy(color = color) } }

    fun setGain(id: Int, db: Float) = edit { s -> s.withBus(id) { it.copy(gainDb = db.coerceIn(MinGainDb, MaxGainDb)) } }

    fun setPan(id: Int, pan: Float) = edit { s -> s.withBus(id) { it.copy(pan = pan.coerceIn(-1f, 1f)) } }

    fun setMute(id: Int, mute: Boolean) = edit { s -> s.withBus(id) { it.copy(mute = mute) } }

    fun setSolo(id: Int, solo: Boolean) = edit { s -> s.withBus(id) { it.copy(solo = solo) } }

    fun setSongIn(id: Int, on: Boolean) = edit { s -> s.withBus(id) { it.copy(songIn = on) } }

    fun setFocus(id: Int, focus: BusFocus) = edit { s -> s.withBus(id) { it.copy(focus = focus) } }

    fun setSend(from: Int, to: Int, level: Float) = edit { s ->
        if (level > 0f && !s.canSend(from, to)) return@edit s
        s.withBus(from) { b ->
            b.copy(sends = if (level <= 0f) b.sends - to else b.sends + (to to level.coerceIn(0f, 1f)))
        }
    }

    fun addSlot(busId: Int, kind: FxKind): Long? {
        var added: Long? = null
        edit { s ->
            val bus = s.bus(busId) ?: return@edit s
            if (bus.slots.size >= MaxSlots) return@edit s
            val uid = s.nextUid
            added = uid
            val slot = MixSlot(uid = uid, kind = kind.key, values = kind.defaults)
            s.withBus(busId) { it.copy(slots = it.slots + slot) }.copy(nextUid = uid + 1)
        }
        return added
    }

    fun removeSlot(uid: Long) = edit { s ->
        fun on(bus: MixBus) = bus.copy(slots = bus.slots.filter { it.uid != uid })
        s.copy(buses = s.buses.map(::on), master = on(s.master))
    }

    fun moveSlot(busId: Int, from: Int, to: Int) = edit { s ->
        s.withBus(busId) { b ->
            if (from !in b.slots.indices || to !in b.slots.indices) return@withBus b
            b.copy(slots = b.slots.toMutableList().apply { add(to, removeAt(from)) })
        }
    }

    fun setBypass(uid: Long, bypass: Boolean) = edit { s -> s.withSlot(uid) { it.copy(bypass = bypass) } }

    fun setValue(uid: Long, index: Int, value: Float) {
        val slot = _state.value.slot(uid) ?: return
        val kind = kindFor(slot) ?: return
        val knob = kind.knobs.getOrNull(index) ?: return
        val values = kind.fit(slot.values).toMutableList().also { it[index] = knob.clamp(value) }
        setValues(uid, values)
    }

    fun setValues(uid: Long, values: List<Float>) {
        val slot = _state.value.slot(uid) ?: return
        val kind = kindFor(slot)
        edit { s -> s.withSlot(uid) { it.copy(values = kind?.fit(values) ?: values) } }
    }

    fun saveMix(name: String) {
        val preset = MixPreset("mix_${System.currentTimeMillis()}", name.trim().ifBlank { "Mix" }, _state.value.copy(presetId = null))
        _presets.update { it + preset }
        _state.update { it.copy(presetId = preset.id) }
        scheduleSave()
    }

    fun loadMix(id: String) {
        val preset = _presets.value.firstOrNull { it.id == id } ?: return
        edit(keepPreset = true) { s -> preset.state.copy(enabled = s.enabled, presetId = id, nextUid = maxOf(s.nextUid, preset.state.nextUid)) }
    }

    fun deleteMix(id: String) {
        _presets.update { list -> list.filter { it.id != id } }
        if (_state.value.presetId == id) _state.update { it.copy(presetId = null) }
        scheduleSave()
    }

    fun resetMix() = edit { s -> MixerState(enabled = s.enabled, nextUid = s.nextUid) }

    private fun edit(keepPreset: Boolean = false, transform: (MixerState) -> MixerState) {
        val before = _state.value
        val after = transform(before)
        if (after == before) return
        _state.value = if (keepPreset || after.presetId == null) after else after.copy(presetId = null)
        if (after.enabled) ensureLoaded()
        push()
        scheduleSave()
    }

    private fun push() {
        val s = _state.value
        if (!nativeReady) {
            active = false
            return
        }
        active = s.enabled && MixerNative.loaded
        if (!MixerNative.loaded) return
        val all = s.buses + s.master
        for (bus in all) {
            val controls = listOf(bus.gainDb, bus.pan, bus.mute, bus.solo)
            if (pushedBuses[bus.id] != controls) {
                MixerNative.busControl(bus.id, bus.gainDb, bus.pan, bus.mute, bus.solo)
                pushedBuses[bus.id] = controls
            }
        }
        for (bus in s.buses) {
            for (to in 0..MixerNative.Master) {
                val level = bus.sends[to] ?: 0f
                if (pushedSends[bus.id to to] != level) {
                    MixerNative.sendLevel(bus.id, to, level)
                    pushedSends[bus.id to to] = level
                }
            }
        }
        val resolved = all.associate { bus -> bus.id to bus.slots.mapNotNull { slot -> kindFor(slot)?.let { slot to it } } }
        val shape = listOf(s.enabled) + all.map { bus ->
            listOf(bus.id, bus.songIn, bus.focus, bus.sendMask, resolved[bus.id].orEmpty().map { (slot, kind) -> listOf(slot.uid, kind.key, slot.revision) })
        }
        if (shape != pushedShape) {
            commit(s, resolved)
            pushedShape = shape
            return
        }
        for ((slot, kind) in resolved.values.flatten()) {
            val values = kind.fit(slot.values)
            if (pushedValues[slot.uid] != values) {
                MixerNative.params(slot.uid, values.toFloatArray())
                pushedValues[slot.uid] = values
            }
            if (pushedBypass[slot.uid] != slot.bypass) {
                MixerNative.bypass(slot.uid, slot.bypass)
                pushedBypass[slot.uid] = slot.bypass
            }
        }
    }

    private fun commit(s: MixerState, resolved: Map<Int, List<Pair<MixSlot, FxKind>>>) {
        MixerNative.begin()
        fun describe(bus: MixBus) {
            MixerNative.bus(bus.id, bus.songIn, bus.focus.native, bus.sendMask, bus.isMaster)
            for ((slot, kind) in resolved[bus.id].orEmpty()) {
                val values = kind.fit(slot.values)
                MixerNative.slot(bus.id, slot.uid, kind.key, "", emptyArray(), slot.revision, values.toFloatArray())
                pushedValues[slot.uid] = values
            }
        }
        s.buses.forEach(::describe)
        describe(s.master)
        MixerNative.commit(s.enabled)
        for ((slot, _) in resolved.values.flatten()) {
            MixerNative.bypass(slot.uid, slot.bypass)
            pushedBypass[slot.uid] = slot.bypass
        }
    }

    private fun scheduleSave() {
        val sp = prefs ?: return
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SaveDelayMs)
            val state = json.encodeToString(MixerState.serializer(), _state.value)
            val presets = json.encodeToString(ListSerializer(MixPreset.serializer()), _presets.value)
            withContext(Dispatchers.IO) {
                sp.edit().putString("state", state).putString("presets", presets).apply()
            }
        }
    }
}
