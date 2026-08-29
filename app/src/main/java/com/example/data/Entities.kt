package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "farmers")
data class Farmer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val village: String,
    val notes: String = "",
    
    // Sync Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val syncStatus: String = "PENDING", // PENDING, SYNCED, UPDATED, DELETED
    val isDeleted: Boolean = false
)

@Entity(tableName = "fields")
data class Field(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val farmerId: Long,
    val name: String,
    val area: Double,
    val unit: String, // Acres, Bigha, etc.
    val notes: String = "",
    
    // Sync Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val syncStatus: String = "PENDING",
    val isDeleted: Boolean = false
)

@Entity(tableName = "work_entries")
data class WorkEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val farmerId: Long,
    val fieldId: Long? = null,
    val workType: String, // Ploughing, Harrowing, Sowing, Rotavator, etc.
    val area: Double,
    val rate: Double,
    val amount: Double, // area * rate
    val tractorId: Long,
    val notes: String = "",
    
    // Sync Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val syncStatus: String = "PENDING",
    val isDeleted: Boolean = false
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val farmerId: Long,
    val amount: Double,
    val paymentMethod: String, // Cash, UPI, Bank Transfer, Other
    val notes: String = "",
    
    // Sync Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val syncStatus: String = "PENDING",
    val isDeleted: Boolean = false
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val category: String, // Diesel, Oil, Repair, Tyres, Salary, Miscellaneous
    val amount: Double,
    val notes: String = "",
    
    // Sync Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val syncStatus: String = "PENDING",
    val isDeleted: Boolean = false
)

@Entity(tableName = "tractors")
data class Tractor(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val model: String,
    val registrationNumber: String,
    
    // Sync Metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val syncStatus: String = "PENDING",
    val isDeleted: Boolean = false
)
