package com.yertaypert.foodrescue.data.location

import android.util.Log
import com.yertaypert.foodrescue.data.local.AddressDao
import com.yertaypert.foodrescue.domain.location.AddressMatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class AddressSuggestionCache @Inject constructor(private val dao: AddressDao) {
    private val whitespace = Regex("""\s+""")

    suspend fun lookup(
        query: String,
        usesGeoapify: Boolean,
        fetch: suspend () -> List<AddressMatch>
    ): List<AddressMatch> {
        val provider = if (usesGeoapify) "geoapify" else "photon"
        val key = provider + ":" + query.trim().lowercase().replace(whitespace, " ")
        val fresh = try {
            fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val cached = dao.observe(key).first()
            if (cached.isEmpty()) throw e
            return cached.map { it.toMatch() }
        }

        // A successful empty response supersedes any older matches for this query.
        try {
            dao.replace(key, fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Log.w("AddressSearch", "Could not cache suggestions (${e.javaClass.simpleName})")
        }
        return fresh
    }
}
