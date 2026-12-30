package com.smartsight.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ProtectedContentScreen(
    onBack: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenApps: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1020))
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF7C83FF)
            )
        ) {
            Text("← Back")
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "🛡️ Protected Content",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Manage your protected content categories.",
            color = Color(0xFFB7BED1)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onOpenGallery,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF7C83FF)
            )
        ) {
            Text("📷 Open Protected Gallery")
        }

        Spacer(modifier = Modifier.height(24.dp))

        val categories = listOf(
            "📷 Photos",
            "🎥 Videos",
            "📁 Files",
            "👥 Contacts",
            "💬 Messages",
            "📱 Apps"
        )

        categories.forEach { category ->

            Card(
                onClick = {
                    when (category) {
                        "📷 Photos" -> onOpenGallery()
                        "🎥 Videos" -> onOpenVideos()
                        "📁 Files" -> onOpenFiles()
                        "👥 Contacts" -> onOpenContacts()
                        "💬 Messages" -> onOpenMessages()
                        "📱 Apps" -> onOpenApps()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF202B3D)
                )
            ) {

                Column(
                    modifier = Modifier.padding(20.dp)
                ) {

                    Text(
                        text = category,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}