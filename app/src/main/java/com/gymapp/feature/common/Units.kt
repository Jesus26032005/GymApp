package com.gymapp.feature.common

import kotlin.math.roundToInt

/** Peso siempre en kg en la base de datos; se muestra y se edita en la unidad del perfil. */
class WeightUnit(val imperial: Boolean) {
    val label: String get() = if (imperial) "lb" else "kg"

    /** Paso de los botones −/+ en la unidad mostrada. */
    val step: Double get() = if (imperial) 5.0 else 2.5

    fun fromKg(kg: Double): Double = if (imperial) (kg / KG_PER_LB * 2).roundToInt() / 2.0 else kg

    fun toKg(value: Double): Double = if (imperial) value * KG_PER_LB else value

    fun format(kg: Double?): String = kg?.let { formatNumber(fromKg(it)) + " " + label } ?: "—"

    companion object {
        const val KG_PER_LB = 0.45359237
        fun of(unitSystem: String?) = WeightUnit(unitSystem == "imperial")
    }
}

fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString().trimEnd('0').trimEnd('.').replace('.', ',')
