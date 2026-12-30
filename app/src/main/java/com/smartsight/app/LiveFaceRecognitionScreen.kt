package com.smartsight.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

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

import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

import com.smartsight.app.data.DatabaseProvider
import com.smartsight.app.data.PersonRepository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.io.File


private val LiveBackground = Color(0xFF0B1020)
private val LiveAccent = Color(0xFF7C83FF)
private val LiveMuted = Color(0xFFB7BED1)
private val LiveCard = Color(0xFF252E45)
private val LiveGreen = Color(0xFF65D69A)
private val LiveRed = Color(0xFFFF7777)


@Composable
fun LiveFaceRecognitionScreen(
    onBack: () -> Unit
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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

    // Camera permission
    var cameraPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            cameraPermissionGranted = granted
        }

    // Camera and recognition states
    var cameraActive by remember {
        mutableStateOf(true)
    }

    var cameraReady by remember {
        mutableStateOf(false)
    }

    var isProcessing by remember {
        mutableStateOf(false)
    }

    var message by remember {
        mutableStateOf("Starting front camera...")
    }

    var recognitionResult by remember {
        mutableStateOf<FaceRecognitionResult?>(null)
    }

    var privacyDecisions by remember {
        mutableStateOf<List<PrivacyDecision>>(emptyList())
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(
                ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            )
            .build()
    }

    val previewView = remember {
        PreviewView(context)
    }

    // Start camera only when this screen requires it.
    if (cameraPermissionGranted && cameraActive) {

        DisposableEffect(lifecycleOwner, cameraActive) {

            val cameraFuture =
                ProcessCameraProvider.getInstance(context)

            var disposed = false
            var boundPreview: Preview? = null
            var captureBound = false

            cameraFuture.addListener({

                if (!disposed) {

                    try {

                        val cameraProvider = cameraFuture.get()

                        val preview = Preview.Builder()
                            .build()
                            .also {
                                it.surfaceProvider =
                                    previewView.surfaceProvider
                            }

                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_FRONT_CAMERA,
                            preview,
                            imageCapture
                        )

                        boundPreview = preview
                        captureBound = true
                        cameraReady = true

                        message = "Front camera ready."

                    } catch (e: Exception) {

                        cameraReady = false

                        message = e.message
                            ?: "Could not start camera."
                    }
                }

            }, ContextCompat.getMainExecutor(context))

            onDispose {

                disposed = true
                cameraReady = false

                if (cameraFuture.isDone) {

                    try {

                        val provider = cameraFuture.get()

                        boundPreview?.let {
                            provider.unbind(it)
                        }

                        if (captureBound) {
                            provider.unbind(imageCapture)
                        }

                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LiveBackground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = LiveAccent
            )
        ) {
            Text("← Back")
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Live Face Recognition",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Capture faces using the front camera.",
            color = LiveMuted,
            fontSize = 15.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        if (!cameraPermissionGranted) {

            Text(
                text = "Camera permission is required.",
                color = Color.White
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    permissionLauncher.launch(
                        Manifest.permission.CAMERA
                    )
                }
            ) {
                Text("Grant Camera Permission")
            }

        } else if (cameraActive) {

            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {

                    if (!cameraReady || isProcessing) {
                        return@Button
                    }

                    isProcessing = true
                    PrivacySession.clearSession()
                    recognitionResult = null
                    privacyDecisions = emptyList()
                    message = "Capturing face..."

                    imageCapture.takePicture(
                        ContextCompat.getMainExecutor(context),

                        object : ImageCapture.OnImageCapturedCallback() {

                            override fun onCaptureSuccess(
                                image: ImageProxy
                            ) {

                                val bitmap: Bitmap

                                try {

                                    val original = image.toBitmap()

                                    val rotation =
                                        image.imageInfo.rotationDegrees

                                    bitmap = if (rotation != 0) {

                                        val matrix = Matrix()

                                        matrix.postRotate(
                                            rotation.toFloat()
                                        )

                                        val rotated =
                                            Bitmap.createBitmap(
                                                original,
                                                0,
                                                0,
                                                original.width,
                                                original.height,
                                                matrix,
                                                true
                                            )

                                        if (rotated !== original) {
                                            original.recycle()
                                        }

                                        rotated

                                    } else {
                                        original
                                    }

                                } catch (e: Exception) {

                                    cameraActive = false
                                    isProcessing = false

                                    message = "Could not read captured image."

                                    return

                                } finally {

                                    image.close()
                                }

                                // Stop camera after capturing.
                                cameraActive = false
                                message = "Analyzing faces..."

                                scope.launch {

                                    try {

                                        val result =
                                            withContext(Dispatchers.IO) {

                                                val manager =
                                                    FaceRecognitionManager(
                                                        context
                                                    )

                                                if (!manager.loadModels()) {
                                                    throw Exception(
                                                        "Could not load AI models."
                                                    )
                                                }

                                                val people =
                                                    repository.getPeople()

                                                val profiles =
                                                    mutableListOf<
                                                            RegisteredFaceProfile
                                                            >()

                                                // Owner profile
                                                val ownerFile = File(
                                                    context.filesDir,
                                                    "owner_face/face_embeddings.bin"
                                                )

                                                if (!ownerFile.isFile ||
                                                    ownerFile.length() == 0L
                                                ) {
                                                    throw Exception(
                                                        "Owner face registration is missing."
                                                    )
                                                }

                                                profiles.add(
                                                    RegisteredFaceProfile(
                                                        name = "Owner",
                                                        groupName = "Owner",
                                                        embeddingFile = ownerFile
                                                    )
                                                )

                                                // Family and friends profiles
                                                for (person in people) {

                                                    val path = person.photoPath

                                                    if (path.isNullOrBlank()) {
                                                        throw Exception(
                                                            "Missing face folder for ${person.name}."
                                                        )
                                                    }

                                                    val savedPath = File(path)

                                                    val folder =
                                                        if (savedPath.isDirectory) {
                                                            savedPath
                                                        } else {
                                                            savedPath.parentFile
                                                        }

                                                    if (folder == null) {
                                                        throw Exception(
                                                            "Invalid folder for ${person.name}."
                                                        )
                                                    }

                                                    val embeddingFile = File(
                                                        folder,
                                                        "face_embeddings.bin"
                                                    )

                                                    if (!embeddingFile.isFile ||
                                                        embeddingFile.length() == 0L
                                                    ) {
                                                        throw Exception(
                                                            "Missing embeddings for ${person.name}."
                                                        )
                                                    }

                                                    profiles.add(
                                                        RegisteredFaceProfile(
                                                            name = person.name,
                                                            groupName = person.groupName,
                                                            embeddingFile = embeddingFile
                                                        )
                                                    )
                                                }

                                                val faceCount = manager.detectFaceCount(bitmap)

                                                android.util.Log.d(
                                                    "SmartSightDebug",
                                                    "Bitmap width: ${bitmap.width}"
                                                )

                                                android.util.Log.d(
                                                    "SmartSightDebug",
                                                    "Bitmap height: ${bitmap.height}"
                                                )

                                                android.util.Log.d(
                                                    "SmartSightDebug",
                                                    "Detected faces: $faceCount"
                                                )

                                                val scale = minOf(
                                                    1f,
                                                    960f / maxOf(bitmap.width, bitmap.height)
                                                )

                                                val detectionBitmap = Bitmap.createScaledBitmap(
                                                    bitmap,
                                                    maxOf(1, (bitmap.width * scale).toInt()),
                                                    maxOf(1, (bitmap.height * scale).toInt()),
                                                    true
                                                )

                                                try {

                                                    android.util.Log.d(
                                                        "SmartSightDebug",
                                                        "Resized bitmap: ${detectionBitmap.width} x ${detectionBitmap.height}"
                                                    )

                                                    val faceCount = manager.detectFaceCount(detectionBitmap)

                                                    android.util.Log.d(
                                                        "SmartSightDebug",
                                                        "Resized face count: $faceCount"
                                                    )

                                                    manager.recognizeFace(
                                                        bitmap = detectionBitmap,
                                                        registeredPeople = profiles
                                                    )

                                                } finally {

                                                    if (detectionBitmap !== bitmap) {
                                                        detectionBitmap.recycle()
                                                    }
                                                }
                                            }

                                        recognitionResult = result
                                        message = result.message

                                        if (result.needsMorePhotos) {

                                            message = result.message

                                        } else if (
                                            result.recognizedPeople.isNotEmpty()
                                        ) {

                                            message =
                                                "Evaluating privacy rules..."

                                            privacyDecisions =
                                                withContext(Dispatchers.IO) {
                                                    privacyRuleEngine.evaluatePrivacy(
                                                        result.recognizedPeople
                                                    )
                                                }

// Save live recognition results
                                            PrivacySession.updateSession(
                                                people = result.recognizedPeople,
                                                decisions = privacyDecisions
                                            )

                                            message = result.message
                                        }

                                    } catch (e: CancellationException) {

                                        throw e

                                    } catch (e: Exception) {

                                        recognitionResult = null
                                        privacyDecisions = emptyList()

                                        message = e.message
                                            ?: "Face recognition failed."

                                    } finally {

                                        bitmap.recycle()
                                        isProcessing = false
                                    }
                                }
                            }

                            override fun onError(
                                exception: ImageCaptureException
                            ) {

                                isProcessing = false

                                message = exception.message
                                    ?: "Image capture failed."
                            }
                        }
                    )
                },

                enabled = cameraReady && !isProcessing,

                modifier = Modifier.fillMaxWidth(),

                colors = ButtonDefaults.buttonColors(
                    containerColor = LiveAccent
                )
            ) {

                Text("Capture & Recognize")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isProcessing) {

            CircularProgressIndicator(
                color = LiveAccent
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        Text(
            text = message,
            color = LiveMuted,
            fontSize = 15.sp
        )

        if (!cameraActive && cameraPermissionGranted) {

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Camera stopped",
                color = LiveGreen,
                fontSize = 14.sp
            )
        }

        recognitionResult?.let { result ->

            Spacer(modifier = Modifier.height(24.dp))

            HorizontalDivider(
                color = LiveMuted
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Recognition Results",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(12.dp))

            val people = result.recognizedPeople

            Text(
                text = "Faces recognized: ${people.size}",
                color = LiveMuted
            )

            Spacer(modifier = Modifier.height(12.dp))

            people.forEachIndexed { index, person ->

                Card(
                    modifier = Modifier.fillMaxWidth(),

                    colors = CardDefaults.cardColors(
                        containerColor = LiveCard
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {

                        Text(
                            text = "Face ${index + 1}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Person: ${person.personName}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,

                            color = if (person.isKnown) {
                                LiveGreen
                            } else {
                                LiveRed
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Group: ${person.groupName}",
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Similarity: ${
                                if (person.similarity >= 0f) {
                                    "%.4f".format(person.similarity)
                                } else {
                                    "Not available"
                                }
                            }",
                            color = LiveMuted
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (person.isKnown) {
                                "Identity matched"
                            } else {
                                "Unknown or ambiguous identity"
                            },

                            color = if (person.isKnown) {
                                LiveGreen
                            } else {
                                LiveRed
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Privacy decisions
            if (people.isNotEmpty()) {

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(
                    color = LiveMuted
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Privacy Decisions",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (privacyDecisions.isEmpty()) {

                    Text(
                        text = "No matching privacy rules found.",
                        color = LiveMuted
                    )

                } else {

                    privacyDecisions.forEach { decision ->

                        Card(
                            modifier = Modifier.fillMaxWidth(),

                            colors = CardDefaults.cardColors(
                                containerColor = LiveCard
                            )
                        ) {

                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {

                                Text(
                                    text = decision.category,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 17.sp
                                )

                                Spacer(
                                    modifier = Modifier.height(6.dp)
                                )

                                Text(
                                    text = "Item: ${decision.itemName}",
                                    color = LiveMuted
                                )

                                Spacer(
                                    modifier = Modifier.height(6.dp)
                                )

                                Text(
                                    text = if (decision.isHidden) {
                                        "HIDDEN"
                                    } else {
                                        "VISIBLE"
                                    },

                                    fontWeight = FontWeight.Bold,

                                    color = if (decision.isHidden) {
                                        LiveRed
                                    } else {
                                        LiveGreen
                                    }
                                )

                                Spacer(
                                    modifier = Modifier.height(6.dp)
                                )

                                Text(
                                    text = decision.reason,
                                    color = LiveMuted,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Spacer(
                            modifier = Modifier.height(10.dp)
                        )
                    }
                }
            }
        }

        // Restart camera for another recognition.
        if (!cameraActive &&
            cameraPermissionGranted &&
            !isProcessing
        ) {

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {

                    recognitionResult = null
                    privacyDecisions = emptyList()

                    message = "Starting front camera..."

                    cameraActive = true
                },

                modifier = Modifier.fillMaxWidth(),

                colors = ButtonDefaults.buttonColors(
                    containerColor = LiveAccent
                )
            ) {

                Text("Recognize Again")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),

            colors = ButtonDefaults.buttonColors(
                containerColor = LiveAccent
            )
        ) {

            Text("Back to Dashboard")
        }
    }
}