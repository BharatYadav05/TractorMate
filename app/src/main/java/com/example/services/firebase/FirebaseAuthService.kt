package com.example.services.firebase

import android.content.Context
import android.util.Log
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.tasks.await

class FirebaseAuthService(private val context: Context? = null) {

    private val tag = "FirebaseAuthService"

    private fun getFirebaseAuth(): FirebaseAuth? {
        return try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            try {
                context?.let { ctx ->
                    if (FirebaseApp.getApps(ctx).isEmpty()) {
                        val options = FirebaseOptions.Builder()
                            .setApplicationId("1:14694293389:android:b1d1514514a580294aa7c4")
                            .setApiKey("AIzaSyCf0pekvdqxRCOnT_Ip0mL48l-rniLgWcc")
                            .setProjectId("tractormate-54881")
                            .setStorageBucket("tractormate-54881.firebasestorage.app")
                            .build()
                        FirebaseApp.initializeApp(ctx, options)
                    }
                }
                FirebaseAuth.getInstance()
            } catch (inner: Exception) {
                Log.w(tag, "FirebaseAuth not available: ${inner.message}")
                null
            }
        }
    }

    val currentUser: FirebaseUser?
        get() = try {
            getFirebaseAuth()?.currentUser
        } catch (e: Exception) {
            null
        }

    val isUserSignedIn: Boolean
        get() = currentUser != null

    val userId: String?
        get() = try {
            currentUser?.uid
        } catch (e: Exception) {
            null
        }

    val userEmail: String?
        get() = try {
            currentUser?.email
        } catch (e: Exception) {
            null
        }

    val userDisplayName: String?
        get() = try {
            currentUser?.displayName
        } catch (e: Exception) {
            null
        }

    suspend fun signUpWithEmail(email: String, password: String, displayName: String): Result<FirebaseUser> {
        val auth = getFirebaseAuth() ?: return Result.failure(Exception("Firebase is not initialized. Please verify configuration or internet."))
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return Result.failure(Exception("Failed to retrieve user after registration"))
            
            if (displayName.isNotBlank()) {
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName.trim())
                    .build()
                user.updateProfile(profileUpdates).await()
            }
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        val auth = getFirebaseAuth() ?: return Result.failure(Exception("Firebase is not initialized. Please verify configuration or internet."))
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return Result.failure(Exception("Failed to retrieve user after login"))
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<FirebaseUser> {
        val auth = getFirebaseAuth() ?: return Result.failure(Exception("Firebase is not initialized. Please verify configuration or internet."))
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: return Result.failure(Exception("Could not retrieve user from Google Auth"))
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val auth = getFirebaseAuth() ?: return Result.failure(Exception("Firebase is not initialized. Please verify configuration or internet."))
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        try {
            getFirebaseAuth()?.signOut()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
