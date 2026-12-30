package com.smartsight.app
import android.os.Bundle
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.smartsight.app.data.DatabaseProvider
import com.smartsight.app.data.OwnerEntity
import com.smartsight.app.data.PasswordHasher
import com.smartsight.app.data.PersonEntity
import com.smartsight.app.data.PersonRepository
import com.smartsight.app.ui.theme.SmartSightTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.opencv.android.OpenCVLoader
import java.io.File
import java.util.UUID
import androidx.compose.material3.TextButton
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.Manifest
import android.content.pm.PackageManager
import java.io.DataOutputStream
import java.io.BufferedOutputStream
import java.io.FileOutputStream
private val Background = Color(0xFF0B1020)
private val Accent = Color(0xFF7C83FF)
private val Muted = Color(0xFFB7BED1)

enum class AppScreen {
    CHECKING,
    WELCOME,
    REGISTRATION,
    OWNER_FACE_REGISTRATION,
    LOGIN,
    DASHBOARD,
    MANAGE_PEOPLE,
    FACE_RECOGNITION,
    LIVE_FACE_RECOGNITION,
    PRIVACY_SETTINGS,
    PROTECTED_GALLERY,
    PROTECTED_CONTENT,
    PROTECTED_VIDEOS,
    PROTECTED_FILES,
    PROTECTED_CONTACTS,
    PROTECTED_MESSAGES,
    PROTECTED_APPS,
    ERROR
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        if (OpenCVLoader.initLocal()) {

            lifecycleScope.launch {

                val modelsLoaded = withContext(Dispatchers.IO) {
                    FaceRecognitionManager(applicationContext).loadModels()
                }

                val result = if (modelsLoaded) {
                    "YuNet and SFace models loaded successfully!"
                } else {
                    "Model loading failed. Check Logcat."
                }

                Toast.makeText(
                    this@MainActivity,
                    result,
                    Toast.LENGTH_LONG
                ).show()
            }

        } else {

            Toast.makeText(
                this,
                "OpenCV initialization failed.",
                Toast.LENGTH_LONG
            ).show()
        }

        setContent {
            SmartSightTheme {
                SmartSightApp()
            }
        }
    }
}

