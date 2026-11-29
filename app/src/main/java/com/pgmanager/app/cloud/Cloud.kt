package com.pgmanager.app.cloud

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.tasks.Tasks
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.pgmanager.app.data.Property
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Firebase availability, sign-in and the small cross-property lookups (marketplace, memberships, booking refs). */
object Cloud {
    private const val TAG = "PGCloud"

    /** Tests set this to run the app on the on-device store. */
    @Volatile var forceLocal = false

    lateinit var appContext: Context

    /** Outlives screens, so uploads finish even after the user navigates away. */
    val background = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    fun available(ctx: Context = appContext): Boolean = !forceLocal && try {
        FirebaseApp.getApps(ctx).isNotEmpty()
    } catch (e: Throwable) { false }

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    val storage: FirebaseStorage get() = FirebaseStorage.getInstance()

    val user: FirebaseUser? get() = if (available()) auth.currentUser else null
    val email: String get() = user?.email?.lowercase() ?: ""

    /** Google sign-in with Credential Manager (the "Sign in with Google" sheet, then the account picker as a fallback), then Firebase Auth. */
    suspend fun signInWithGoogle(activity: Activity): FirebaseUser {
        val id = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
        require(id != 0) { "Google sign-in isn't configured (google-services.json missing)" }
        val clientId = activity.getString(id)
        val cm = CredentialManager.create(activity)
        val result = try {
            cm.getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build()).build())
        } catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) {
            throw e
        } catch (e: androidx.credentials.exceptions.GetCredentialException) {
            Log.w(TAG, "Sign in with Google sheet failed, trying account picker", e)
            val option = com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder()
                .setServerClientId(clientId).setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
            cm.getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        }
        val cred = result.credential
        check(cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unexpected sign-in response (${cred.type})" }
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val res = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val u = res.user ?: error("Sign-in failed")
        db.collection("users").document(u.uid).set(
            mapOf("email" to (u.email ?: "").lowercase(), "name" to (u.displayName ?: ""), "lastSeen" to System.currentTimeMillis()),
            com.google.firebase.firestore.SetOptions.merge(),
        )
        return u
    }

    suspend fun signOut(activity: Activity) {
        auth.signOut()
        try { CredentialManager.create(activity).clearCredentialState(androidx.credentials.ClearCredentialStateRequest()) } catch (e: Exception) { }
    }

    // ----- Lookups -----
    fun properties() = db.collection("properties")

    suspend fun myProperties(uid: String): List<Property> =
        properties().whereEqualTo("ownerUid", uid).get().await().documents.mapNotNull { doc ->
            doc.data?.let { FsMap.decode(Property.serializer(), it).copy(id = doc.id) }
        }

    suspend fun marketplace(): List<Property> =
        properties().whereEqualTo("listed", true).get().await().documents.mapNotNull { doc ->
            doc.data?.let { runCatching { FsMap.decode(Property.serializer(), it).copy(id = doc.id) }.getOrNull() }
        }.filter { it.name.isNotBlank() }

    @Serializable
    data class Link(val pid: String = "", val rid: String = "", val propertyName: String = "", val name: String = "", val room: String = "")

    suspend fun myResidencies(email: String): List<Link> =
        if (email.isBlank()) emptyList()
        else db.collection("memberships").document(email).collection("links").get().await().documents.mapNotNull { d ->
            d.data?.let { FsMap.decode(Link.serializer(), it) }
        }

    @Serializable
    data class BookingRef(val pid: String = "", val bid: String = "", val propertyName: String = "", val room: String = "", val createdAt: String = "")

    suspend fun myBookingRefs(uid: String): List<BookingRef> =
        db.collection("users").document(uid).collection("bookingRefs").get().await().documents.mapNotNull { d ->
            d.data?.let { FsMap.decode(BookingRef.serializer(), it) }
        }.sortedByDescending { it.createdAt }

    fun newPropertyId(): String = properties().document().id

    suspend fun createProperty(p: Property) {
        properties().document(p.id).set(FsMap.encode(Property.serializer(), p)).await()
    }

    // ----- Files -----
    fun isRemote(path: String?) = path != null && path.startsWith("gs:")

    fun cacheFile(remote: String): File {
        val h = MessageDigest.getInstance("SHA-1").digest(remote.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(File(appContext.cacheDir, "remote").apply { mkdirs() }, h + "." + remote.substringAfterLast('.', "img"))
    }

    /** Local file for a stored path, downloading it if needed. Never call on the main thread for a remote path. */
    fun localFor(path: String?): File? {
        if (path.isNullOrBlank()) return null
        if (!isRemote(path)) return File(path).takeIf { it.exists() }
        val f = cacheFile(path)
        if (f.exists() && f.length() > 0) return f
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() || !available()) return null
        return try {
            val tmp = File(f.parentFile, f.name + ".part")
            Tasks.await(storage.reference.child(path.removePrefix("gs:")).getFile(tmp), 60, TimeUnit.SECONDS)
            tmp.renameTo(f); f
        } catch (e: Exception) {
            Log.w(TAG, "download failed $path", e); null
        }
    }

    /** Uploads a local file to [remote] (a Storage path) and returns the "gs:" path to store. */
    suspend fun upload(local: String, remote: String): String {
        val f = File(local)
        storage.reference.child(remote).putFile(Uri.fromFile(f)).await()
        val gs = "gs:$remote"
        try { f.copyTo(cacheFile(gs), overwrite = true) } catch (e: Exception) { }
        return gs
    }
}
