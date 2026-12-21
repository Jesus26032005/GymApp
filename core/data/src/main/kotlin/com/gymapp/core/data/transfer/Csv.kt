package com.gymapp.core.data.transfer

/** CSV (RFC 4180) mínimo: comillas, comillas dobles escapadas, saltos de línea dentro de campos. */
object Csv {

    /** Detecta "," o ";" (Strong usa ";" con configuración regional europea) mirando la cabecera. */
    fun detectDelimiter(text: String): Char {
        val header = text.lineSequence().firstOrNull().orEmpty()
        var inQuotes = false
        var commas = 0
        var semicolons = 0
        for (c in header) {
            when {
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> commas++
                !inQuotes && c == ';' -> semicolons++
            }
        }
        return if (semicolons > commas) ';' else ','
    }

    fun parse(text: String, delimiter: Char = detectDelimiter(text)): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = if (text.startsWith('﻿')) 1 else 0 // BOM de Excel
        fun endField() { row += field.toString(); field.clear() }
        fun endRow() {
            endField()
            if (!(row.size == 1 && row[0].isEmpty())) rows += row // ignora líneas vacías
            row = mutableListOf()
        }
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { field.append('"'); i++ } else inQuotes = false
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    delimiter -> endField()
                    '\r' -> {}
                    '\n' -> endRow()
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    fun write(rows: List<List<Any?>>): String = buildString {
        rows.forEach { r ->
            append(r.joinToString(",") { escape(it?.toString().orEmpty()) })
            append("\r\n")
        }
    }

    private fun escape(value: String): String {
        // Evita inyección de fórmulas al abrir el CSV en una hoja de cálculo
        val safe = if (value.isNotEmpty() && value[0] in "=+-@" && value.toDoubleOrNull() == null) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' || it == ';' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    /** Acceso por nombre de columna, sin distinguir mayúsculas ni espacios sobrantes. */
    class Table(rows: List<List<String>>) {
        val header: List<String> = rows.firstOrNull().orEmpty().map { it.trim().lowercase() }
        val records: List<List<String>> = rows.drop(1)
        fun has(vararg names: String) = names.all { it.lowercase() in header }
        fun get(record: List<String>, name: String): String? =
            header.indexOf(name.lowercase()).takeIf { it >= 0 }?.let { record.getOrNull(it)?.trim() }?.takeIf { it.isNotEmpty() }
    }
}
