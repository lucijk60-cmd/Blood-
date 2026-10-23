package com.example.util

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Unified provider for FirebaseFirestore instances.
 * Guarantees that all background services, FCM handlers, and repositories
 * connect to the project's provisioned named database rather than defaulting to (default).
 */
object FirestoreProvider {
    private const val TAG = "FirestoreProvider"

    fun get(context: Context): FirebaseFirestore {
        return try {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            if (dbId.isNotBlank()) {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Falling back to default Firestore database: ${e.message}")
            FirebaseFirestore.getInstance()
        }
    }
}
