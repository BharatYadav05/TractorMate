package com.example.data

import kotlinx.coroutines.flow.Flow

class AppRepository(private val db: AppDatabase) {
    val farmers: Flow<List<Farmer>> = db.farmerDao().getAllFarmers()
    val fields: Flow<List<Field>> = db.fieldDao().getAllFields()
    val workEntries: Flow<List<WorkEntry>> = db.workEntryDao().getAllWorkEntries()
    val payments: Flow<List<Payment>> = db.paymentDao().getAllPayments()
    val expenses: Flow<List<Expense>> = db.expenseDao().getAllExpenses()
    val tractors: Flow<List<Tractor>> = db.tractorDao().getAllTractors()

    // Farmer Operations
    suspend fun insertFarmer(farmer: Farmer): Long = db.farmerDao().insertFarmer(farmer)
    suspend fun updateFarmer(farmer: Farmer) = db.farmerDao().updateFarmer(farmer)
    suspend fun deleteFarmer(id: Long) {
        db.farmerDao().deleteFieldsForFarmer(id)
        db.farmerDao().deleteWorkEntriesForFarmer(id)
        db.farmerDao().deletePaymentsForFarmer(id)
        db.farmerDao().deleteFarmer(id)
    }
    suspend fun getFarmerById(id: Long): Farmer? = db.farmerDao().getFarmerById(id)

    // Field Operations
    fun getFieldsForFarmer(farmerId: Long): Flow<List<Field>> = db.fieldDao().getFieldsForFarmer(farmerId)
    suspend fun insertField(field: Field): Long = db.fieldDao().insertField(field)
    suspend fun updateField(field: Field) = db.fieldDao().updateField(field)
    suspend fun deleteField(id: Long) = db.fieldDao().deleteField(id)
    suspend fun getFieldById(id: Long): Field? = db.fieldDao().getFieldById(id)

    // Work Entry Operations
    fun getWorkEntriesForFarmer(farmerId: Long): Flow<List<WorkEntry>> = db.workEntryDao().getWorkEntriesForFarmer(farmerId)
    suspend fun insertWorkEntry(entry: WorkEntry): Long = db.workEntryDao().insertWorkEntry(entry)
    suspend fun updateWorkEntry(entry: WorkEntry) = db.workEntryDao().updateWorkEntry(entry)
    suspend fun deleteWorkEntry(id: Long) = db.workEntryDao().deleteWorkEntry(id)
    suspend fun getWorkEntryById(id: Long): WorkEntry? = db.workEntryDao().getWorkEntryById(id)

    // Payment Operations
    fun getPaymentsForFarmer(farmerId: Long): Flow<List<Payment>> = db.paymentDao().getPaymentsForFarmer(farmerId)
    suspend fun insertPayment(payment: Payment): Long = db.paymentDao().insertPayment(payment)
    suspend fun updatePayment(payment: Payment) = db.paymentDao().updatePayment(payment)
    suspend fun deletePayment(id: Long) = db.paymentDao().deletePayment(id)
    suspend fun getPaymentById(id: Long): Payment? = db.paymentDao().getPaymentById(id)

    // Expense Operations
    suspend fun insertExpense(expense: Expense): Long = db.expenseDao().insertExpense(expense)
    suspend fun updateExpense(expense: Expense) = db.expenseDao().updateExpense(expense)
    suspend fun deleteExpense(id: Long) = db.expenseDao().deleteExpense(id)
    suspend fun getExpenseById(id: Long): Expense? = db.expenseDao().getExpenseById(id)

    // Tractor Operations
    suspend fun insertTractor(tractor: Tractor): Long = db.tractorDao().insertTractor(tractor)
    suspend fun updateTractor(tractor: Tractor) = db.tractorDao().updateTractor(tractor)
    suspend fun deleteTractor(id: Long) = db.tractorDao().deleteTractor(id)
    suspend fun getTractorById(id: Long): Tractor? = db.tractorDao().getTractorById(id)
    
    // For cloud sync operations, retrieve list of raw items
    suspend fun getAllFarmersRaw(): List<Farmer> = db.farmerDao().getAllFarmersRaw()
    suspend fun getAllFieldsRaw(): List<Field> = db.fieldDao().getAllFieldsRaw()
    suspend fun getAllWorkEntriesRaw(): List<WorkEntry> = db.workEntryDao().getAllWorkEntriesRaw()
    suspend fun getAllPaymentsRaw(): List<Payment> = db.paymentDao().getAllPaymentsRaw()
    suspend fun getAllExpensesRaw(): List<Expense> = db.expenseDao().getAllExpensesRaw()
    suspend fun getAllTractorsRaw(): List<Tractor> = db.tractorDao().getAllTractorsRaw()

    suspend fun getOldestEntryDate(): Long? {
        val workMin = db.workEntryDao().getMinDate()
        val paymentMin = db.paymentDao().getMinDate()
        val expenseMin = db.expenseDao().getMinDate()
        val list = listOfNotNull(workMin, paymentMin, expenseMin)
        return if (list.isEmpty()) null else list.minOrNull()
    }
}