@Composable
fun SmartSightApp() {

    val context = LocalContext.current

    var screen by remember {
        mutableStateOf(AppScreen.CHECKING)
    }

    var retryKey by remember {
        mutableIntStateOf(0)
    }

    var startupError by remember {
        mutableStateOf("")
    }

    LaunchedEffect(retryKey) {

        screen = AppScreen.CHECKING

        try {

            val database = DatabaseProvider.getDatabase(context)
            val owner = database.ownerDao().getOwner()

            screen = if (owner == null) {
                AppScreen.WELCOME
            } else {
                AppScreen.LOGIN
            }

        } catch (e: Exception) {

            startupError =
                "Could not check the saved account. Please try again."

            screen = AppScreen.ERROR
        }
    }

    when (screen) {

        AppScreen.CHECKING -> LoadingScreen()

        AppScreen.WELCOME -> WelcomeScreen(
            onGetStarted = {
                screen = AppScreen.REGISTRATION
            }
        )

        AppScreen.REGISTRATION -> OwnerRegistrationScreen(
            onAccountCreated = {
                screen = AppScreen.OWNER_FACE_REGISTRATION
            }
        )

        AppScreen.OWNER_FACE_REGISTRATION -> OwnerFaceRegistrationScreen(
            onBack = {
                screen = AppScreen.LOGIN
            },
            onRegistrationComplete = {
                screen = AppScreen.DASHBOARD
            }
        )

        AppScreen.LOGIN -> OwnerLoginScreen(
            onLoginSuccess = {
                screen = AppScreen.DASHBOARD
            }
        )

        AppScreen.DASHBOARD -> OwnerDashboard(
            onLogout = {
                screen = AppScreen.LOGIN
            },
            onManagePeople = {
                screen = AppScreen.MANAGE_PEOPLE
            },
            onFaceRecognition = {
                screen = AppScreen.FACE_RECOGNITION
            },
            onPrivacySettings = {
                screen = AppScreen.PRIVACY_SETTINGS
            },
            onProtectedGallery = {
                screen = AppScreen.PROTECTED_GALLERY
            },
            onLiveFaceRecognition = {
                screen = AppScreen.LIVE_FACE_RECOGNITION
            },
            onProtectedContent = {
                screen = AppScreen.PROTECTED_CONTENT
            }
        )

        AppScreen.MANAGE_PEOPLE -> ManagePeopleScreen(
            onBack = {
                screen = AppScreen.DASHBOARD
            }
        )

        AppScreen.FACE_RECOGNITION -> FaceRecognitionScreen(
            onBack = {
                screen = AppScreen.DASHBOARD
            }
        )

        AppScreen.LIVE_FACE_RECOGNITION -> LiveFaceRecognitionScreen(
            onBack = {
                screen = AppScreen.DASHBOARD
            }
        )

        AppScreen.PRIVACY_SETTINGS -> PrivacySettingsScreen(
            onBack = {
                screen = AppScreen.DASHBOARD
            },
            personRepository = PersonRepository(
                DatabaseProvider.getDatabase(context).personDao()
            ),
            privacyRuleDao = DatabaseProvider
                .getDatabase(context).privacyRuleDao()
        )

        AppScreen.PROTECTED_GALLERY -> ProtectedGalleryScreen(
            onBack = {
                screen = AppScreen.DASHBOARD
            }
        )

        AppScreen.PROTECTED_CONTENT -> ProtectedContentScreen(
            onBack = {
                screen = AppScreen.DASHBOARD
            },
            onOpenGallery = {
                screen = AppScreen.PROTECTED_GALLERY
            },
            onOpenVideos = {
                screen = AppScreen.PROTECTED_VIDEOS
            },
            onOpenFiles = {
                screen = AppScreen.PROTECTED_FILES
            },
            onOpenContacts = {
                screen = AppScreen.PROTECTED_CONTACTS
            },
            onOpenMessages = {
                screen = AppScreen.PROTECTED_MESSAGES
            },
            onOpenApps = {
                screen = AppScreen.PROTECTED_APPS
            }
        )

        AppScreen.PROTECTED_VIDEOS -> ProtectedVideoScreen(
            onBack = {
                screen = AppScreen.PROTECTED_CONTENT
            }
        )

        AppScreen.PROTECTED_FILES -> ProtectedFilesScreen(
            onBack = {
                screen = AppScreen.PROTECTED_CONTENT
            }
        )

        AppScreen.PROTECTED_CONTACTS -> ProtectedContactsScreen(
            onBack = {
                screen = AppScreen.PROTECTED_CONTENT
            }
        )

        AppScreen.PROTECTED_MESSAGES -> ProtectedMessagesScreen(
            onBack = {
                screen = AppScreen.PROTECTED_CONTENT
            }
        )
        AppScreen.PROTECTED_MESSAGES -> ProtectedMessagesScreen(
            onBack = {
                screen = AppScreen.PROTECTED_CONTENT
            }
        )

        AppScreen.PROTECTED_APPS -> ProtectedAppsScreen(
            onBack = {
                screen = AppScreen.PROTECTED_CONTENT
            }
        )

        AppScreen.ERROR -> ErrorScreen(
            message = startupError,
            onRetry = {
                retryKey++
            }
        )
    }
}

@Composable
fun LoadingScreen() {

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            CircularProgressIndicator(color = Accent)

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                "Checking your account...",
                color = Muted
            )
        }
    }
}

@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            "◈",
            fontSize = 76.sp,
            color = Accent
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "SmartSight",
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            "Your Privacy. Your Control.",
            fontSize = 17.sp,
            color = Muted
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            "Intelligent identity-based privacy protection",
            fontSize = 14.sp,
            color = Color(0xFF929BB2)
        )

        Spacer(modifier = Modifier.height(48.dp))

        Button(
            onClick = onGetStarted,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent
            )
        ) {

            Text(
                "Get Started",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            "Designed to put you in control of your privacy.",
            fontSize = 12.sp,
            color = Color(0xFF737D96)
        )
    }
}

