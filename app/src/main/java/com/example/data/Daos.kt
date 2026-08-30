package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FarmerDao {
    @Query("SELECT * FROM farmers WHERE isDeleted = 0 ORDER BY name ASC")
    fun getAllFarmers(): Flow<List<Farmer>>

    @Query("SELECT * FROM farmers WHERE id = :id AND isDeleted = 0")
    suspend fun getFarmerById(id: Long): Farmer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFarmer(farmer: Farmer): Long

    @Update
    suspend fun updateFarmer(farmer: Farmer)

    @Query("DELETE FROM farmers WHERE id = :id")
    suspend fun deleteFarmer(id: Long)

    @Query("DELETE FROM fields WHERE farmerId = :farmerId")
    suspend fun deleteFieldsForFarmer(farmerId: Long)

    @Query("DELETE FROM work_entries WHERE farmerId = :farmerId")
    suspend fun deleteWorkEntriesForFarmer(farmerId: Long)

    @Query("DELETE FROM payments WHERE farmerId = :farmerId")
    suspend fun deletePaymentsForFarmer(farmerId: Long)
    
    @Query("SELECT * FROM farmers WHERE isDeleted = 0")
    suspend fun getAllFarmersRaw(): List<Farmer>

    @Query("DELETE FROM farmers")
    suspend fun deleteAllFarmers()
}

@Dao
interface FieldDao {
    @Query("SELECT * FROM fields WHERE isDeleted = 0")
    fun getAllFields(): Flow<List<Field>>

    @Query("SELECT * FROM fields WHERE id = :id")
    suspend fun getFieldById(id: Long): Field?

    @Query("SELECT * FROM fields WHERE farmerId = :farmerId AND isDeleted = 0")
    fun getFieldsForFarmer(farmerId: Long): Flow<List<Field>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertField(field: Field): Long

    @Update
    suspend fun updateField(field: Field)

    @Query("DELETE FROM fields WHERE id = :id")
    suspend fun deleteField(id: Long)
    
    @Query("SELECT * FROM fields WHERE isDeleted = 0")
    suspend fun getAllFieldsRaw(): List<Field>

    @Query("DELETE FROM fields")
    suspend fun deleteAllFields()
}

@Dao
interface WorkEntryDao {
    @Query("SELECT * FROM work_entries WHERE isDeleted = 0 ORDER BY date DESC")
    fun getAllWorkEntries(): Flow<List<WorkEntry>>

    @Query("SELECT * FROM work_entries WHERE id = :id")
    suspend fun getWorkEntryById(id: Long): WorkEntry?

    @Query("SELECT * FROM work_entries WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY date DESC")
    fun getWorkEntriesForFarmer(farmerId: Long): Flow<List<WorkEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkEntry(entry: WorkEntry): Long

    @Update
    suspend fun updateWorkEntry(entry: WorkEntry)

    @Query("DELETE FROM work_entries WHERE id = :id")
    suspend fun deleteWorkEntry(id: Long)
    
    @Query("SELECT * FROM work_entries WHERE isDeleted = 0")
    suspend fun getAllWorkEntriesRaw(): List<WorkEntry>

    @Query("SELECT MIN(date) FROM work_entries WHERE isDeleted = 0")
    suspend fun getMinDate(): Long?

    @Query("DELETE FROM work_entries")
    suspend fun deleteAllWorkEntries()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE isDeleted = 0 ORDER BY date DESC")
    fun getAllPayments(): Flow<List<Payment>>

    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun getPaymentById(id: Long): Payment?

    @Query("SELECT * FROM payments WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY date DESC")
    fun getPaymentsForFarmer(farmerId: Long): Flow<List<Payment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: Payment): Long

    @Update
    suspend fun updatePayment(payment: Payment)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deletePayment(id: Long)
    
    @Query("SELECT * FROM payments WHERE isDeleted = 0")
    suspend fun getAllPaymentsRaw(): List<Payment>

    @Query("SELECT MIN(date) FROM payments WHERE isDeleted = 0")
    suspend fun getMinDate(): Long?

    @Query("DELETE FROM payments")
    suspend fun deleteAllPayments()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE isDeleted = 0 ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: Long): Expense?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense): Long

    @Update
    suspend fun updateExpense(expense: Expense)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: Long)
    
    @Query("SELECT * FROM expenses WHERE isDeleted = 0")
    suspend fun getAllExpensesRaw(): List<Expense>

    @Query("SELECT MIN(date) FROM expenses WHERE isDeleted = 0")
    suspend fun getMinDate(): Long?

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()
}

@Dao
interface TractorDao {
    @Query("SELECT * FROM tractors WHERE isDeleted = 0 ORDER BY name ASC")
    fun getAllTractors(): Flow<List<Tractor>>

    @Query("SELECT * FROM tractors WHERE id = :id")
    suspend fun getTractorById(id: Long): Tractor?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTractor(tractor: Tractor): Long

    @Update
    suspend fun updateTractor(tractor: Tractor)

    @Query("DELETE FROM tractors WHERE id = :id")
    suspend fun deleteTractor(id: Long)
    
    @Query("SELECT * FROM tractors WHERE isDeleted = 0")
    suspend fun getAllTractorsRaw(): List<Tractor>

    @Query("DELETE FROM tractors")
    suspend fun deleteAllTractors()
}

