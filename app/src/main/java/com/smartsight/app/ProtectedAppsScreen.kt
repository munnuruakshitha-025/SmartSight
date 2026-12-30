package com.smartsight.app

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ProtectedAppsScreen(onBack: () -> Unit) {

    val context = LocalContext.current
    val background = Color(0xFF0B1020)
    val accent = Color(0xFF7C83FF)
    val muted = Color(0xFFB7BED1)

    val apps = remember(PrivacySession.isInitialized) {

        if (!PrivacySession.isInitialized) {
            emptyList()
        } else {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            context.packageManager
                .queryIntentActivities(intent, 0)
                .filter {
                    it.activityInfo.packageName != context.packageName
                }
                .map {
                    it.loadLabel(context.packageManager).toString()
                }
                .distinct()
                .sorted()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(24.dp)
    ) {

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = accent
            )
        ) {
            Text("← Back")
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "Protected Apps",
            color = Color.White,
            fontSize = 28.sp
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Apps protected by SmartSight.",
            color = muted
        )

        Spacer(Modifier.height(20.dp))

        if (!PrivacySession.isInitialized) {

            Text(
                "Complete Face Recognition first.",
                color = Color.Red
            )

        } else {

            LazyColumn {

                items(apps) { appName ->

                    val hidden =
                        PrivacyContentFilter.isRestricted(
                            category = "Apps",
                            itemName = appName,
                            decisions = PrivacySession.privacyDecisions
                        )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF252E45)
                        )
                    ) {

                        Column(
                            Modifier.padding(16.dp)
                        ) {

                            Text(
                                text = if (hidden)
                                    "🔒 App Restricted"
                                else appName,
                                color = if (hidden)
                                    Color(0xFFFF7777)
                                else Color.White,
                                fontSize = 18.sp
                            )

                            Text(
                                text = if (hidden)
                                    "Hidden by SmartSight"
                                else "Access Allowed",
                                color = muted
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