@Composable
fun OwnerRegistrationScreen(onAccountCreated: () -> Unit) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var ownerName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isRegistering by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(modifier = Modifier.height(35.dp))

        Text(
            "◈",
            fontSize = 54.sp,
            color = Accent
        )

        Text(
            "Create Owner Account",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            "Set up your SmartSight owner profile",
            color = Muted,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(30.dp))

        RegistrationField("Owner Name", ownerName) {
            ownerName = it
        }

        RegistrationField("Email Address", email) {
            email = it
        }

        RegistrationField(
            "Create Password",
            password,
            isPassword = true
        ) {
            password = it
        }

        RegistrationField(
            "Confirm Password",
            confirmPassword,
            isPassword = true
        ) {
            confirmPassword = it
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = {

                if (
                    ownerName.isBlank() ||
                    email.isBlank() ||
                    password.isBlank() ||
                    confirmPassword.isBlank()
                ) {

                    message = "Please fill in all fields."

                } else if (
                    !android.util.Patterns.EMAIL_ADDRESS
                        .matcher(email.trim())
                        .matches()
                ) {

                    message = "Please enter a valid email address."

                } else if (password.length < 8) {

                    message =
                        "Password must contain at least 8 characters."

                } else if (password != confirmPassword) {

                    message = "Passwords do not match."

                } else {

                    isRegistering = true
                    message = "Creating your account..."

                    scope.launch {

                        try {

                            val dao = DatabaseProvider
                                .getDatabase(context)
                                .ownerDao()

                            val existingOwner = dao.getOwner()

                            if (existingOwner != null) {

                                message =
                                    "An owner account already exists. Please log in."

                            } else {

                                val passwordCopy = password.toCharArray()

                                val (hash, salt) =
                                    PasswordHasher.hashPassword(passwordCopy)

                                val owner = OwnerEntity(
                                    name = ownerName.trim(),
                                    email = email.trim(),
                                    passwordHash = hash,
                                    passwordSalt = salt
                                )

                                dao.insertOwner(owner)

                                val savedOwner = dao.getOwner()

                                if (savedOwner != null) {
                                    onAccountCreated()
                                } else {
                                    message =
                                        "Account could not be verified. Please try again."
                                }
                            }

                        } catch (e: Exception) {

                            message =
                                "Registration failed. Please try again."

                        } finally {

                            isRegistering = false
                        }
                    }
                }
            },
            enabled = !isRegistering,
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent
            )
        ) {

            Text(
                if (isRegistering) "Please wait..." else "Register",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (message.isNotEmpty()) {

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                message,
                color = Muted,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(25.dp))
    }
}

