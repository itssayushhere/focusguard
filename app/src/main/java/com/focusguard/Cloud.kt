package com.focusguard

import android.app.Activity
import android.content.Context
import android.os.CancellationSignal
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Google sign-in + backup of the planner to Firestore at users/{uid} (see firestore.rules).
 * The phone copy stays the working copy; the cloud is a backup that also moves data to a new phone.
 */
object Cloud {
    private const val TAG = "FocusGuardCloud"
    private const val SYNCED_UID = "synced_uid"

    /** Null when signed out, or when Firebase isn't set up (e.g. in JVM tests). */
    fun user(c: Context) = if (FirebaseApp.getApps(c).isEmpty()) null else FirebaseAuth.getInstance().currentUser

    // shortcut: whole planner as one JSON string in one document (1 MB limit, years of entries); split per item if it ever nears that.
    private fun doc(uid: String) = FirebaseFirestore.getInstance().collection("users").document(uid)

    /** Shows Google's account picker, then signs in to Firebase. onDone gets null on success or a message to show. */
    fun signIn(a: Activity, onDone: (String?) -> Unit) {
        val option = GetSignInWithGoogleOption.Builder(a.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        CredentialManager.create(a).getCredentialAsync(a, request, CancellationSignal(), a.mainExecutor,
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    val cred = result.credential
                    if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        onDone("Unexpected sign-in result. Please try again."); return
                    }
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .addOnSuccessListener { onDone(null) }
                        .addOnFailureListener { Log.w(TAG, "Firebase sign-in failed", it); onDone("Sign-in failed: ${it.message}") }
                }

                override fun onError(e: GetCredentialException) {
                    Log.w(TAG, "Google sign-in failed", e)
                    onDone(if (e is GetCredentialCancellationException) null else "Sign-in failed: ${e.message}")
                }
            })
    }

    /** Signs out of Firebase and forgets the chosen Google account. The data on the phone stays. */
    fun signOut(c: Context) {
        FirebaseAuth.getInstance().signOut()
        WatchList.prefs(c).edit().remove(SYNCED_UID).apply()
        CredentialManager.create(c).clearCredentialStateAsync(ClearCredentialStateRequest(), null, c.mainExecutor,
            object : CredentialManagerCallback<Void?, ClearCredentialException> {
                override fun onResult(result: Void?) {}
                override fun onError(e: ClearCredentialException) { Log.w(TAG, "Clearing credentials failed", e) }
            })
    }

    /** Uploads the phone copy. Firestore queues it while offline and sends it when back online. */
    fun push(c: Context, p: Planner) {
        val u = user(c) ?: return
        doc(u.uid).set(mapOf("planner" to p.toJson(), "updatedAt" to p.updatedAt))
            .addOnFailureListener { Log.w(TAG, "Backup failed", it) }
    }

    /**
     * Brings phone and cloud in line, then calls onChanged with a new planner if the phone copy changed.
     * First sync of this account on this phone: merge both. Afterwards: the newer copy wins.
     */
    fun sync(c: Context, local: Planner, onChanged: (Planner) -> Unit) {
        val u = user(c) ?: return
        doc(u.uid).get().addOnSuccessListener { snap ->
            val remote = snap.getString("planner")?.let { runCatching { Planner.fromJson(it) }.getOrNull() }
            val prefs = WatchList.prefs(c)
            when {
                remote == null -> push(c, local)
                prefs.getString(SYNCED_UID, null) != u.uid -> {
                    val merged = local.merge(remote)
                    merged.save(c, touch = true); push(c, merged); onChanged(merged)
                }
                remote.updatedAt > local.updatedAt -> { remote.save(c, touch = false); onChanged(remote) }
                local.updatedAt > remote.updatedAt -> push(c, local)
            }
            prefs.edit().putString(SYNCED_UID, u.uid).apply()
        }.addOnFailureListener { Log.w(TAG, "Sync failed; keeping the phone copy", it) }
    }
}
