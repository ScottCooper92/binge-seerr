package com.cooper.binge.companion.seerr.ui.users.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Makes [path] a record the server keeps, as a real one does: a write merges the fields it was sent into the record and answers with
 * it, and a read gives it back. A page that saves as it changes reads the record back after each write (#3226), so a fixture that
 * answers every read with the original, whatever was written, is a server that did not keep the change.
 *
 * A field sent as null is dropped, as the server's own update does.
 */
internal fun ScriptedSeerr.keepRecord(
    path: String,
    initial: String,
    writeMethod: String = "POST",
) {
    val lock = Any()
    var record: JsonObject = Json.parseToJsonElement(initial).jsonObject
    serveFrom("GET $path") { synchronized(lock) { record.toString() } }
    serveFrom("$writeMethod $path") { request ->
        synchronized(lock) {
            val sent =
                request.body
                    ?.utf8()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { Json.parseToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())
            record = JsonObject(record.filterKeys { it !in sent } + sent.filterValues { it !is JsonNull })
            record.toString()
        }
    }
}
