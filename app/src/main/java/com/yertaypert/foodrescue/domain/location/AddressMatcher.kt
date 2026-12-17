package com.yertaypert.foodrescue.domain.location

import kotlinx.coroutines.CancellationException

private val spaces = Regex("""\s+""")
private fun String.normalized() = trim().lowercase().replace(spaces, " ")

data class Street(val local: String, val russian: String?, val aliases: List<String>)

class StreetDictionary(streets: List<Street>) {
    private val index = mutableMapOf<String, Street>()
    private val ambiguous = mutableSetOf<String>()

    init {
        for (street in streets) {
            for (name in street.aliases + listOfNotNull(street.local, street.russian)) {
                val key = name.normalized()
                val previous = index.putIfAbsent(key, street)
                if (previous != null && previous != street) ambiguous += key
            }
        }
        ambiguous.forEach { index.remove(it) }
    }

    fun resolve(name: String): Street? = index[name.normalized()]

    fun sameStreet(left: String, right: String): Boolean {
        val key = left.normalized()
        if (key.isEmpty() || key in ambiguous || right.normalized() in ambiguous) return false
        return key == right.normalized() || (index[key] != null && index[key] == resolve(right))
    }
}

class AddressMatcher(private val dictionary: StreetDictionary) {
    private val number = """\d+[\p{L}]*([/-][\p{L}\d]+)*"""
    private val buildingLast = Regex("""^(.+?)[,\s]+($number)$""")
    private val buildingFirst = Regex("""^($number)[,\s]+(.+)$""")
    private data class Request(val street: String, val number: String?)

    private fun parse(query: String): Request {
        val text = query.split(',').map { it.trim() }.filterNot(::isAlmatyCity).joinToString(", ")
        if (dictionary.resolve(text) != null) return Request(text, null)
        buildingLast.matchEntire(text)?.let { return Request(it.groupValues[1].trim(), it.groupValues[2]) }
        buildingFirst.matchEntire(text)?.let { return Request(it.groupValues.last().trim(), it.groupValues[1]) }
        return Request(text, null)
    }

    fun localQuery(query: String): String {
        val request = parse(query)
        val street = dictionary.resolve(request.street) ?: return query
        return listOfNotNull(street.local, request.number).joinToString(" ")
    }

    fun label(match: AddressMatch): AddressMatch {
        val street = match.street?.let(dictionary::resolve) ?: return match
        val local = listOfNotNull(street.local, match.number).joinToString(" ")
        val alias = street.russian?.let { listOfNotNull(it, match.number).joinToString(" ") }
        val location = match.location
        val display = if (match.street.equals(street.local, ignoreCase = true)) location.displayName
            else "$local, Алматы"
        return match.copy(location = location.copy(displayName = display),
            russianAlias = alias?.takeUnless { it.equals(local, ignoreCase = true) })
    }

    private fun rank(query: String, matches: List<AddressMatch>): List<AddressMatch> {
        val requested = parse(query)
        return matches.map { match ->
            val wrongBuilding = requested.number != null &&
                (!requested.number.equals(match.number, ignoreCase = true) ||
                    !dictionary.sameStreet(requested.street, match.street.orEmpty()))
            label(match.copy(approximate = match.approximate || wrongBuilding))
        }.sortedBy { it.approximate }.distinctBy { match ->
            if (match.approximate) match.location.displayName.normalized()
            else {
                val street = match.street.orEmpty()
                (dictionary.resolve(street)?.local ?: street).normalized() + " " + match.number?.normalized()
            }
        }
    }

    fun exact(query: String, matches: List<AddressMatch>): List<AddressMatch> =
        if (parse(query).number == null) emptyList() else rank(query, matches).filterNot { it.approximate }

    suspend fun suggestions(
        query: String,
        primary: suspend (String) -> List<AddressMatch>,
        fallback: suspend (String) -> List<AddressMatch>
    ): List<AddressMatch> {
        val results = try {
            rank(query, primary(localQuery(query)))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        if (results.isNotEmpty() && (parse(query).number == null || results.any { !it.approximate })) {
            return results.take(5)
        }
        val additional = try {
            fallback(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (results.isEmpty()) throw e
            emptyList()
        }
        return rank(query, results + additional).take(5)
    }
}