@Composable
fun OwnerLoginScreen(onLoginSuccess: () -> Unit) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isLoggingIn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            "◈",
            fontSize = 64.sp,
            color = Accent
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "Welcome Back",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            "Owner Login",
            fontSize = 16.sp,
            color = Muted
        )

        Spacer(modifier = Modifier.height(30.dp))

        RegistrationField("Email Address", email) {
            email = it
        }

        RegistrationField(
            "Password",
            password,
            isPassword = true
        ) {
            password = it
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {

                if (email.isBlank() || password.isBlank()) {

                    message = "Please enter your email and password."

                } else {

                    isLoggingIn = true
                    message = "Verifying your account..."

                    scope.launch {

                        try {

                            val owner = withContext(Dispatchers.IO) {
                                DatabaseProvider
                                    .getDatabase(context)
                                    .ownerDao()
                                    .getOwner()
                            }

                            if (owner == null) {

                                message = "Owner profile not found."

                            } else if (
                                !email.trim().equals(
                                    owner.email,
                                    ignoreCase = true
                                )
                            ) {

                                message = "Email does not match the local owner profile."

                            } else {

                                FirebaseAuth.getInstance()
                                    .signInWithEmailAndPassword(
                                        email.trim(),
                                        password
                                    )
                                    .await()

                                password = ""
                                message = ""
                                onLoginSuccess()
                            }

                        } catch (e: Exception) {

                            message = "Login failed. Check your email, password and internet connection."

                        } finally {

                            isLoggingIn = false
                        }
                    }
                }
            },
            enabled = !isLoggingIn,
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent
            )
        ) {
            Text(
                if (isLoggingIn) "Verifying..." else "Login",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(
            onClick = {

                if (email.isBlank()) {

                    message = "Please enter your registered email address."

                } else {

                    message = "Sending reset email..."

                    FirebaseAuth.getInstance()
                        .sendPasswordResetEmail(email.trim())
                        .addOnSuccessListener {
                            message = "Check your email for the password reset link."
                        }
                        .addOnFailureListener {
                            message = "Could not send reset email. Please try again."
                        }
                }
            }
        ) {
            Text(
                text = "Forgot Password?",
                color = Accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (message.isNotEmpty()) {

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                message,
                color = Muted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun OwnerDashboard(
    onLogout: () -> Unit,
    onManagePeople: () -> Unit,
    onFaceRecognition: () -> Unit,
    onPrivacySettings: () -> Unit,
    onProtectedGallery: () -> Unit,
    onLiveFaceRecognition: () -> Unit,
    onProtectedContent: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {

        Column {

            Text(
                text = "◈ SmartSight",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Accent
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Welcome, Owner!",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Text(
                text = "Your privacy, your control.",
                fontSize = 15.sp,
                color = Muted
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                DashboardModuleCard(
                    icon = "👥",
                    title = "Manage People",
                    description = "Register family and friends",
                    onClick = onManagePeople,
                    modifier = Modifier.weight(1f)
                )

                DashboardModuleCard(
                    icon = "📷",
                    title = "Face Recognition",
                    description = "Identify people",
                    onClick = onFaceRecognition,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                DashboardModuleCard(
                    icon = "🔐",
                    title = "Privacy Settings",
                    description = "Configure privacy rules",
                    modifier = Modifier.weight(1f),
                    onClick = onPrivacySettings
                )

                DashboardModuleCard(
                    icon = "🛡️",
                    title = "Protected Content",
                    description = "Manage private content",
                    onClick = onProtectedContent,
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = onProtectedGallery,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("🔒 Protected Gallery")
            }
            Button(
                onClick = onLiveFaceRecognition,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent
                )
            ) {
                Text("📷 Live Privacy Check")
            }
        }

        Button(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent
            )
        ) {

            Text(
                text = "Logout",
                fontSize = 16.sp
            )
        }
    }
}

@Composable
fun DashboardModuleCard(
    icon: String,
    title: String,
    description: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {

    Column(
        modifier = modifier
            .height(155.dp)
            .background(
                color = Color(0xFF202B3D),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable {
                onClick()
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            text = icon,
            fontSize = 30.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = description,
            fontSize = 11.sp,
            color = Muted
        )
    }
}

@Composable
fun ManagePeopleScreen(onBack: () -> Unit) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val repository = remember {
        PersonRepository(
            DatabaseProvider.getDatabase(context).personDao()
        )
    }

    val faceManager = remember {
        FaceRecognitionManager(context)
    }

    var name by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("Family") }

    var people by remember {
        mutableStateOf<List<PersonEntity>>(emptyList())
    }

    var message by remember { mutableStateOf("") }

    var selectedPhotoUris by remember {
        mutableStateOf<List<Uri>>(emptyList())
    }

    var isRegistering by remember {
        mutableStateOf(false)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = 10
        )
    ) { uris ->

        if (uris.isEmpty()) {

            message = "No photos selected."

        } else {

            val combined = (selectedPhotoUris + uris).distinct()

            if (combined.size > 10) {

                message = "Maximum 10 photos are allowed."

            } else {

                selectedPhotoUris = combined

                message =
                    "${combined.size} photos selected. At least 3 usable face photos are required."
            }
        }
    }

    LaunchedEffect(Unit) {

        people = withContext(Dispatchers.IO) {
            repository.getPeople()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent
            )
        ) {
            Text("← Back")
        }

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            "Manage People",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            "Register people with multiple clear face photos.",
            color = Muted
        )

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            "Register New Person",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(15.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Person's name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(15.dp))

        Text(
            "Select Group",
            color = Color.White
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            listOf("Family", "Friends", "Other").forEach { group ->

                Button(
                    onClick = {
                        selectedGroup = group
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedGroup == group) {
                            Accent
                        } else {
                            Color(0xFF202B3D)
                        }
                    )
                ) {
                    Text(group)
                }
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        Text(
            "Registration photos: ${selectedPhotoUris.size}/10",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Select at least 3 clear photos of the same person. Use different angles and lighting.",
            color = Muted,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly
                    )
                )
            },
            enabled = !isRegistering &&
                    selectedPhotoUris.size < 10,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF202B3D)
            )
        ) {
            Text("Add Photos from Gallery")
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {

                when {

                    name.isBlank() -> {

                        message =
                            "Please enter a person's name."
                    }

                    people.any {
                        it.name.trim().equals(
                            name.trim(),
                            ignoreCase = true
                        )
                    } -> {

                        message =
                            "This person is already registered."
                    }

                    selectedPhotoUris.size < 3 -> {

                        message =
                            "Please add at least 3 photos before registration."
                    }

                    else -> {

                        val photosToProcess = selectedPhotoUris
                        val personName = name.trim()
                        val groupName = selectedGroup

                        scope.launch {

                            isRegistering = true

                            message =
                                "Checking photos and extracting facial features..."

                            var createdFolder: File? = null

                            try {

                                val registrationResult =
                                    withContext(Dispatchers.IO) {

                                        if (!faceManager.loadModels()) {
                                            throw Exception(
                                                "Could not load AI face recognition models."
                                            )
                                        }

                                        val folder = File(
                                            context.filesDir,
                                            "person_${UUID.randomUUID()}"
                                        )

                                        if (!folder.mkdirs()) {
                                            throw Exception(
                                                "Could not create person folder."
                                            )
                                        }

                                        createdFolder = folder

                                        val newHashes = mutableSetOf<String>()

                                        val validEmbeddings =
                                            mutableListOf<FloatArray>()

                                        val errors =
                                            mutableListOf<String>()

                                        photosToProcess.forEachIndexed {
                                                index, uri ->

                                            val photoFile = File(
                                                folder,
                                                "face_${index + 1}.jpg"
                                            )

                                            try {

                                                context.contentResolver
                                                    .openInputStream(uri)
                                                    ?.use { input ->

                                                        photoFile.outputStream().use { output ->
                                                            input.copyTo(output)
                                                        }
                                                    }
                                                    ?: throw Exception(
                                                        "Could not read photo."
                                                    )

                                                val hash =
                                                    calculatePhotoHash(photoFile)

                                                if (!newHashes.add(hash)) {
                                                    throw Exception(
                                                        "Duplicate photo selected."
                                                    )
                                                }

                                                // Check duplicate photos against existing people.
                                                people.forEach { existingPerson ->

                                                    val oldPath =
                                                        existingPerson.photoPath

                                                    if (oldPath != null) {

                                                        val oldFile = File(oldPath)

                                                        val oldPhotos =
                                                            if (oldFile.isDirectory) {

                                                                oldFile.listFiles()
                                                                    ?.filter {
                                                                        it.isFile &&
                                                                                it.extension.lowercase() in
                                                                                listOf(
                                                                                    "jpg",
                                                                                    "jpeg",
                                                                                    "png"
                                                                                )
                                                                    } ?: emptyList()

                                                            } else if (oldFile.isFile) {

                                                                listOf(oldFile)

                                                            } else {

                                                                emptyList()
                                                            }

                                                        if (oldPhotos.any {
                                                                calculatePhotoHash(it) == hash
                                                            }
                                                        ) {
                                                            throw Exception(
                                                                "Photo already belongs to ${existingPerson.name}."
                                                            )
                                                        }
                                                    }
                                                }

                                                val bitmap =
                                                    BitmapFactory.decodeFile(
                                                        photoFile.absolutePath
                                                    ) ?: throw Exception(
                                                        "Could not decode photo."
                                                    )

                                                try {

                                                    val embedding =
                                                        faceManager.extractFaceEmbedding(bitmap)

                                                    validEmbeddings.add(embedding)

                                                } finally {

                                                    bitmap.recycle()
                                                }

                                            } catch (e: Exception) {

                                                photoFile.delete()

                                                errors.add(
                                                    "Photo ${index + 1}: ${e.message}"
                                                )
                                            }
                                        }

                                        if (validEmbeddings.size < 3) {
                                            throw Exception(
                                                "Only ${validEmbeddings.size} usable face photos found. At least 3 are required. Please add more clear photos."
                                            )
                                        }

                                        // Save validated face embeddings.
                                        val embeddingFile = File(
                                            folder,
                                            "face_embeddings.bin"
                                        )

                                        java.io.DataOutputStream(
                                            java.io.BufferedOutputStream(
                                                java.io.FileOutputStream(
                                                    embeddingFile
                                                )
                                            )
                                        ).use { output ->

                                            output.writeInt(validEmbeddings.size)

                                            validEmbeddings.forEach { embedding ->

                                                output.writeInt(embedding.size)

                                                embedding.forEach { value ->
                                                    output.writeFloat(value)
                                                }
                                            }
                                        }

                                        // Save the person only after successful validation.
                                        repository.addPerson(
                                            name = personName,
                                            groupName = groupName,
                                            photoPath = folder.absolutePath
                                        )

                                        Pair(
                                            validEmbeddings.size,
                                            errors
                                        )
                                    }

                                people = withContext(Dispatchers.IO) {
                                    repository.getPeople()
                                }

                                name = ""
                                selectedPhotoUris = emptyList()

                                message =
                                    "Registration complete! ${registrationResult.first} usable face photos saved for $personName."

                                if (registrationResult.second.isNotEmpty()) {

                                    message +=
                                        "\nSome photos were rejected. ${registrationResult.second.size} photo(s) were not usable."
                                }

                            } catch (e: Exception) {

                                withContext(Dispatchers.IO) {
                                    createdFolder?.deleteRecursively()
                                }

                                message = e.message
                                    ?: "Registration failed. Please try again."

                            } finally {

                                isRegistering = false
                            }
                        }
                    }
                }
            },
            enabled = !isRegistering,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent
            )
        ) {

            Text(
                if (isRegistering) {
                    "Checking Photos..."
                } else {
                    "Register Person"
                }
            )
        }

        if (isRegistering) {

            Spacer(modifier = Modifier.height(12.dp))

            CircularProgressIndicator(color = Accent)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = message,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            "Registered People (${people.size})",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (people.isEmpty()) {

            Text(
                "No people registered yet.",
                color = Muted
            )

        } else {

            people.forEach { person ->

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {

                        Text(
                            "${person.name} • ${person.groupName}",
                            color = Color.White
                        )

                        Text(
                            "Face registration saved",
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = {

                            scope.launch {

                                withContext(Dispatchers.IO) {

                                    repository.removePerson(person)

                                    person.photoPath?.let {
                                        File(it).deleteRecursively()
                                    }
                                }

                                people = withContext(Dispatchers.IO) {
                                    repository.getPeople()
                                }

                                message =
                                    "${person.name} removed successfully."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Red
                        )
                    ) {
                        Text("Delete")
                    }
                }
            }
        }
    }
}

private fun calculatePhotoHash(file: File): String {

    val digest =
        java.security.MessageDigest.getInstance("SHA-256")

    val bytes = file.readBytes()
    val hashBytes = digest.digest(bytes)

    return hashBytes.joinToString("") { byte ->
        "%02x".format(byte)
    }
}

@Composable
fun ErrorScreen(
    message: String,
    onRetry: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            message,
            color = Muted
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent
            )
        ) {
            Text("Try Again")
        }
    }
}

@Composable
fun RegistrationField(
    label: String,
    value: String,
    isPassword: Boolean = false,
    onValueChange: (String) -> Unit
) {

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {

        Text(
            label,
            color = Muted,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(7.dp))

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (isPassword) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Accent,
                unfocusedBorderColor = Color(0xFF46506A),
                focusedLabelColor = Accent,
                cursorColor = Accent
            )
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}
