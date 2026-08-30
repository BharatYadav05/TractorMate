package com.example.services.firebase

import android.content.Context
import android.util.Log
import com.example.data.*
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FirestoreUserData(
    val farmers: List<Farmer> = emptyList(),
    val fields: List<Field> = emptyList(),
    val workEntries: List<WorkEntry> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val tractors: List<Tractor> = emptyList(),
    val settings: Map<String, Any> = emptyMap()
)

class FirebaseFirestoreService(private val context: Context? = null) {

    private val tag = "FirestoreSync"

    private fun getFirestore(): FirebaseFirestore? {
        return try {
            FirebaseFirestore.getInstance()
        } catch (e: Exception) {
            try {
                context?.let { ctx ->
                    if (FirebaseApp.getApps(ctx).isEmpty()) {
                        val options = FirebaseOptions.Builder()
                            .setApplicationId("1:934962375619:android:20ff1ec39c23a63b78ab76")
                            .setApiKey("AIzaSyCxodaqCoLY_W3JZgH5zR61a9no-38rPxs")
                            .setProjectId("tractormate65")
                            .setStorageBucket("tractormate65.firebasestorage.app")
                            .build()
                        FirebaseApp.initializeApp(ctx, options)
                    }
                }
                FirebaseFirestore.getInstance()
            } catch (inner: Exception) {
                Log.w(tag, "FirebaseFirestore not available: ${inner.message}")
                null
            }
        }
    }

    // References
    private fun getUserDoc(userId: String): DocumentReference? = getFirestore()?.collection("users")?.document(userId)
    private fun getFarmersCollection(userId: String): CollectionReference? = getUserDoc(userId)?.collection("farmers")
    private fun getFieldsCollection(userId: String): CollectionReference? = getUserDoc(userId)?.collection("fields")
    private fun getWorkEntriesCollection(userId: String): CollectionReference? = getUserDoc(userId)?.collection("work_entries")
    private fun getPaymentsCollection(userId: String): CollectionReference? = getUserDoc(userId)?.collection("payments")
    private fun getExpensesCollection(userId: String): CollectionReference? = getUserDoc(userId)?.collection("expenses")
    private fun getTractorsCollection(userId: String): CollectionReference? = getUserDoc(userId)?.collection("tractors")
    private fun getSettingsDoc(userId: String): DocumentReference? = getUserDoc(userId)?.collection("settings")?.document("profile")

    // --- User Profile Document in Firestore (Appears directly in Firebase Console) ---
    suspend fun saveUserProfile(
        userId: String,
        email: String,
        name: String,
        tractorName: String = "",
        extraStats: Map<String, Any> = emptyMap()
    ) = withContext(Dispatchers.IO) {
        try {
            val doc = getUserDoc(userId) ?: return@withContext
            val userMap = hashMapOf<String, Any>(
                "userId" to userId,
                "email" to email,
                "name" to name,
                "tractorName" to tractorName,
                "lastActive" to System.currentTimeMillis(),
                "app" to "TractorMate",
                "synced" to true
            )
            if (extraStats.isNotEmpty()) {
                userMap.putAll(extraStats)
            }
            doc.set(userMap, SetOptions.merge()).await()
            Log.d(tag, "Saved root user profile for $email (UID: $userId) to Firestore")
        } catch (e: Exception) {
            Log.e(tag, "Error saving user profile doc in Firestore", e)
        }
    }

    // --- Granular Writes ---

    suspend fun saveFarmer(userId: String, farmer: Farmer) = withContext(Dispatchers.IO) {
        try {
            val col = getFarmersCollection(userId) ?: return@withContext
            val map = hashMapOf(
                "id" to farmer.id,
                "name" to farmer.name,
                "phone" to farmer.phone,
                "village" to farmer.village,
                "notes" to farmer.notes,
                "createdAt" to farmer.createdAt,
                "updatedAt" to farmer.updatedAt,
                "isDeleted" to farmer.isDeleted
            )
            col.document(farmer.id.toString()).set(map, SetOptions.merge()).await()
            Log.d(tag, "Saved farmer ${farmer.id} to Firestore for user $userId")
        } catch (e: Exception) {
            Log.e(tag, "Error saving farmer ${farmer.id}", e)
        }
    }

