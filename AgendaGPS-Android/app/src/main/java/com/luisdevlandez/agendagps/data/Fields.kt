package com.luisdevlandez.agendagps.data

import com.google.firebase.Timestamp
import java.util.Date

// Lectura tolerante de documentos de Firestore: un campo ausente o con otro tipo
// nunca impide cargar el resto.

typealias Fields = Map<String, Any?>

/** Texto, o null si falta o está vacío (la app de Android anterior guarda ""). */
fun Fields.text(key: String): String? = (this[key] as? String)?.takeIf { it.isNotEmpty() }

fun Fields.int(key: String): Int? = (this[key] as? Number)?.toInt()

fun Fields.bool(key: String): Boolean = this[key] as? Boolean ?: false

/** Fecha en milisegundos, guardada como número (Android) o como Timestamp (iOS). */
fun Fields.millis(key: String): Long? = when (val value = this[key]) {
    is Number -> value.toLong().takeIf { it > 0 }
    is Timestamp -> value.toDate().time
    is Date -> value.time
    else -> null
}

/** ID guardado como número o como texto. */
fun Fields.idText(key: String): String? = when (val value = this[key]) {
    is Number -> value.toLong().toString()
    is String -> value.takeIf { it.isNotEmpty() }
    else -> null
}

@Suppress("UNCHECKED_CAST")
fun Fields.map(key: String): Fields? = this[key] as? Map<String, Any?>

/** Los ID son numéricos en Firestore, igual que en iOS y en la app anterior. */
fun String.asFirestoreId(): Any = toLongOrNull() ?: this

/** Texto sin espacios al inicio y al final, o null si queda vacío. */
fun String?.trimmedOrNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

val String.firstWord: String get() = trim().split(Regex("\\s+")).first()
