package com.smartsight.app

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

import android.widget.MediaController
import android.widget.VideoView

import com.smartsight.app.data.DatabaseProvider
import com.smartsight.app.data.PersonRepository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

import java.io.File

@Composable
fun ProtectedVideoScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    var message by remember {
        mutableStateOf("Select a video to begin.")
    }

    var selectedUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var allowed by remember {
        mutableStateOf(false)
    }

    var analyzing by remember {
        mutableStateOf(false)
    }

    var showPlayer by remember {
        mutableStateOf(false)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        allowed = false
        showPlayer = false
        selectedUri = uri

        if (uri == null) {
            message = "No video selected."
        }
    }

    LaunchedEffect(selectedUri) {

        val uri = selectedUri ?: return@LaunchedEffect

        analyzing = true
        allowed = false
        message = "Analyzing video privacy..."

        try {

            val result = withContext(Dispatchers.IO) {

                val database =
                    DatabaseProvider.getDatabase(context)

                val repository =
                    PersonRepository(database.personDao())

                val people = repository.getPeople()

                val profiles =
                    mutableListOf<RegisteredFaceProfile>()

                // Owner face profile
                val ownerFile = File(
                    context.filesDir,
                    "owner_face/face_embeddings.bin"
                )

                if (ownerFile.exists()) {

                    profiles.add(
                        RegisteredFaceProfile(
                            name = "Owner",
                            groupName = "Owner",
                            embeddingFile = ownerFile
                        )
                    )
                }

                // Family, Friends and Other profiles
                for (person in people) {

                    val path = File(person.photoPath)

                    val folder = if (path.isDirectory) {
                        path
                    } else {
                        path.parentFile
                    }

                    val embeddingFile = folder?.let {
                        File(it, "face_embeddings.bin")
                    }

                    if (embeddingFile != null &&
                        embeddingFile.exists()
                    ) {

                        profiles.add(
                            RegisteredFaceProfile(
                                name = person.name,
                                groupName = person.groupName,
                                embeddingFile = embeddingFile
                            )
                        )
                    }
                }

                if (profiles.isEmpty()) {
                    return@withContext Pair(
                        false,
                        "No registered face profiles found."
                    )
                }

                val manager = FaceRecognitionManager(context)

                if (!manager.loadModels()) {
                    return@withContext Pair(
                        false,
                        "Face recognition models failed to load."
                    )
                }

                val engine = PrivacyRuleEngine(
                    database.privacyRuleDao()
                )

                val videoName = getVideoDisplayName(
                    context,
                    uri
                )

                val retriever = MediaMetadataRetriever()

                try {

                    retriever.setDataSource(context, uri)

                    val duration = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_DURATION
                    )?.toLongOrNull() ?: 0L

                    if (duration <= 0L) {
                        return@withContext Pair(
                            false,
                            "Unable to read video duration."
                        )
                    }

                    // Sample frames across the video
                    val frameCount = 10

                    for (i in 0 until frameCount) {

                        val timeUs =
                            (duration * 1000L * i) / frameCount

                        val bitmap = retriever.getFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST
                        ) ?: return@withContext Pair(
                            false,
                            "Unable to analyze a video frame."
                        )

                        try {

                            val recognition = try {

                                manager.recognizeFace(
                                    bitmap,
                                    profiles
                                )

                            } catch (e: Exception) {

                                return@withContext Pair(
                                    false,
                                    "A sampled frame could not be " +
                                            "recognized. Video restricted."
                                )
                            }

                            if (recognition.recognizedPeople.isEmpty()) {

                                return@withContext Pair(
                                    false,
                                    "A sampled frame has no " +
                                            "recognizable face. Video restricted."
                                )
                            }

                            val decisions =
                                engine.evaluatePrivacy(
                                    recognition.recognizedPeople
                                )

                            val restricted = decisions.any {

                                it.category.equals(
                                    "Videos",
                                    ignoreCase = true
                                ) && it.isHidden && (

                                        it.itemName == "*" ||

                                                it.itemName.equals(
                                                    videoName,
                                                    ignoreCase = true
                                                ) ||

                                                it.itemName.equals(
                                                    videoName.substringBeforeLast("."),
                                                    ignoreCase = true
                                                )
                                        )
                            }

                            if (restricted) {

                                return@withContext Pair(
                                    false,
                                    "This video is restricted " +
                                            "by SmartSight."
                                )
                            }

                        } finally {

                            bitmap.recycle()
                        }
                    }

                    Pair(
                        true,
                        "Sampled frames passed privacy checks."
                    )

                } finally {

                    retriever.release()
                }
            }

            allowed = result.first
            message = result.second

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            allowed = false
            message = "Video analysis failed. Access restricted."

        } finally {

            analyzing = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1020))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),

        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("← Back")
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "🎥 Protected Videos",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Select a video for privacy analysis.",
            color = Color(0xFFB7BED1)
        )

        Spacer(modifier = Modifier.height(25.dp))

        Button(
            onClick = {

                videoPicker.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts
                            .PickVisualMedia.VideoOnly
                    )
                )
            },

            enabled = !analyzing,

            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),

            shape = RoundedCornerShape(16.dp),

            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF7C83FF)
            )

        ) {
            Text("Select Video")
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (analyzing) {

            CircularProgressIndicator(
                color = Color(0xFF7C83FF)
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        Text(
            text = message,
            color = Color.White,
            fontSize = 16.sp
        )

        if (allowed && selectedUri != null) {

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    showPlayer = true
                },

                modifier = Modifier.fillMaxWidth(),

                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF7C83FF)
                )

            ) {
                Text("▶ Play Video")
            }
        }

        if (showPlayer && allowed && selectedUri != null) {

            Spacer(modifier = Modifier.height(20.dp))

            val videoUri = selectedUri!!

            AndroidView(

                factory = { ctx ->

                    VideoView(ctx).apply {

                        val controller =
                            MediaController(ctx)

                        controller.setAnchorView(this)

                        setMediaController(controller)

                        setVideoURI(videoUri)

                        setOnPreparedListener {
                            start()
                        }
                    }
                },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),

                onRelease = { videoView ->
                    videoView.stopPlayback()
                }
            )
        }
    }
}

private fun getVideoDisplayName(
    context: android.content.Context,
    uri: Uri
): String {

    var name = "video"

    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->

        if (cursor.moveToFirst()) {

            val index = cursor.getColumnIndex(
                OpenableColumns.DISPLAY_NAME
            )

            if (index >= 0) {
                name = cursor.getString(index) ?: "video"
            }
        }
    }

    return name
}