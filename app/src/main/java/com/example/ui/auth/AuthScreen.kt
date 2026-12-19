package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.LocalAppSemanticColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val semantic = LocalAppSemanticColors.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, semantic.cardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.blood_donor_icon_1791988947838),
                        contentDescription = "ব্লাড ডোনার অ্যালার্ট লোগো",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "ব্লাড ডোনার অ্যালার্ট",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "জরুরি রক্তের প্রয়োজনে রক্তদাতা ও রোগীর পরিবারের দ্রুত সংযোগ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = semantic.subtleSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FeatureRow(
                            icon = Icons.Rounded.LocationOn,
                            text = "৩০ কিমি ব্যাসার্ধে রিয়েল-টাইম জরুরি অ্যালার্ট"
                        )
                        FeatureRow(
                            icon = Icons.Rounded.NotificationsActive,
                            text = "রক্তের গ্রুপ ম্যাচিং পুশ নোটিফিকেশন ও WhatsApp সংযোগ"
                        )
                        FeatureRow(
                            icon = Icons.Rounded.Favorite,
                            text = "রক্তদানের আগে ও পরে নির্ভরযোগ্য স্বাস্থ্য ও পুষ্টি নির্দেশিকা"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (errorMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = MaterialTheme.shapes.small,
                        color = semantic.dangerContainer,
                        border = BorderStroke(1.dp, semantic.dangerBorder)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = semantic.onDangerContainer,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        isLoading = true
                        errorMessage = null
                        signInWithGoogle(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onError = { err ->
                                isLoading = false
                                errorMessage = err
                            },
                            onCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Google অ্যাকাউন্টে প্রবেশ করুন",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "নিরাপদ Google প্রমাণীকরণের মাধ্যমে আপনার তথ্য সুরক্ষিত থাকে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private suspend fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit
) {
    if (FirebaseAuth.getInstance().currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: return
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        ""
    }
    if (clientId.isBlank()) return

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    try {
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
            FirebaseAuth.getInstance().signInWithCredential(authCredential).await()
            onAuthSuccess()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.d("Auth", "Silent auto sign-in skipped: ${e.message}")
    }
}

private fun signInWithGoogle(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit
) {
    val activity = context.findActivity()
    if (activity == null) {
        onError("অ্যাক্টিভিটি সনাক্ত করা যায়নি। অনুগ্রহ করে অ্যাপটি পুনরায় চালু করুন।")
        return
    }

    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        ""
    }
    if (clientId.isBlank()) {
        onError("অ্যাপ কনফিগারেশন অনুপস্থিত (default_web_client_id)।")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        val startMs = System.currentTimeMillis()
        try {
            val result = try {
                credentialManager.getCredential(activity, primaryRequest)
            } catch (primaryEx: Exception) {
                if (primaryEx is CancellationException) throw primaryEx
                val shouldTryFallback = primaryEx is NoCredentialException ||
                    primaryEx is GetCredentialUnsupportedException ||
                    primaryEx is GetCredentialProviderConfigurationException
                if (!shouldTryFallback) throw primaryEx

                Log.w("Auth", "Primary Google Sign-In failed (${primaryEx.javaClass.simpleName}), trying GetGoogleIdOption fallback", primaryEx)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest)
            }

            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                FirebaseAuth.getInstance().signInWithCredential(authCredential).await()
                onSuccess()
            } else {
                onError("অপ্রত্যাশিত ক্রেডেনশিয়াল টাইপ পাওয়া গেছে।")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val elapsedMs = System.currentTimeMillis() - startMs
            val rawMsg = e.message.orEmpty()
            Log.w("Auth", "Google Sign-In cancelled or dismissed after ${elapsedMs}ms: $rawMsg", e)
            val looksLikeConfigOrReauthError = rawMsg.contains("16") ||
                rawMsg.contains("10") ||
                rawMsg.contains("28444") ||
                rawMsg.contains("reauth", ignoreCase = true) ||
                rawMsg.contains("developer", ignoreCase = true) ||
                rawMsg.contains("matching credential", ignoreCase = true) ||
                rawMsg.contains("not configured", ignoreCase = true) ||
                elapsedMs < 400L

            if (looksLikeConfigOrReauthError) {
                onError(buildReadableAuthError(e))
            } else {
                onCancelled()
            }
        } catch (e: NoCredentialException) {
            Log.e("Auth", "No Google credential available", e)
            onError(
                "এই ডিভাইসে সক্রিয় Google অ্যাকাউন্ট পাওয়া যায়নি বা Google Play Services প্রস্তুত নয়। " +
                    "ফোনের Settings > Google-এ অ্যাকাউন্ট যোগ করে আবার চেষ্টা করুন।"
            )
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Credential Manager error: ${e.type} - ${e.message}", e)
            onError(buildReadableAuthError(e))
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onError(buildReadableAuthError(e))
        }
    }
}

private fun buildReadableAuthError(e: Exception): String {
    val raw = e.message.orEmpty()
    return when {
        raw.contains("28444") || raw.contains("Developer console", ignoreCase = true) ||
            raw.contains("ERROR_APP_NOT_AUTHORIZED", ignoreCase = true) || raw.contains("[10]") ->
            "Firebase / Google Sign-In কনফিগারেশনে (SHA-1 ফিঙ্গারপ্রিন্ট বা OAuth) অমিল রয়েছে। ($raw)"
        raw.contains("16") || raw.contains("reauth", ignoreCase = true) ||
            raw.contains("matching credential", ignoreCase = true) ->
            "Google অ্যাকাউন্ট যাচাই সম্পন্ন হয়নি ($raw)। ডিভাইসে Google Play Services আপডেট ও অ্যাকাউন্ট সক্রিয় আছে কিনা দেখুন, অথবা Release APK হলে Firebase-এ SHA-1 যুক্ত করুন।"
        raw.contains("network", ignoreCase = true) || raw.contains("7:") ->
            "ইন্টারনেট সংযোগের সমস্যার কারণে লগইন করা যায়নি। নেটওয়ার্ক যাচাই করে আবার চেষ্টা করুন।"
        raw.isNotBlank() ->
            "লগইন ব্যর্থ হয়েছে: $raw"
        else ->
            "সাইন ইন ব্যর্থ হয়েছে। দয়া করে পুনরায় চেষ্টা করুন।"
    }
}
