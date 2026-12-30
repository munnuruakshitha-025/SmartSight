package com.smartsight.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ProtectedFilesScreen(
    onBack: () -> Unit
) {

    val context = LocalContext.current

    var selectedFile by remember {
        mutableStateOf<Uri?>(null)
    }

    var fileName by remember {
        mutableStateOf("")
    }

    var fileType by remember {
        mutableStateOf("")
    }

    var previewContent by remember {
        mutableStateOf("")
    }

    var showPreview by remember {
        mutableStateOf(false)
    }

    var isPdf by remember {
        mutableStateOf(false)
    }

    var pdfPage by remember {
        mutableIntStateOf(0)
    }

    var pdfPageCount by remember {
        mutableIntStateOf(0)
    }

    var pdfBitmap by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var loading by remember {
        mutableStateOf(false)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {

            selectedFile = uri
            showPreview = false
            previewContent = ""
            pdfBitmap = null
            pdfPage = 0
            pdfPageCount = 0
            errorMessage = ""

            fileName = "Selected file"

            context.contentResolver.query(
                uri, null, null, null, null
            )?.use { cursor ->

                val index = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )

                if (cursor.moveToFirst() && index >= 0) {
                    fileName = cursor.getString(index)
                        ?: "Selected file"
                }
            }

            fileType = context.contentResolver
                .getType(uri) ?: "Unknown type"

            isPdf = fileName.endsWith(
                ".pdf", ignoreCase = true
            ) || fileType == "application/pdf"
        }
    }

    // Load the selected file preview
    LaunchedEffect(
        selectedFile,
        showPreview,
        pdfPage
    ) {

        val uri = selectedFile

        if (!showPreview || uri == null) {
            loading = false
            return@LaunchedEffect
        }

        loading = true
        errorMessage = ""

        try {

            if (isPdf) {

                val result = withContext(Dispatchers.IO) {

                    val descriptor = context.contentResolver
                        .openFileDescriptor(uri, "r")
                        ?: throw Exception("Cannot open PDF")

                    descriptor.use { fd ->

                        PdfRenderer(fd).use { renderer ->

                            val count = renderer.pageCount

                            if (count == 0) {
                                throw Exception("Empty PDF")
                            }

                            val pageIndex = pdfPage
                                .coerceIn(0, count - 1)

                            renderer.openPage(pageIndex)
                                .use { page ->

                                    val width = 1200

                                    val height = (
                                            width.toFloat() *
                                                    page.height / page.width
                                            ).toInt().coerceIn(1, 4000)

                                    val bitmap =
                                        Bitmap.createBitmap(
                                            width,
                                            height,
                                            Bitmap.Config.ARGB_8888
                                        )

                                    bitmap.eraseColor(
                                        android.graphics.Color.WHITE
                                    )

                                    page.render(
                                        bitmap,
                                        null,
                                        null,
                                        PdfRenderer.Page
                                            .RENDER_MODE_FOR_DISPLAY
                                    )

                                    Pair(bitmap, count)
                                }
                        }
                    }
                }

                pdfBitmap = result.first
                pdfPageCount = result.second

            } else if (
                fileName.endsWith(
                    ".txt", ignoreCase = true
                ) || fileType == "text/plain"
            ) {

                previewContent = withContext(Dispatchers.IO) {

                    context.contentResolver
                        .openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { reader ->
                            val buffer = CharArray(100000)
                            val count = reader.read(buffer)

                            if (count > 0) {
                                String(buffer, 0, count)
                            } else {
                                "This text file is empty."
                            }
                        }
                        ?: throw Exception("Cannot open TXT")
                }

            } else {

                errorMessage = "Only TXT and PDF are supported."
            }

        } catch (e: kotlinx.coroutines.CancellationException) {

            throw e

        } catch (e: Exception) {

            errorMessage = "Unable to preview this file."

        } finally {

            loading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1020))
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),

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
            text = "📁 Protected Files",
            color = Color.White,
            fontSize = 28.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Select a TXT or PDF file.",
            color = Color(0xFFB7BED1)
        )

        Spacer(modifier = Modifier.height(25.dp))

        Button(
            onClick = {
                filePicker.launch(
                    arrayOf("text/plain", "application/pdf")
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),

            shape = RoundedCornerShape(16.dp),

            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF7C83FF)
            )
        ) {
            Text("Select File")
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (selectedFile != null) {

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    Text(
                        text = "File selected successfully",
                        fontSize = 18.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Name: $fileName")

                    Text("Type: $fileType")

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            pdfPage = 0
                            showPreview = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Preview File")
                    }
                }
            }

            if (showPreview) {

                Spacer(modifier = Modifier.height(20.dp))

                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment =
                            Alignment.CenterHorizontally
                    ) {

                        Text(
                            text = "File Preview",
                            fontSize = 22.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (loading) {

                            CircularProgressIndicator()

                        } else if (errorMessage.isNotEmpty()) {

                            Text(errorMessage)

                        } else if (isPdf) {

                            pdfBitmap?.let { bitmap ->

                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "PDF page",
                                    modifier = Modifier.fillMaxWidth(),
                                    contentScale = ContentScale.FillWidth
                                )
                            }

                            Spacer(
                                modifier = Modifier.height(12.dp)
                            )

                            Text(
                                "Page ${pdfPage + 1} of $pdfPageCount"
                            )

                            Spacer(
                                modifier = Modifier.height(8.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.SpaceBetween
                            ) {

                                Button(
                                    onClick = {
                                        if (pdfPage > 0) {
                                            pdfPage--
                                        }
                                    },
                                    enabled = pdfPage > 0
                                ) {
                                    Text("Previous")
                                }

                                Button(
                                    onClick = {
                                        if (pdfPage < pdfPageCount - 1) {
                                            pdfPage++
                                        }
                                    },
                                    enabled =
                                        pdfPage < pdfPageCount - 1
                                ) {
                                    Text("Next")
                                }
                            }

                        } else {

                            Text(
                                text = previewContent
                            )
                        }

                        Spacer(
                            modifier = Modifier.height(12.dp)
                        )

                        Button(
                            onClick = {
                                showPreview = false
                                pdfBitmap = null
                                previewContent = ""
                            }
                        ) {
                            Text("Close Preview")
                        }
                    }
                }
            }

        } else {

            Text(
                text = "No file selected",
                color = Color(0xFFB7BED1)
            )
        }
    }
}