
package com.smartsight.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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

@Composable
fun ProtectedGalleryScreen(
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

    var selectedBitmap by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var selectedPhotoName by remember {
        mutableStateOf("")
    }

    var message by remember {
        mutableStateOf("Select a photo to check its privacy.")
    }

    var isProcessing by remember {
        mutableStateOf(false)
    }

    var recognizedPeople by remember {
        mutableStateOf<List<RecognizedPerson>>(emptyList())
    }

    var privacyDecisions by remember {
        mutableStateOf<List<PrivacyDecision>>(emptyList())
    }

    var isPhotoHidden by remember {
        mutableStateOf(false)
    }

    // PHOTO PICKER

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        if (uri == null) {
            message = "No photo selected."
        } else {

            scope.launch {

                isProcessing = true

                // Clear and recycle the previously displayed bitmap.
                selectedBitmap?.let {
                    if (!it.isRecycled) it.recycle()
                }

                selectedBitmap = null
                recognizedPeople = emptyList()
                privacyDecisions = emptyList()
                selectedPhotoName = ""
                isPhotoHidden = false

                message = "Analyzing photo..."

                // Holds the new bitmap until privacy checking finishes.
                var candidateBitmap: Bitmap? = null

                try {

                    // LOAD PHOTO AND RECOGNIZE FACES

                    val result = withContext(Dispatchers.IO) {

                        val bitmap = context.contentResolver
                            .openInputStream(uri)
                            ?.use {
                                BitmapFactory.decodeStream(it)
                            }
                            ?: throw Exception(
                                "Could not load selected photo."
                            )

                        try {

                            val faceManager =
                                FaceRecognitionManager(context)

                            if (!faceManager.loadModels()) {
                                throw Exception(
                                    "Could not load AI models."
                                )
                            }

                            val registeredPeople =
                                repository.getPeople()
                            registeredPeople.forEach { person ->
                                android.util.Log.d(
                                    "SmartSightDebug",
                                    "Name: ${person.name}, Group: ${person.groupName}"
                                )
                            }

                            if (registeredPeople.isEmpty()) {
                                throw Exception(
                                    "No registered people found."
                                )
                            }

                            val profiles =
                                mutableListOf<RegisteredFaceProfile>()

                            val profileErrors =
                                mutableListOf<String>()

// LOAD OWNER FACE EMBEDDINGS

                            val ownerEmbeddingFile = File(
                                context.filesDir,
                                "owner_face/face_embeddings.bin"
                            )

                            if (
                                ownerEmbeddingFile.exists() &&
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
                                    "Owner: Face embeddings missing."
                                )
                            }

// LOAD FAMILY AND FRIENDS

                            for (person in registeredPeople) {

                                val photoPath = person.photoPath

                                if (photoPath.isNullOrBlank()) {
                                    profileErrors.add(
                                        "${person.name}: Missing photo path."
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
                                        "${person.name}: Invalid folder."
                                    )
                                    continue
                                }

                                val embeddingFile = File(
                                    personFolder,
                                    "face_embeddings.bin"
                                )

                                if (
                                    !embeddingFile.exists() ||
                                    !embeddingFile.isFile ||
                                    embeddingFile.length() <= 0L
                                ) {
                                    profileErrors.add(
                                        "${person.name}: Embeddings missing."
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

                            if (profiles.isEmpty()) {
                                throw Exception(
                                    "No valid face embeddings found.\n" +
                                            profileErrors.joinToString("\n")
                                )
                            }

                            val recognition =
                                faceManager.recognizeFace(
                                    bitmap = bitmap,
                                    registeredPeople = profiles
                                )

                            bitmap to recognition

                        } catch (e: Exception) {

                            if (!bitmap.isRecycled) {
                                bitmap.recycle()
                            }

                            throw e
                        }
                    }

                    candidateBitmap = result.first

                    val recognition = result.second

                    // GET ALL RECOGNIZED PEOPLE

                    val people = recognition.recognizedPeople.ifEmpty {

                        listOf(
                            RecognizedPerson(
                                personName = recognition.personName,
                                groupName = recognition.groupName,
                                similarity = recognition.similarity,
                                isKnown = recognition.isKnown
                            )
                        )
                    }

                    recognizedPeople = people

                    message = "Evaluating privacy rules..."

                    // EVALUATE PRIVACY RULES

                    val decisions = withContext(Dispatchers.IO) {
                        privacyRuleEngine.evaluatePrivacy(people)
                    }

                    privacyDecisions = decisions

                    // GET ACTUAL PHOTO FILENAME

                    val photoName = withContext(Dispatchers.IO) {

                        var name =
                            uri.lastPathSegment ?: "selected_photo"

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
                                    name = cursor.getString(index) ?: name
                                }
                            }
                        }

                        name
                    }

                    selectedPhotoName = photoName

                    // MATCH PHOTO PRIVACY RULES

                    val photoNameWithoutExtension =
                        photoName.substringBeforeLast('.', photoName)

                    val hidden = decisions.any { decision ->

                        val isPhotosCategory =
                            decision.category.equals(
                                "Photos",
                                ignoreCase = true
                            )

                        val isHiddenRule = decision.isHidden

                        val isWildcard =
                            decision.itemName.trim() == "*"

                        val matchesFilename =
                            decision.itemName.equals(
                                photoName,
                                ignoreCase = true
                            ) ||
                                    decision.itemName.equals(
                                        photoNameWithoutExtension,
                                        ignoreCase = true
                                    )

                        isPhotosCategory &&
                                isHiddenRule &&
                                (isWildcard || matchesFilename)
                    }

                    // IMPORTANT:
                    // APPLY PRIVACY DECISION BEFORE DISPLAYING PHOTO.

                    isPhotoHidden = hidden

                    if (hidden) {

                        // Do not display restricted photo.
                        candidateBitmap?.let {
                            if (!it.isRecycled) it.recycle()
                        }

                        candidateBitmap = null
                        selectedBitmap = null

                        message =
                            "This photo is restricted by SmartSight."

                    } else {

                        // Display only after privacy approval.
                        selectedBitmap = candidateBitmap
                        candidateBitmap = null

                        message = "Photo access allowed."
                    }

                } catch (e: Exception) {

                    candidateBitmap?.let {
                        if (!it.isRecycled) it.recycle()
                    }

                    selectedBitmap = null
                    isPhotoHidden = false

                    message = e.message
                        ?: "Photo analysis failed."

                } finally {

                    isProcessing = false
                }
            }
        }
    }

    // SCREEN UI

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1020))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("← Back to Dashboard")
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "🔒 Protected Gallery",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Your photos. Your privacy.",
            color = Color(0xFFB7BED1)
        )

        Spacer(modifier = Modifier.height(25.dp))

        Button(
            onClick = {
                photoPicker.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly
                    )
                )
            },
            enabled = !isProcessing,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Select Photo")
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (isProcessing) {

            CircularProgressIndicator(
                color = Color(0xFF7C83FF)
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        Text(
            text = message,
            color = if (isPhotoHidden) {
                Color(0xFFFF7777)
            } else {
                Color.White
            },
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(20.dp))

        // PHOTO PREVIEW

        if (selectedBitmap != null && !isPhotoHidden) {

            Image(
                bitmap = selectedBitmap!!.asImageBitmap(),
                contentDescription = "Permitted photo",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                contentScale = ContentScale.Fit
            )

        } else if (isPhotoHidden) {

            Text(
                text = "🔒 Photo Hidden",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF7777)
            )
        }

        // RECOGNITION RESULTS

        if (recognizedPeople.isNotEmpty()) {

            Spacer(modifier = Modifier.height(25.dp))

            HorizontalDivider(
                color = Color(0xFF46506A)
            )

            Spacer(modifier = Modifier.height(15.dp))

            Text(
                text = "Recognition Results",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            recognizedPeople.forEachIndexed { index, person ->

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF252E45)
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(15.dp)
                    ) {

                        Text(
                            text = "Face ${index + 1}: ${person.personName}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Group: ${person.groupName}",
                            color = Color(0xFFB7BED1)
                        )

                        Text(
                            text = if (person.isKnown) {
                                "Identity matched"
                            } else {
                                "Unknown identity"
                            },
                            color = if (person.isKnown) {
                                Color(0xFF65D69A)
                            } else {
                                Color(0xFFFF7777)
                            }
                        )
                    }
                }
            }
        }

        // PRIVACY DECISIONS

        if (privacyDecisions.isNotEmpty()) {

            Spacer(modifier = Modifier.height(20.dp))

            HorizontalDivider(
                color = Color(0xFF46506A)
            )

            Spacer(modifier = Modifier.height(15.dp))

            Text(
                text = "Privacy Decisions",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            privacyDecisions.forEach { decision ->

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF252E45)
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(15.dp)
                    ) {

                        Text(
                            text = decision.category,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Item: ${decision.itemName}",
                            color = Color(0xFFB7BED1)
                        )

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

                        Text(
                            text = decision.reason,
                            color = Color(0xFFB7BED1),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
