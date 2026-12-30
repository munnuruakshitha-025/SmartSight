
package com.smartsight.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import android.graphics.Bitmap
import android.graphics.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.io.File
import java.io.DataOutputStream
import java.io.BufferedOutputStream
import java.io.FileOutputStream
@Composable
fun OwnerFaceRegistrationScreen(
    onBack: () -> Unit,
    onRegistrationComplete: () -> Unit
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val faceManager = remember {
        FaceRecognitionManager(context)
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(
                ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            )
            .build()
    }

    val embeddings = remember {
        mutableListOf<FloatArray>()
    }

    var capturedCount by remember {
        mutableIntStateOf(0)
    }

    var captureMessage by remember {
        mutableStateOf("")
    }

    var isProcessing by remember {
        mutableStateOf(false)
    }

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

    LaunchedEffect(Unit) {

        if (!cameraPermissionGranted) {
            permissionLauncher.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "Owner Face Registration",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text("Look directly at the front camera.")

        Spacer(modifier = Modifier.height(16.dp))

        if (cameraPermissionGranted) {

            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),

                factory = { viewContext ->

                    val previewView = PreviewView(viewContext)

                    val cameraProviderFuture =
                        ProcessCameraProvider.getInstance(
                            viewContext
                        )

                    cameraProviderFuture.addListener({

                        try {

                            val cameraProvider =
                                cameraProviderFuture.get()

                            val preview = Preview.Builder()
                                .build()
                                .also {
                                    it.surfaceProvider =
                                        previewView.surfaceProvider
                                }

                            cameraProvider.unbindAll()

                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_FRONT_CAMERA,
                                preview,
                                imageCapture
                            )

                        } catch (e: Exception) {

                            captureMessage =
                                "Camera could not start."
                        }

                    }, ContextCompat.getMainExecutor(viewContext))

                    previewView
                }
            )

        } else {

            Text("Camera permission is required.")

            Button(
                onClick = {
                    permissionLauncher.launch(
                        Manifest.permission.CAMERA
                    )
                }
            ) {
                Text("Grant Camera Permission")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("Face samples: $capturedCount / 3")

        Spacer(modifier = Modifier.height(8.dp))

        if (cameraPermissionGranted) {

            Button(
                enabled = !isProcessing && capturedCount < 3,

                modifier = Modifier.fillMaxWidth(),

                onClick = {

                    isProcessing = true
                    captureMessage = "Capturing face..."

                    imageCapture.takePicture(
                        ContextCompat.getMainExecutor(context),

                        object : ImageCapture.OnImageCapturedCallback() {

                            override fun onCaptureSuccess(
                                image: ImageProxy
                            ) {

                                scope.launch {

                                    try {

                                        val embedding =
                                            withContext(Dispatchers.IO) {

                                                try {

                                                    if (capturedCount == 0) {

                                                        if (!faceManager.loadModels()) {
                                                            throw Exception(
                                                                "Could not load AI models."
                                                            )
                                                        }
                                                    }

                                                    val bitmap =
                                                        image.toBitmap()

                                                    val matrix = Matrix().apply {
                                                        postRotate(
                                                            image.imageInfo
                                                                .rotationDegrees
                                                                .toFloat()
                                                        )
                                                    }

                                                    val rotatedBitmap =
                                                        Bitmap.createBitmap(
                                                            bitmap,
                                                            0,
                                                            0,
                                                            bitmap.width,
                                                            bitmap.height,
                                                            matrix,
                                                            true
                                                        )

                                                    try {
                                                        val scale = minOf(
                                                            1f,
                                                            960f / maxOf(rotatedBitmap.width, rotatedBitmap.height)
                                                        )

                                                        val detectionBitmap = Bitmap.createScaledBitmap(
                                                            rotatedBitmap,
                                                            maxOf(1, (rotatedBitmap.width * scale).toInt()),
                                                            maxOf(1, (rotatedBitmap.height * scale).toInt()),
                                                            true
                                                        )

                                                        try {
                                                            faceManager.extractFaceEmbedding(detectionBitmap)
                                                        } finally {
                                                            if (detectionBitmap !== rotatedBitmap) {
                                                                detectionBitmap.recycle()
                                                            }
                                                        }
                                                    } finally {
                                                        if (rotatedBitmap !== bitmap) {
                                                            rotatedBitmap.recycle()
                                                        }
                                                        bitmap.recycle()
                                                    }

                                                } finally {

                                                    image.close()
                                                }
                                            }

                                        val updatedEmbeddings =
                                            embeddings + embedding

                                        if (updatedEmbeddings.size == 3) {

                                            withContext(Dispatchers.IO) {

                                                val folder = File(
                                                    context.filesDir,
                                                    "owner_face"
                                                )

                                                if (!folder.exists() &&
                                                    !folder.mkdirs()
                                                ) {
                                                    throw Exception(
                                                        "Could not create owner folder."
                                                    )
                                                }

                                                val tempFile = File(
                                                    folder,
                                                    "face_embeddings.tmp"
                                                )

                                                val finalFile = File(
                                                    folder,
                                                    "face_embeddings.bin"
                                                )

                                                DataOutputStream(
                                                    BufferedOutputStream(
                                                        FileOutputStream(
                                                            tempFile
                                                        )
                                                    )
                                                ).use { output ->

                                                    output.writeInt(
                                                        updatedEmbeddings.size
                                                    )

                                                    updatedEmbeddings.forEach {
                                                            sample ->

                                                        output.writeInt(
                                                            sample.size
                                                        )

                                                        sample.forEach {
                                                                value ->

                                                            output.writeFloat(
                                                                value
                                                            )
                                                        }
                                                    }
                                                }

                                                if (!tempFile.renameTo(finalFile)) {
                                                    throw Exception(
                                                        "Could not save owner face."
                                                    )
                                                }
                                            }

                                            embeddings.add(embedding)
                                            capturedCount = 3

                                            captureMessage =
                                                "Owner face registration successful!"

                                            onRegistrationComplete()

                                        } else {

                                            embeddings.add(embedding)
                                            capturedCount = embeddings.size

                                            captureMessage =
                                                "Valid face sample saved. Capture the next sample."
                                        }

                                    } catch (e: Exception) {

                                        captureMessage =
                                            e.message
                                                ?: "Face capture failed. Try again."

                                    } finally {

                                        isProcessing = false
                                    }
                                }
                            }

                            override fun onError(
                                exception: ImageCaptureException
                            ) {

                                isProcessing = false

                                captureMessage =
                                    "Capture failed. Try again."
                            }
                        }
                    )
                }
            ) {

                Text(
                    if (isProcessing) {
                        "Processing..."
                    } else {
                        "Capture Face"
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(captureMessage)

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onBack,
            enabled = !isProcessing,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back")
        }
    }
}