    suspend fun saveField(userId: String, field: Field) = withContext(Dispatchers.IO) {
        try {
            val col = getFieldsCollection(userId) ?: return@withContext
            val map = hashMapOf(
                "id" to field.id,
                "farmerId" to field.farmerId,
                "name" to field.name,
                "area" to field.area,
                "unit" to field.unit,
                "notes" to field.notes,
                "createdAt" to field.createdAt,
                "updatedAt" to field.updatedAt,
                "isDeleted" to field.isDeleted
            )
            col.document(field.id.toString()).set(map, SetOptions.merge()).await()
            Log.d(tag, "Saved field ${field.id} to Firestore for user $userId")
        } catch (e: Exception) {
            Log.e(tag, "Error saving field ${field.id}", e)
        }
    }

    suspend fun saveWorkEntry(userId: String, entry: WorkEntry) = withContext(Dispatchers.IO) {
        try {
            val col = getWorkEntriesCollection(userId) ?: return@withContext
            val map = hashMapOf(
                "id" to entry.id,
                "date" to entry.date,
                "farmerId" to entry.farmerId,
                "fieldId" to (entry.fieldId ?: 0L),
                "workType" to entry.workType,
                "area" to entry.area,
                "rate" to entry.rate,
                "amount" to entry.amount,
                "tractorId" to entry.tractorId,
                "notes" to entry.notes,
                "createdAt" to entry.createdAt,
                "updatedAt" to entry.updatedAt,
                "isDeleted" to entry.isDeleted
            )
            col.document(entry.id.toString()).set(map, SetOptions.merge()).await()
            Log.d(tag, "Saved work entry ${entry.id} to Firestore for user $userId")
        } catch (e: Exception) {
            Log.e(tag, "Error saving work entry ${entry.id}", e)
        }
    }

    suspend fun savePayment(userId: String, payment: Payment) = withContext(Dispatchers.IO) {
        try {
            val col = getPaymentsCollection(userId) ?: return@withContext
            val map = hashMapOf(
                "id" to payment.id,
                "date" to payment.date,
                "farmerId" to payment.farmerId,
                "amount" to payment.amount,
                "paymentMethod" to payment.paymentMethod,
                "notes" to payment.notes,
                "createdAt" to payment.createdAt,
                "updatedAt" to payment.updatedAt,
                "isDeleted" to payment.isDeleted
            )
            col.document(payment.id.toString()).set(map, SetOptions.merge()).await()
            Log.d(tag, "Saved payment ${payment.id} to Firestore for user $userId")
        } catch (e: Exception) {
            Log.e(tag, "Error saving payment ${payment.id}", e)
        }
    }

    suspend fun saveExpense(userId: String, expense: Expense) = withContext(Dispatchers.IO) {
        try {
            val col = getExpensesCollection(userId) ?: return@withContext
            val map = hashMapOf(
                "id" to expense.id,
                "date" to expense.date,
                "category" to expense.category,
                "amount" to expense.amount,
                "notes" to expense.notes,
                "createdAt" to expense.createdAt,
                "updatedAt" to expense.updatedAt,
                "isDeleted" to expense.isDeleted
            )
            col.document(expense.id.toString()).set(map, SetOptions.merge()).await()
            Log.d(tag, "Saved expense ${expense.id} to Firestore for user $userId")
        } catch (e: Exception) {
            Log.e(tag, "Error saving expense ${expense.id}", e)
        }
    }

    suspend fun saveTractor(userId: String, tractor: Tractor) = withContext(Dispatchers.IO) {
        try {
            val col = getTractorsCollection(userId) ?: return@withContext
            val map = hashMapOf(
                "id" to tractor.id,
                "name" to tractor.name,
                "model" to tractor.model,
                "registrationNumber" to tractor.registrationNumber,
                "createdAt" to tractor.createdAt,
                "updatedAt" to tractor.updatedAt,
                "isDeleted" to tractor.isDeleted
            )
            col.document(tractor.id.toString()).set(map, SetOptions.merge()).await()
            Log.d(tag, "Saved tractor ${tractor.id} to Firestore for user $userId")
        } catch (e: Exception) {
            Log.e(tag, "Error saving tractor ${tractor.id}", e)
        }
    }

