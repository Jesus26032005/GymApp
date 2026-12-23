package com.gymapp.core.data.training

import android.content.Context
import com.gymapp.core.engine.session.Deload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Semana de descarga en curso y avisos pospuestos. Solo en este móvil: es un estado temporal
 * de unos días y no hace falta sincronizarlo.
 */
class TrainingCycle(context: Context, private val clock: () -> Long = System::currentTimeMillis) {
    private val prefs = context.applicationContext.getSharedPreferences("gymapp_training", Context.MODE_PRIVATE)

    private val _deloadUntil = MutableStateFlow(prefs.getLong(KEY_DELOAD_UNTIL, 0L).takeIf { it > 0 })
    /** Fin de la descarga (ms), o null si no hay ninguna. Puede estar en el pasado: usa [deloadActive]. */
    val deloadUntil: StateFlow<Long?> = _deloadUntil.asStateFlow()

    private val _snoozedUntil = MutableStateFlow(prefs.getLong(KEY_SNOOZED_UNTIL, 0L))
    /** Hasta cuándo no volver a proponer la descarga. */
    val snoozedUntil: StateFlow<Long> = _snoozedUntil.asStateFlow()

    fun deloadActive(now: Long = clock()): Boolean = (_deloadUntil.value ?: 0L) > now

    fun startDeload(now: Long = clock()) {
        val until = now + Deload.DAYS * DAY_MS
        prefs.edit().putLong(KEY_DELOAD_UNTIL, until).apply()
        _deloadUntil.value = until
        // Después de una descarga, el progreso tarda unas sesiones en reaparecer: no insistir pronto
        snooze(until, SNOOZE_AFTER_DELOAD_DAYS)
    }

    /** Terminarla en la primera hora cuenta como deshacer (se pulsó por error): el aviso puede volver. */
    fun endDeload(now: Long = clock()) {
        val started = _deloadUntil.value?.minus(Deload.DAYS * DAY_MS)
        val edit = prefs.edit().remove(KEY_DELOAD_UNTIL)
        if (started != null && now - started < UNDO_MS) {
            edit.remove(KEY_SNOOZED_UNTIL)
            _snoozedUntil.value = 0L
        }
        edit.apply()
        _deloadUntil.value = null
    }

    fun snooze(from: Long = clock(), days: Int = SNOOZE_DAYS) {
        val until = from + days * DAY_MS
        prefs.edit().putLong(KEY_SNOOZED_UNTIL, until).apply()
        _snoozedUntil.value = until
    }

    private val _healthPromptHidden = MutableStateFlow(prefs.getBoolean(KEY_HEALTH_PROMPT_HIDDEN, false))
    /** La persona pulsó «Ahora no» en la invitación a conectar Health Connect. */
    val healthPromptHidden: StateFlow<Boolean> = _healthPromptHidden.asStateFlow()

    fun hideHealthPrompt() {
        prefs.edit().putBoolean(KEY_HEALTH_PROMPT_HIDDEN, true).apply()
        _healthPromptHidden.value = true
    }

    private val _normalDay = MutableStateFlow(prefs.getString(KEY_NORMAL_DAY, null))
    /** Día (ISO) en que la persona eligió entrenar normal pese a una recuperación baja. */
    val normalDay: StateFlow<String?> = _normalDay.asStateFlow()

    fun setNormalDay(date: String?) {
        prefs.edit().apply { if (date == null) remove(KEY_NORMAL_DAY) else putString(KEY_NORMAL_DAY, date) }.apply()
        _normalDay.value = date
    }

    /** Borrar los datos del móvil o cerrar sesión. */
    fun clear() {
        prefs.edit().clear().apply()
        _deloadUntil.value = null
        _snoozedUntil.value = 0L
        _healthPromptHidden.value = false
        _normalDay.value = null
    }

    companion object {
        const val SNOOZE_DAYS = 14
        const val SNOOZE_AFTER_DELOAD_DAYS = 21
        private const val DAY_MS = 24L * 60 * 60 * 1000
        private const val UNDO_MS = 60L * 60 * 1000
        private const val KEY_DELOAD_UNTIL = "deload_until"
        private const val KEY_SNOOZED_UNTIL = "deload_snoozed_until"
        private const val KEY_HEALTH_PROMPT_HIDDEN = "health_prompt_hidden"
        private const val KEY_NORMAL_DAY = "readiness_normal_day"
    }
}
