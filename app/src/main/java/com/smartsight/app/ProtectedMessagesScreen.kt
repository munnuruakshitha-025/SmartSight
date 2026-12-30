package com.smartsight.app

import android.Manifest
import android.content.pm.PackageManager
import android.provider.Telephony

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ProtectedMessage(
    val sender: String,
    val date: String
)

@Composable
fun ProtectedMessagesScreen(
    onBack: () -> Unit
) {

    val context = LocalContext.current

    val background = Color(0xFF0B1020)
    val accent = Color(0xFF7C83FF)
    val muted = Color(0xFFB7BED1)

    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var messages by remember {
        mutableStateOf(emptyList<ProtectedMessage>())
    }

    var error by remember {
        mutableStateOf<String?>(null)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            permissionGranted = granted
        }

    LaunchedEffect(permissionGranted) {

        if (!permissionGranted ||
            !PrivacySession.isInitialized
        ) {
            messages = emptyList()
            return@LaunchedEffect
        }

        val loadedMessages =
            mutableListOf<ProtectedMessage>()

        try {

            val projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.DATE
            )

            val formatter = SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()
            )

            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->

                val addressIndex =
                    cursor.getColumnIndexOrThrow(
                        Telephony.Sms.ADDRESS
                    )

                val dateIndex =
                    cursor.getColumnIndexOrThrow(
                        Telephony.Sms.DATE
                    )

                while (cursor.moveToNext()) {

                    val sender =
                        cursor.getString(addressIndex)
                            ?: "Unknown"

                    val timestamp =
                        cursor.getLong(dateIndex)

                    val formattedDate =
                        formatter.format(Date(timestamp))

                    loadedMessages.add(
                        ProtectedMessage(
                            sender = sender,
                            date = formattedDate
                        )
                    )
                }
            }

            messages = loadedMessages
            error = null

        } catch (e: Exception) {

            messages = emptyList()
            error = "Could not load messages."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(24.dp)
    ) {

        OutlinedButton(onClick = onBack) {
            Text("← Back", color = Color.White)
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Protected Messages",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Messages protected by SmartSight.",
            color = muted
        )

        Spacer(Modifier.height(20.dp))

        when {

            !PrivacySession.isInitialized -> {

                Text(
                    text = "Privacy session required. " +
                            "Complete Face Recognition first.",
                    color = Color(0xFFFF7777)
                )
            }

            !permissionGranted -> {

                Button(
                    onClick = {
                        permissionLauncher.launch(
                            Manifest.permission.READ_SMS
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent
                    )
                ) {
                    Text("Allow SMS Permission")
                }
            }

            error != null -> {

                Text(
                    text = error ?: "",
                    color = Color(0xFFFF7777)
                )
            }

            else -> {

                val decisions =
                    PrivacySession.privacyDecisions

                LazyColumn {

                    items(messages) { message ->

                        val hidden =
                            PrivacyContentFilter.isRestricted(
                                category = "Messages",
                                itemName = message.sender,
                                decisions = decisions
                            )

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFF252E45)
                            )
                        ) {

                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {

                                if (hidden) {

                                    Text(
                                        text = "🔒 Message Restricted",
                                        color = Color(0xFFFF7777),
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "Hidden by SmartSight",
                                        color = muted
                                    )

                                } else {

                                    Text(
                                        text = message.sender,
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Spacer(Modifier.height(5.dp))

                                    Text(
                                        text = message.date,
                                        color = muted
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}