    suspend fun deleteFarmer(userId: String, farmerId: Long) = withContext(Dispatchers.IO) {
        try {
            getFarmersCollection(userId)?.document(farmerId.toString())?.delete()?.await()
            getFieldsCollection(userId)?.whereEqualTo("farmerId", farmerId)?.get()?.await()?.documents?.forEach {
                try { it.reference.delete().await() } catch (e: Exception) {}
            }
            getWorkEntriesCollection(userId)?.whereEqualTo("farmerId", farmerId)?.get()?.await()?.documents?.forEach {
                try { it.reference.delete().await() } catch (e: Exception) {}
            }
            getPaymentsCollection(userId)?.whereEqualTo("farmerId", farmerId)?.get()?.await()?.documents?.forEach {
                try { it.reference.delete().await() } catch (e: Exception) {}
            }
            Log.d(tag, "Deleted farmer $farmerId and associated records from Firestore")
        } catch (e: Exception) {
            Log.e(tag, "Error deleting farmer $farmerId from Firestore", e)
        }
    }

    suspend fun deleteField(userId: String, fieldId: Long) = withContext(Dispatchers.IO) {
        try {
            getFieldsCollection(userId)?.document(fieldId.toString())?.delete()?.await()
            Log.d(tag, "Deleted field $fieldId from Firestore")
        } catch (e: Exception) {
            Log.e(tag, "Error deleting field $fieldId from Firestore", e)
        }
    }

    suspend fun deleteWorkEntry(userId: String, workEntryId: Long) = withContext(Dispatchers.IO) {
        try {
            getWorkEntriesCollection(userId)?.document(workEntryId.toString())?.delete()?.await()
            Log.d(tag, "Deleted work entry $workEntryId from Firestore")
        } catch (e: Exception) {
            Log.e(tag, "Error deleting work entry $workEntryId from Firestore", e)
        }
    }

