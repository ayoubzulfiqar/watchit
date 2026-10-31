package com.ayoubzulfiqar.watchit.data.database

// Since room multiplatform setup requires expect/actual and can be complex,
// for the first pass and keeping it simple for the MVP we will mock the DB or just prepare the structure.
// In a full implementation we would use @Database and @Dao.

import com.ayoubzulfiqar.watchit.domain.model.WatchHistory

class AppDatabase {
    // Mock implementation for MVP
    private val history = mutableListOf<WatchHistory>()
    
    fun insertHistory(item: WatchHistory) {
        history.add(item)
    }
    
    fun getHistory(): List<WatchHistory> {
        return history.toList()
    }
}
