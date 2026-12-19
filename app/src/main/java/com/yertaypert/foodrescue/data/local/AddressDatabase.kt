package com.yertaypert.foodrescue.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.model.LocationData
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "address_suggestions", primaryKeys = ["searchKey", "position"])
data class CachedAddress(
    val searchKey: String,
    val position: Int,
    val fetchedAt: Long,
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
    val street: String?,
    val number: String?,
    val approximate: Boolean
) {
    // The matcher derives bilingual labels from the current street dictionary after lookup.
    fun toMatch() = AddressMatch(LocationData(latitude, longitude, displayName), street, number, approximate)
}

@Dao
abstract class AddressDao {
    @Query("SELECT * FROM address_suggestions WHERE searchKey = :key ORDER BY position")
    abstract fun observe(key: String): Flow<List<CachedAddress>>

    @Query("DELETE FROM address_suggestions WHERE searchKey = :key")
    protected abstract suspend fun remove(key: String)

    @Insert
    protected abstract suspend fun insert(rows: List<CachedAddress>)

    @Query("""
        DELETE FROM address_suggestions WHERE searchKey NOT IN (
            SELECT searchKey FROM address_suggestions GROUP BY searchKey
            ORDER BY MAX(fetchedAt) DESC, MAX(rowid) DESC LIMIT 100
        )
    """)
    protected abstract suspend fun prune()

    @Transaction
    open suspend fun replace(key: String, matches: List<AddressMatch>) {
        val now = System.currentTimeMillis()
        remove(key)
        insert(matches.mapIndexed { index, match ->
            val location = match.location
            CachedAddress(key, index, now, location.latitude, location.longitude,
                location.displayName, match.street, match.number, match.approximate)
        })
        prune()
    }
}

@Database(entities = [CachedAddress::class], version = 1, exportSchema = false)
abstract class AddressDatabase : RoomDatabase() {
    abstract fun addresses(): AddressDao
}
