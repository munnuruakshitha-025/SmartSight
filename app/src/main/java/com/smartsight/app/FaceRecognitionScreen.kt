
package com.smartsight.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartsight.app.data.DatabaseProvider
import com.smartsight.app.data.PersonRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val FaceScreenBackground = Color(0xFF0B1020)
private val FaceScreenAccent = Color(0xFF7C83FF)
private val FaceScreenMuted = Color(0xFFB7BED1)

@Composable
fun FaceRecognitionScreen(
    onBack: () -> Unit
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val repository = remember {
        PersonRepository(
            DatabaseProvider.getDatabase(context).personDao()
        )
    }
    val privacyRuleDao = remember {
        DatabaseProvider.getDatabase(context).privacyRuleDao()
    }

    val privacyRuleEngine = remember {
        PrivacyRuleEngine(privacyRuleDao)
    }

    var message by remember {
        mutableStateOf(
            "Select a face photo to begin recognition."
        )
    }

    var isProcessing by remember {
        mutableStateOf(false)
    }

    var recognitionResult by remember {
        mutableStateOf<FaceRecognitionResult?>(null)
    }
    var privacyDecisions by remember {
        mutableStateOf<List<PrivacyDecision>>(emptyList())
    }

    val galleryLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->

            if (uri == null) {

                message = "No photo selected."

            } else {

                scope.launch {

                    isProcessing = true
                    recognitionResult = null
                    privacyDecisions = emptyList()
                    message = "Analyzing faces..."
                    try {

                        val result = withContext(Dispatchers.IO) {

                            val bitmap =
                                context.contentResolver
                                    .openInputStream(uri)
                                    ?.use { input ->
                                        BitmapFactory.decodeStream(input)
                                    }
                                    ?: throw Exception(
                                        "Could not open selected photo."
                                    )

                            try {

                                // Initialize face recognition manager.
                                val faceManager =
                                    FaceRecognitionManager(context)

                                if (!faceManager.loadModels()) {
                                    throw Exception(
                                        "Could not load AI models."
                                    )
                                }

                                // Load registered people.
                                val registeredPeople =
                                    repository.getPeople()


                                // Load each person's saved embeddings.
                                val profiles =
                                    mutableListOf<RegisteredFaceProfile>()

                                val profileErrors =
                                    mutableListOf<String>()
                                // Load the owner's saved face embeddings
                                val ownerEmbeddingFile = File(
                                    context.filesDir,
                                    "owner_face/face_embeddings.bin"
                                )

                                if (ownerEmbeddingFile.exists() &&
                                    ownerEmbeddingFile.isFile &&
                                    ownerEmbeddingFile.length() > 0L
                                ) {

                                    profiles.add(
                                        RegisteredFaceProfile(
                                            name = "Owner",
                                            groupName = "Owner",
                                            embeddingFile = ownerEmbeddingFile
                                        )
                                    )

                                } else {

                                    profileErrors.add(
                                        "Owner: Face embeddings missing or empty."
                                    )
                                }

                                for (person in registeredPeople) {

                                    val photoPath =
                                        person.photoPath

                                    if (photoPath.isNullOrBlank()) {

                                        profileErrors.add(
                                            "${person.name}: Photo folder path is missing."
                                        )

                                        continue
                                    }

                                    val savedPath = File(photoPath)

                                    val personFolder =
                                        if (savedPath.isDirectory) {
                                            savedPath
                                        } else {
                                            savedPath.parentFile
                                        }

                                    if (personFolder == null) {

                                        profileErrors.add(
                                            "${person.name}: Invalid folder path."
                                        )

                                        continue
                                    }

                                    val embeddingFile = File(
                                        personFolder,
                                        "face_embeddings.bin"
                                    )

                                    if (!embeddingFile.exists() ||
                                        !embeddingFile.isFile ||
                                        embeddingFile.length() <= 0L
                                    ) {

                                        profileErrors.add(
                                            "${person.name}: Embedding file missing or empty."
                                        )

                                        continue
                                    }

                                    profiles.add(
                                        RegisteredFaceProfile(
                                            name = person.name,
                                            groupName = person.groupName,
                                            embeddingFile = embeddingFile
                                        )
                                    )
                                }

                                // Verify profiles before recognition.
                                if (profiles.isEmpty()) {

                                    throw Exception(
                                        "No valid registered embeddings found.\n" +
                                                profileErrors.joinToString("\n")
                                    )
                                }

                                // Perform multi-face recognition.
                                faceManager.recognizeFace(
                                    bitmap = bitmap,
                                    registeredPeople = profiles
                                )

                            } finally {

                                bitmap.recycle()
                            }
                        }

                        recognitionResult = result

                        message = result.message

// Prepare recognized people for privacy evaluation.
                        val peopleForPrivacy = result.recognizedPeople.ifEmpty {
                            listOf(
                                RecognizedPerson(
                                    personName = result.personName,
                                    groupName = result.groupName,
                                    similarity = result.similarity,
                                    isKnown = result.isKnown
                                )
                            )
                        }

// Evaluate privacy rules.
                        message = "Evaluating privacy rules..."

                        val decisions = withContext(Dispatchers.IO) {
                            privacyRuleEngine.evaluatePrivacy(peopleForPrivacy)
                        }

                        privacyDecisions = decisions

// Share recognition results with protected screens
                        PrivacySession.updateSession(
                            people = peopleForPrivacy,
                            decisions = decisions
                        )

                        message = result.message
                    } catch (e: Exception) {

                        message = e.message
                            ?: "Face recognition failed."

                    } finally {

                        isProcessing = false
                    }
                }
            }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FaceScreenBackground)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {

        // Back button
        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = FaceScreenAccent
            )
        ) {
            Text("← Back")
        }

        Spacer(modifier = Modifier.height(25.dp))

        // Screen heading
        Text(
            text = "Face Recognition",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Select a photo to identify registered people.",
            fontSize = 15.sp,
            color = FaceScreenMuted
        )

        Spacer(modifier = Modifier.height(25.dp))

        // Select photo button
        Button(
            onClick = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly
                    )
                )
            },
            enabled = !isProcessing,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = FaceScreenAccent
            )
        ) {
            Text("Choose Test Photo")
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Processing indicator
        if (isProcessing) {

            CircularProgressIndicator(
                color = FaceScreenAccent
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Status message
        Text(
            text = message,
            color = Color.White,
            fontSize = 15.sp
        )

        // Recognition results

        recognitionResult?.let { result ->

            Spacer(modifier = Modifier.height(25.dp))

            HorizontalDivider(
                color = Color(0xFF46506A)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Recognition Results",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(15.dp))

            val peopleToDisplay = result.recognizedPeople.ifEmpty {
                listOf(
                    RecognizedPerson(
                        personName = result.personName,
                        groupName = result.groupName,
                        similarity = result.similarity,
                        isKnown = result.isKnown
                    )
                )
            }

            Text(
                text = "Faces detected: ${peopleToDisplay.size}",
                fontSize = 15.sp,
                color = FaceScreenMuted
            )

            Spacer(modifier = Modifier.height(15.dp))

            // Display each detected face separately.
            peopleToDisplay.forEachIndexed { index, person ->

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF252E45)
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {

                        Text(
                            text = "Face ${index + 1}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Person: ${person.personName}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (person.isKnown) {
                                Color(0xFF65D69A)
                            } else {
                                Color(0xFFFF7777)
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Group: ${person.groupName}",
                            fontSize = 15.sp,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Cosine similarity: ${
                                if (person.similarity >= 0f) {
                                    "%.4f".format(person.similarity)
                                } else {
                                    "Not available"
                                }
                            }",
                            fontSize = 14.sp,
                            color = FaceScreenMuted
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (person.isKnown) {
                                "Identity matched"
                            } else {
                                "Unknown or ambiguous identity"
                            },
                            fontSize = 13.sp,
                            color = if (person.isKnown) {
                                Color(0xFF65D69A)
                            } else {
                                Color(0xFFFF7777)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // STEP 4: Display Privacy Decisions.

            Spacer(modifier = Modifier.height(20.dp))

            HorizontalDivider(
                color = Color(0xFF46506A)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Privacy Decisions",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (privacyDecisions.isEmpty()) {

                Text(
                    text = "No matching privacy rules found.",
                    color = FaceScreenMuted,
                    fontSize = 14.sp
                )

            } else {

                privacyDecisions.forEach { decision ->

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF252E45)
                        )
                    ) {

                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {

                            Text(
                                text = decision.category,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Item: ${decision.itemName}",
                                color = FaceScreenMuted
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = if (decision.isHidden) {
                                    "HIDDEN"
                                } else {
                                    "VISIBLE"
                                },
                                color = if (decision.isHidden) {
                                    Color(0xFFFF7777)
                                } else {
                                    Color(0xFF65D69A)
                                },
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = decision.reason,
                                color = FaceScreenMuted,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }

    }
    }

