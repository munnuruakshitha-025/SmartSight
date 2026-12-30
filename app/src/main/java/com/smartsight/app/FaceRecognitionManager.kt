
package com.smartsight.app

import android.content.Context
import android.graphics.Bitmap

import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.FaceDetectorYN
import org.opencv.objdetect.FaceRecognizerSF

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

import kotlin.math.sqrt

data class RegisteredFaceProfile(
    val name: String,
    val groupName: String,
    val embeddingFile: File
)


data class RecognizedPerson(
    val personName: String,
    val groupName: String,
    val similarity: Float,
    val isKnown: Boolean
)

data class FaceRecognitionResult(
    val personName: String,
    val groupName: String,
    val similarity: Float,
    val isKnown: Boolean,
    val needsMorePhotos: Boolean = false,
    val message: String = "",
    val recognizedPeople: List<RecognizedPerson> = emptyList()
)


private data class PersonMatch(
    val name: String,
    val groupName: String,
    val score: Float
)

class FaceRecognitionManager(
    private val context: Context
) {

    private var faceDetector: FaceDetectorYN? = null
    private var faceRecognizer: FaceRecognizerSF? = null

    companion object {
        // Each person should have at least 3 usable face photos.
        const val MIN_PHOTOS_REQUIRED = 3

        // Average the 3 strongest photo comparisons.
        private const val TOP_MATCH_COUNT = 3

        // OpenCV SFace cosine threshold; validate with your own test photos.
        private const val MATCH_THRESHOLD = 0.45f

        // Minimum separation between the best and second-best candidates.
        // This is a provisional value and needs real-world testing.
        private const val MIN_SCORE_MARGIN = 0.05f
    }

    // --------------------------------------------------
    // 1. LOAD AI MODELS
    // --------------------------------------------------

    fun loadModels(): Boolean {
        return try {
            val yunetPath = copyAssetToInternalStorage(
                "face_detection_yunet_2023mar.onnx"
            )

            val sfacePath = copyAssetToInternalStorage(
                "face_recognition_sface_2021dec.onnx"
            )

            faceDetector = FaceDetectorYN.create(
                yunetPath,
                "",
                Size(320.0, 320.0),
                0.65f,
                0.3f,
                5000
            )

            faceRecognizer = FaceRecognizerSF.create(
                sfacePath,
                ""
            )

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // --------------------------------------------------
    // 2. DETECT FACE COUNT
    // --------------------------------------------------

    fun detectFaceCount(bitmap: Bitmap): Int {

        val detector = faceDetector
            ?: throw IllegalStateException("Load AI models first.")

        val image = Mat()
        val faces = Mat()

        try {
            Utils.bitmapToMat(bitmap, image)

            Imgproc.cvtColor(
                image,
                image,
                Imgproc.COLOR_RGBA2BGR
            )

            detector.setInputSize(
                Size(
                    image.cols().toDouble(),
                    image.rows().toDouble()
                )
            )

            detector.detect(image, faces)

            return faces.rows()

        } finally {
            image.release()
            faces.release()
        }
    }

    // --------------------------------------------------
    // 3. EXTRACT FACE EMBEDDING
    // --------------------------------------------------

    fun extractFaceEmbedding(bitmap: Bitmap): FloatArray {

        val detector = faceDetector
            ?: throw IllegalStateException("Load AI models first.")

        val recognizer = faceRecognizer
            ?: throw IllegalStateException("Load AI models first.")

        val image = Mat()
        val faces = Mat()
        val alignedFace = Mat()
        val faceFeatures = Mat()

        try {
            Utils.bitmapToMat(bitmap, image)

            Imgproc.cvtColor(
                image,
                image,
                Imgproc.COLOR_RGBA2BGR
            )

            detector.setInputSize(
                Size(
                    image.cols().toDouble(),
                    image.rows().toDouble()
                )
            )

            detector.detect(image, faces)

            if (faces.rows() == 0) {
                throw Exception("No face detected. Try another photo.")
            }

            if (faces.rows() > 1) {
                throw Exception(
                    "Multiple faces detected. Upload a photo containing one person."
                )
            }

            val faceRow = faces.row(0)

            try {
                recognizer.alignCrop(
                    image,
                    faceRow,
                    alignedFace
                )

                recognizer.feature(
                    alignedFace,
                    faceFeatures
                )
            } finally {
                faceRow.release()
            }

            if (
                faceFeatures.empty() ||
                faceFeatures.total() != 128L
            ) {
                throw Exception("Unable to extract valid facial features.")
            }

            val embedding = FloatArray(128)

            faceFeatures.get(
                0,
                0,
                embedding
            )

            if (embedding.any { !it.isFinite() }) {
                throw Exception("Invalid facial features detected.")
            }

            return embedding

        } finally {
            image.release()
            faces.release()
            alignedFace.release()
            faceFeatures.release()
        }
    }

    fun extractFaceEmbeddings(bitmap: Bitmap): List<FloatArray> {

        val detector = faceDetector
            ?: throw IllegalStateException("Load AI models first.")

        val recognizer = faceRecognizer
            ?: throw IllegalStateException("Load AI models first.")

        val image = Mat()
        val faces = Mat()

        try {
            Utils.bitmapToMat(bitmap, image)

            Imgproc.cvtColor(
                image,
                image,
                Imgproc.COLOR_RGBA2BGR
            )

            detector.setInputSize(
                Size(
                    image.cols().toDouble(),
                    image.rows().toDouble()
                )
            )

            detector.detect(image, faces)

            if (faces.rows() == 0) {
                throw Exception("No face detected. Try another photo.")
            }

            val embeddings = mutableListOf<FloatArray>()

            for (i in 0 until faces.rows()) {

                val faceRow = faces.row(i)
                val alignedFace = Mat()
                val faceFeatures = Mat()

                try {
                    recognizer.alignCrop(
                        image,
                        faceRow,
                        alignedFace
                    )

                    recognizer.feature(
                        alignedFace,
                        faceFeatures
                    )

                    if (
                        faceFeatures.empty() ||
                        faceFeatures.total() != 128L
                    ) {
                        throw Exception(
                            "Unable to extract features for face ${i + 1}."
                        )
                    }

                    val embedding = FloatArray(128)

                    faceFeatures.get(
                        0,
                        0,
                        embedding
                    )

                    if (embedding.any { !it.isFinite() }) {
                        throw Exception("Invalid facial features detected.")
                    }

                    embeddings.add(embedding)

                } finally {
                    faceRow.release()
                    alignedFace.release()
                    faceFeatures.release()
                }
            }

            return embeddings

        } finally {
            image.release()
            faces.release()
        }
    }


    // --------------------------------------------------
    // 4. READ SAVED EMBEDDINGS
    // --------------------------------------------------

    private fun readSavedEmbeddings(
        file: File
    ): List<FloatArray> {

        if (!file.exists()) {
            throw Exception("Face embedding file not found.")
        }

        DataInputStream(
            BufferedInputStream(
                FileInputStream(file)
            )
        ).use { input ->

            val count = input.readInt()

            if (count !in 1..1000) {
                throw Exception("Invalid embedding file.")
            }

            val embeddings = mutableListOf<FloatArray>()

            repeat(count) {

                val size = input.readInt()

                if (size != 128) {
                    throw Exception("Invalid embedding size.")
                }

                val embedding = FloatArray(size)

                for (i in 0 until size) {
                    embedding[i] = input.readFloat()

                    if (!embedding[i].isFinite()) {
                        throw Exception("Invalid facial feature value.")
                    }
                }

                embeddings.add(embedding)
            }

            return embeddings
        }
    }

    // --------------------------------------------------
    // 5. COSINE SIMILARITY
    // --------------------------------------------------

    private fun cosineSimilarity(
        first: FloatArray,
        second: FloatArray
    ): Float {

        if (
            first.size != second.size ||
            first.isEmpty()
        ) {
            return -1f
        }

        var dotProduct = 0.0
        var firstMagnitude = 0.0
        var secondMagnitude = 0.0

        for (i in first.indices) {

            dotProduct +=
                first[i].toDouble() * second[i].toDouble()

            firstMagnitude +=
                first[i].toDouble() * first[i].toDouble()

            secondMagnitude +=
                second[i].toDouble() * second[i].toDouble()
        }

        val denominator =
            sqrt(firstMagnitude) * sqrt(secondMagnitude)

        if (denominator == 0.0) {
            return -1f
        }

        return (dotProduct / denominator).toFloat()
    }

    // --------------------------------------------------
    // 6. RECOGNIZE A PERSON
    // --------------------------------------------------


    fun recognizeFace(
        bitmap: Bitmap,
        registeredPeople: List<RegisteredFaceProfile>,
        threshold: Float = MATCH_THRESHOLD
    ): FaceRecognitionResult {

        if (faceDetector == null || faceRecognizer == null) {
            throw IllegalStateException(
                "Load AI models before recognition."
            )
        }

        if (registeredPeople.isEmpty()) {
            return FaceRecognitionResult(
                personName = "Unknown",
                groupName = "Unknown",
                similarity = -1f,
                isKnown = false,
                message = "No registered people found."
            )
        }

        // Load and validate all registered profiles once.
        val profiles = mutableMapOf<RegisteredFaceProfile, List<FloatArray>>()

        for (person in registeredPeople) {

            val savedEmbeddings = try {
                readSavedEmbeddings(person.embeddingFile)
            } catch (e: Exception) {
                return FaceRecognitionResult(
                    personName = "Unknown",
                    groupName = "Unknown",
                    similarity = -1f,
                    isKnown = false,
                    needsMorePhotos = true,
                    message = "Registration photos for ${person.name} need attention. Please add or replace clear photos."
                )
            }

            if (savedEmbeddings.size < MIN_PHOTOS_REQUIRED) {
                return FaceRecognitionResult(
                    personName = "Unknown",
                    groupName = "Unknown",
                    similarity = -1f,
                    isKnown = false,
                    needsMorePhotos = true,
                    message = "${person.name} needs at least $MIN_PHOTOS_REQUIRED clear registration photos."
                )
            }

            profiles[person] = savedEmbeddings
        }

        // Extract one embedding for every detected face.
        val queryEmbeddings = extractFaceEmbeddings(bitmap)
        android.util.Log.d(
            "SmartSightDebug",
            "Query faces: ${queryEmbeddings.size}"
        )

        queryEmbeddings.forEachIndexed { index, embedding ->
            android.util.Log.d(
                "SmartSightDebug",
                "Face ${index + 1}: size=${embedding.size}, " +
                        "norm=${kotlin.math.sqrt(embedding.sumOf { it.toDouble() * it.toDouble() })}"
            )
        }

        val recognizedPeople = mutableListOf<RecognizedPerson>()

        // Recognize each detected face independently.
        for (queryEmbedding in queryEmbeddings) {

            val matches = mutableListOf<PersonMatch>()

            for (person in registeredPeople) {

                val savedEmbeddings = profiles[person] ?: continue

                val scores = savedEmbeddings.map { savedEmbedding ->
                    cosineSimilarity(
                        queryEmbedding,
                        savedEmbedding
                    )
                }.sortedDescending()
                android.util.Log.d(
                    "SmartSightDebug",
                    "${person.name}: scores=${scores.joinToString()}"
                )

                val topScores = scores.take(TOP_MATCH_COUNT)

                val averageScore = topScores.average().toFloat()

                matches.add(
                    PersonMatch(
                        name = person.name,
                        groupName = person.groupName,
                        score = averageScore
                    )
                )
            }

            val rankedMatches = matches.sortedByDescending {
                it.score
            }

            val bestMatch = rankedMatches.first()

            val secondBestScore =
                rankedMatches.getOrNull(1)?.score ?: -1f

            val scoreMargin =
                bestMatch.score - secondBestScore

            // Reject weak matches.
            if (bestMatch.score < threshold) {

                recognizedPeople.add(
                    RecognizedPerson(
                        personName = "Unknown",
                        groupName = "Unknown",
                        similarity = bestMatch.score,
                        isKnown = false
                    )
                )

                continue
            }

            // Reject ambiguous matches.
            if (
                rankedMatches.size > 1 &&
                scoreMargin < MIN_SCORE_MARGIN
            ) {

                recognizedPeople.add(
                    RecognizedPerson(
                        personName = "Unknown",
                        groupName = "Unknown",
                        similarity = bestMatch.score,
                        isKnown = false
                    )
                )

                continue
            }

            // Accept this face's best reliable match.
            recognizedPeople.add(
                RecognizedPerson(
                    personName = bestMatch.name,
                    groupName = bestMatch.groupName,
                    similarity = bestMatch.score,
                    isKnown = true
                )
            )
        }

        // Preserve the first-face result for existing UI code.
        val firstPerson = recognizedPeople.firstOrNull()
            ?: return FaceRecognitionResult(
                personName = "Unknown",
                groupName = "Unknown",
                similarity = -1f,
                isKnown = false,
                message = "No face detected. Please try again."
            )

        val unknownCount = recognizedPeople.count {
            !it.isKnown
        }

        val message = when {
            unknownCount == recognizedPeople.size ->
                "No sufficiently reliable face matches found."

            unknownCount > 0 ->
                "Some faces were recognized. One or more faces are unknown or ambiguous."

            else ->
                "All detected faces recognized successfully."
        }

        return FaceRecognitionResult(
            personName = firstPerson.personName,
            groupName = firstPerson.groupName,
            similarity = firstPerson.similarity,
            isKnown = firstPerson.isKnown,
            message = message,
            recognizedPeople = recognizedPeople
        )
    }

    // --------------------------------------------------
    // 7. COPY AI MODELS FROM ASSETS
    // --------------------------------------------------

    private fun copyAssetToInternalStorage(
        fileName: String
    ): String {

        val outputFile = File(
            context.filesDir,
            fileName
        )

        if (!outputFile.exists()) {

            context.assets.open(fileName).use { input ->

                FileOutputStream(outputFile).use { output ->
                    input.copyTo(output)
                }
            }
        }

        return outputFile.absolutePath
    }
}
