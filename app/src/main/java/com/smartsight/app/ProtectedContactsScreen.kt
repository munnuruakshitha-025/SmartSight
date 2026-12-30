package com.smartsight.app

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract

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

data class ProtectedContact(
    val name: String,
    val phone: String
)

@Composable
fun ProtectedContactsScreen(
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
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var contacts by remember {
        mutableStateOf(emptyList<ProtectedContact>())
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
            contacts = emptyList()
            return@LaunchedEffect
        }

        val loadedContacts =
            mutableListOf<ProtectedContact>()

        try {

            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME +
                        " ASC"
            )?.use { cursor ->

                val nameIndex =
                    cursor.getColumnIndexOrThrow(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                    )

                val phoneIndex =
                    cursor.getColumnIndexOrThrow(
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    )

                while (cursor.moveToNext()) {

                    val name =
                        cursor.getString(nameIndex)
                            ?: "Unknown"

                    val phone =
                        cursor.getString(phoneIndex)
                            ?: ""

                    loadedContacts.add(
                        ProtectedContact(name, phone)
                    )
                }
            }

            contacts = loadedContacts.distinct()
            error = null

        } catch (e: Exception) {

            contacts = emptyList()
            error = "Could not load contacts."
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
            text = "Protected Contacts",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Contacts protected by SmartSight.",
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
                            Manifest.permission.READ_CONTACTS
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent
                    )
                ) {
                    Text("Allow Contacts Permission")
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

                    items(contacts) { contact ->

                        val hidden =
                            PrivacyContentFilter.isRestricted(
                                category = "Contacts",
                                itemName = contact.name,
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
                                        text = "🔒 Contact Restricted",
                                        color = Color(0xFFFF7777),
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "Hidden by SmartSight",
                                        color = muted
                                    )

                                } else {

                                    Text(
                                        text = contact.name,
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Spacer(Modifier.height(5.dp))

                                    Text(
                                        text = contact.phone,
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