    suspend fun deletePayment(userId: String, paymentId: Long) = withContext(Dispatchers.IO) {
        try {
            getPaymentsCollection(userId)?.document(paymentId.toString())?.delete()?.await()
            Log.d(tag, "Deleted payment $paymentId from Firestore")
        } catch (e: Exception) {
            Log.e(tag, "Error deleting payment $paymentId from Firestore", e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: Long) = withContext(Dispatchers.IO) {
        try {
            getExpensesCollection(userId)?.document(expenseId.toString())?.delete()?.await()
            Log.d(tag, "Deleted expense $expenseId from Firestore")
        } catch (e: Exception) {
            Log.e(tag, "Error deleting expense $expenseId from Firestore", e)
        }
    }

    suspend fun deleteTractor(userId: String, tractorId: Long) = withContext(Dispatchers.IO) {
        try {
            getTractorsCollection(userId)?.document(tractorId.toString())?.delete()?.await()
            Log.d(tag, "Deleted tractor $tractorId from Firestore")
        } catch (e: Exception) {
            Log.e(tag, "Error deleting tractor $tractorId from Firestore", e)
        }
    }

    suspend fun saveSettings(userId: String, settingsMap: Map<String, Any>) = withContext(Dispatchers.IO) {
        try {
            val doc = getSettingsDoc(userId) ?: return@withContext
            doc.set(settingsMap, SetOptions.merge()).await()
            Log.d(tag, "Saved profile settings to Firestore for user $userId")
        } catch (e: Exception) {
            Log.e(tag, "Error saving settings", e)
        }
    }

    // --- Bulk Fetch from Firestore ---

    suspend fun fetchAllUserRecords(userId: String): Result<FirestoreUserData> = withContext(Dispatchers.IO) {
        try {
            val col = getFarmersCollection(userId) ?: return@withContext Result.failure(Exception("Cloud database not connected"))
            val farmersSnap = col.get().await()
            val farmers = farmersSnap.documents.mapNotNull { doc ->
                try {
                    val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: return@mapNotNull null
                    val name = doc.getString("name") ?: ""
                    val phone = doc.getString("phone") ?: ""
                    val village = doc.getString("village") ?: ""
                    val notes = doc.getString("notes") ?: ""
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                    val isDeleted = doc.getBoolean("isDeleted") ?: false
                    Farmer(
                        id = id,
                        name = name,
                        phone = phone,
                        village = village,
                        notes = notes,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        lastSyncedAt = System.currentTimeMillis(),
                        syncStatus = "SYNCED",
                        isDeleted = isDeleted
                    )
                } catch (e: Exception) {
                    null
                }
            }

            val fieldsSnap = getFieldsCollection(userId)?.get()?.await()
            val fields = fieldsSnap?.documents?.mapNotNull { doc ->
                try {
                    val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: return@mapNotNull null
                    val farmerId = doc.getLong("farmerId") ?: 0L
                    val name = doc.getString("name") ?: ""
                    val area = doc.getDouble("area") ?: 0.0
                    val unit = doc.getString("unit") ?: "Bigha"
                    val notes = doc.getString("notes") ?: ""
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                    val isDeleted = doc.getBoolean("isDeleted") ?: false
                    Field(
                        id = id,
                        farmerId = farmerId,
                        name = name,
                        area = area,
                        unit = unit,
                        notes = notes,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        lastSyncedAt = System.currentTimeMillis(),
                        syncStatus = "SYNCED",
                        isDeleted = isDeleted
                    )
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList()

            val workSnap = getWorkEntriesCollection(userId)?.get()?.await()
            val workEntries = workSnap?.documents?.mapNotNull { doc ->
                try {
                    val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: return@mapNotNull null
                    val date = doc.getLong("date") ?: System.currentTimeMillis()
                    val farmerId = doc.getLong("farmerId") ?: 0L
                    val fieldId = doc.getLong("fieldId")?.takeIf { it > 0 }
                    val workType = doc.getString("workType") ?: "Ploughing"
                    val area = doc.getDouble("area") ?: 0.0
                    val rate = doc.getDouble("rate") ?: 0.0
                    val amount = doc.getDouble("amount") ?: (area * rate)
                    val tractorId = doc.getLong("tractorId") ?: 1L
                    val notes = doc.getString("notes") ?: ""
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                    val isDeleted = doc.getBoolean("isDeleted") ?: false
                    WorkEntry(
                        id = id,
                        date = date,
                        farmerId = farmerId,
                        fieldId = fieldId,
                        workType = workType,
                        area = area,
                        rate = rate,
                        amount = amount,
                        tractorId = tractorId,
                        notes = notes,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        lastSyncedAt = System.currentTimeMillis(),
                        syncStatus = "SYNCED",
                        isDeleted = isDeleted
                    )
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList()

            val paymentsSnap = getPaymentsCollection(userId)?.get()?.await()
            val payments = paymentsSnap?.documents?.mapNotNull { doc ->
                try {
                    val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: return@mapNotNull null
                    val date = doc.getLong("date") ?: System.currentTimeMillis()
                    val farmerId = doc.getLong("farmerId") ?: 0L
                    val amount = doc.getDouble("amount") ?: 0.0
                    val paymentMethod = doc.getString("paymentMethod") ?: "Cash"
                    val notes = doc.getString("notes") ?: ""
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                    val isDeleted = doc.getBoolean("isDeleted") ?: false
                    Payment(
                        id = id,
                        date = date,
                        farmerId = farmerId,
                        amount = amount,
                        paymentMethod = paymentMethod,
                        notes = notes,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        lastSyncedAt = System.currentTimeMillis(),
                        syncStatus = "SYNCED",
                        isDeleted = isDeleted
                    )
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList()

            val expensesSnap = getExpensesCollection(userId)?.get()?.await()
            val expenses = expensesSnap?.documents?.mapNotNull { doc ->
                try {
                    val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: return@mapNotNull null
                    val date = doc.getLong("date") ?: System.currentTimeMillis()
                    val category = doc.getString("category") ?: "Diesel"
                    val amount = doc.getDouble("amount") ?: 0.0
                    val notes = doc.getString("notes") ?: ""
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                    val isDeleted = doc.getBoolean("isDeleted") ?: false
                    Expense(
                        id = id,
                        date = date,
                        category = category,
                        amount = amount,
                        notes = notes,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        lastSyncedAt = System.currentTimeMillis(),
                        syncStatus = "SYNCED",
                        isDeleted = isDeleted
                    )
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList()

            val tractorsSnap = getTractorsCollection(userId)?.get()?.await()
            val tractors = tractorsSnap?.documents?.mapNotNull { doc ->
                try {
                    val id = doc.getLong("id") ?: doc.id.toLongOrNull() ?: return@mapNotNull null
                    val name = doc.getString("name") ?: ""
                    val model = doc.getString("model") ?: ""
                    val regNo = doc.getString("registrationNumber") ?: ""
                    val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    val updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                    val isDeleted = doc.getBoolean("isDeleted") ?: false
                    Tractor(
                        id = id,
                        name = name,
                        model = model,
                        registrationNumber = regNo,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        lastSyncedAt = System.currentTimeMillis(),
                        syncStatus = "SYNCED",
                        isDeleted = isDeleted
                    )
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList()

            val settingsSnap = getSettingsDoc(userId)?.get()?.await()
            val settingsData = settingsSnap?.data ?: emptyMap()

            val userData = FirestoreUserData(
                farmers = farmers,
                fields = fields,
                workEntries = workEntries,
                payments = payments,
                expenses = expenses,
                tractors = tractors,
                settings = settingsData
            )

            Result.success(userData)
        } catch (e: Exception) {
            Log.e(tag, "Error fetching user records from Firestore", e)
            Result.failure(e)
        }
    }

    // --- Bulk Push to Firestore ---

    suspend fun pushAllLocalRecords(
        userId: String,
        repository: AppRepository,
        settingsMap: Map<String, Any>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val farmers = repository.getAllFarmersRaw()
            farmers.forEach { saveFarmer(userId, it) }

            val fields = repository.getAllFieldsRaw()
            fields.forEach { saveField(userId, it) }

            val workEntries = repository.getAllWorkEntriesRaw()
            workEntries.forEach { saveWorkEntry(userId, it) }

            val payments = repository.getAllPaymentsRaw()
            payments.forEach { savePayment(userId, it) }

            val expenses = repository.getAllExpensesRaw()
            expenses.forEach { saveExpense(userId, it) }

            val tractors = repository.getAllTractorsRaw()
            tractors.forEach { saveTractor(userId, it) }

            saveSettings(userId, settingsMap)

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Error pushing all local records to Firestore", e)
            Result.failure(e)
        }
    }

    // --- Bidirectional Synchronizer ---

    suspend fun syncBidirectional(
        userId: String,
        repository: AppRepository,
        getSettings: () -> Map<String, Any>,
        applySettings: (Map<String, Any>) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // 1. Fetch remote data from Firestore
            val remoteResult = fetchAllUserRecords(userId)
            if (remoteResult.isSuccess) {
                val remoteData = remoteResult.getOrThrow()

                // Merge remote into local Room DB
                remoteData.farmers.forEach { repository.insertFarmer(it) }
                remoteData.fields.forEach { repository.insertField(it) }
                remoteData.workEntries.forEach { repository.insertWorkEntry(it) }
                remoteData.payments.forEach { repository.insertPayment(it) }
                remoteData.expenses.forEach { repository.insertExpense(it) }
                remoteData.tractors.forEach { repository.insertTractor(it) }

                if (remoteData.settings.isNotEmpty()) {
                    applySettings(remoteData.settings)
                }
            }

            // 2. Push any local records up to Firestore
            val currentSettings = getSettings()
            pushAllLocalRecords(userId, repository, currentSettings)

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Error performing bidirectional sync", e)
            Result.failure(e)
        }
    }
}
