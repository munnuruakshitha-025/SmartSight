package com.smartsight.app

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import com.smartsight.app.data.PersonRepository
import com.smartsight.app.data.PrivacyRuleDao
import com.smartsight.app.data.PrivacyRuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledApp(
    val name: String,
    val packageName: String
)

@Composable
fun PrivacySettingsScreen(
    onBack: () -> Unit,
    personRepository: PersonRepository,
    privacyRuleDao: PrivacyRuleDao
) {

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var installedApps by remember {
        mutableStateOf(emptyList<InstalledApp>())
    }

    var appsLoading by remember {
        mutableStateOf(true)
    }

    var appMenuExpanded by remember {
        mutableStateOf(false)
    }

    // Load installed applications

    LaunchedEffect(Unit) {
        try {

            installedApps = withContext(Dispatchers.IO) {

                val intent = Intent(
                    Intent.ACTION_MAIN
                ).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }

                val packageManager = context.packageManager

                packageManager.queryIntentActivities(intent, 0)
                    .map { app ->

                        InstalledApp(
                            name = app.loadLabel(
                                packageManager
                            ).toString(),

                            packageName =
                                app.activityInfo.packageName
                        )
                    }
                    .filter {
                        it.packageName != context.packageName
                    }
                    .distinctBy { it.packageName }
                    .sortedBy { it.name.lowercase() }
            }

        } catch (e: Exception) {

            installedApps = emptyList()

        } finally {

            appsLoading = false
        }
    }

    // Available groups

    val groups = listOf(
        "Owner",
        "Family",
        "Friends",
        "Other",
        "Unknown"
    )

    // Available categories

    val categories = listOf(
        "Apps",
        "Photos",
        "Videos",
        "Files",
        "Contacts",
        "Messages"
    )

    var targetType by remember {
        mutableStateOf("PERSON")
    }

    var selectedTarget by remember {
        mutableStateOf("")
    }

    var selectedCategory by remember {
        mutableStateOf("Apps")
    }

    var itemName by remember {
        mutableStateOf("*")
    }

    var selectedPhotoUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var selectedVideoUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var selectedFileUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var selectedContactUri by remember {
        mutableStateOf<Uri?>(null)
    }

    // Get the display name of a selected file

    fun getItemDisplayName(
        uri: Uri,
        fallback: String
    ): String {

        return try {

            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->

                if (cursor.moveToFirst()) {
                    cursor.getString(0)
                } else {
                    null
                }

            } ?: uri.lastPathSegment ?: fallback

        } catch (e: Exception) {

            uri.lastPathSegment ?: fallback
        }
    }

    // PHOTO PICKER

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        if (uri != null) {

            selectedPhotoUri = uri

            itemName = getItemDisplayName(
                uri,
                "selected_photo"
            )
        }
    }

    // VIDEO PICKER

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        if (uri != null) {

            selectedVideoUri = uri

            itemName = getItemDisplayName(
                uri,
                "selected_video"
            )
        }
    }

    // FILE PICKER

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {

            selectedFileUri = uri

            itemName = getItemDisplayName(
                uri,
                "selected_file"
            )
        }
    }

    // CONTACT PICKER

    val contactPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri ->

        if (uri != null) {

            selectedContactUri = uri

            val contactName = try {

                context.contentResolver.query(
                    uri,
                    arrayOf(
                        ContactsContract.Contacts.DISPLAY_NAME
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->

                    if (cursor.moveToFirst()) {
                        cursor.getString(0)
                    } else {
                        null
                    }

                } ?: "selected_contact"

            } catch (e: Exception) {

                "selected_contact"
            }

            itemName = contactName
        }
    }

    var isHidden by remember {
        mutableStateOf(true)
    }

    var people by remember {
        mutableStateOf(
            emptyList<com.smartsight.app.data.PersonEntity>()
        )
    }

    var savedRules by remember {
        mutableStateOf(emptyList<PrivacyRuleEntity>())
    }

    var targetMenuExpanded by remember {
        mutableStateOf(false)
    }

    var categoryMenuExpanded by remember {
        mutableStateOf(false)
    }

    var message by remember {
        mutableStateOf("Loading privacy settings...")
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    // Refresh database data

    suspend fun refreshData() {

        people = personRepository.getPeople()
        savedRules = privacyRuleDao.getAllRules()
    }

    LaunchedEffect(Unit) {

        try {

            refreshData()
            message = ""

        } catch (e: Exception) {

            message = "Could not load privacy settings."
        }

        isLoading = false
    }

    val targetOptions = if (targetType == "PERSON") {
        people.map { it.name }
    } else {
        groups
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101820))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),

        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Text(
            text = "🔐 Privacy Settings",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF00D9A6)
        )

        Text(
            text = "Control what each person or group can access.",
            color = Color.White
        )

        HorizontalDivider(color = Color.Gray)

        // 1. Select rule type

        Text(
            text = "1. Select Rule Type",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Button(
                onClick = {
                    targetType = "PERSON"
                    selectedTarget = ""
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor =
                        if (targetType == "PERSON")
                            Color(0xFF00A884)
                        else Color.DarkGray
                )
            ) {
                Text("Individual")
            }

            Button(
                onClick = {
                    targetType = "GROUP"
                    selectedTarget = ""
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor =
                        if (targetType == "GROUP")
                            Color(0xFF00A884)
                        else Color.DarkGray
                )
            ) {
                Text("Group")
            }
        }

        // 2. Select person or group

        Text(
            text = if (targetType == "PERSON")
                "2. Select Person"
            else
                "2. Select Group",

            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Box {

            OutlinedButton(
                onClick = {
                    targetMenuExpanded = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {

                Text(
                    text = selectedTarget.ifEmpty {

                        if (targetType == "PERSON")
                            "Choose Registered Person"
                        else
                            "Choose Group"
                    }
                )
            }

            DropdownMenu(
                expanded = targetMenuExpanded,
                onDismissRequest = {
                    targetMenuExpanded = false
                }
            ) {

                targetOptions.forEach { option ->

                    DropdownMenuItem(
                        text = { Text(option) },

                        onClick = {
                            selectedTarget = option
                            targetMenuExpanded = false
                        }
                    )
                }
            }
        }

        if (targetType == "PERSON" && people.isEmpty()) {

            Text(
                text = "No registered people found. Add people first.",
                color = Color.Yellow
            )
        }

        // 3. Select category

        Text(
            text = "3. Select Category",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Box {

            OutlinedButton(
                onClick = {
                    categoryMenuExpanded = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selectedCategory)
            }

            DropdownMenu(
                expanded = categoryMenuExpanded,

                onDismissRequest = {
                    categoryMenuExpanded = false
                }
            ) {

                categories.forEach { category ->

                    DropdownMenuItem(
                        text = { Text(category) },

                        onClick = {

                            selectedCategory = category
                            itemName = "*"

                            selectedPhotoUri = null
                            selectedVideoUri = null
                            selectedFileUri = null
                            selectedContactUri = null

                            categoryMenuExpanded = false
                        }
                    )
                }
            }
        }

        // 4. Select protected item

        Text(
            text = "4. Select Protected Item",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        // APPS

        if (selectedCategory == "Apps") {

            if (appsLoading) {

                CircularProgressIndicator()

            } else {

                Box {

                    OutlinedButton(
                        onClick = {
                            appMenuExpanded = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Text(
                            if (itemName == "*")
                                "All Apps"
                            else
                                installedApps.find {
                                    it.packageName == itemName
                                }?.name ?: itemName
                        )
                    }

                    DropdownMenu(
                        expanded = appMenuExpanded,

                        onDismissRequest = {
                            appMenuExpanded = false
                        }
                    ) {

                        DropdownMenuItem(
                            text = { Text("All Apps") },

                            onClick = {
                                itemName = "*"
                                appMenuExpanded = false
                            }
                        )

                        installedApps.forEach { app ->

                            DropdownMenuItem(
                                text = { Text(app.name) },

                                onClick = {
                                    itemName = app.packageName
                                    appMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

        }

        // PHOTOS

        else if (selectedCategory == "Photos") {

            OutlinedButton(
                onClick = {

                    photoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts
                                .PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select Photo from Gallery")
            }

            if (selectedPhotoUri != null) {

                Text(
                    text = "Selected Photo: $itemName",
                    color = Color(0xFF00D9A6)
                )
            }

            TextButton(
                onClick = {
                    itemName = "*"
                    selectedPhotoUri = null
                }
            ) {
                Text("Select All Photos")
            }
        }

        // VIDEOS

        else if (selectedCategory == "Videos") {

            OutlinedButton(
                onClick = {

                    videoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts
                                .PickVisualMedia.VideoOnly
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select Video from Gallery")
            }

            if (selectedVideoUri != null) {

                Text(
                    text = "Selected Video: $itemName",
                    color = Color(0xFF00D9A6)
                )
            }

            TextButton(
                onClick = {
                    itemName = "*"
                    selectedVideoUri = null
                }
            ) {
                Text("Select All Videos")
            }
        }

        // FILES

        else if (selectedCategory == "Files") {

            OutlinedButton(
                onClick = {

                    filePicker.launch(
                        arrayOf("*/*")
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select File from Storage")
            }

            if (selectedFileUri != null) {

                Text(
                    text = "Selected File: $itemName",
                    color = Color(0xFF00D9A6)
                )
            }

            TextButton(
                onClick = {
                    itemName = "*"
                    selectedFileUri = null
                }
            ) {
                Text("Select All Files")
            }
        }

        // CONTACTS

        else if (selectedCategory == "Contacts") {

            OutlinedButton(
                onClick = {
                    contactPicker.launch(null)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select Contact")
            }

            if (selectedContactUri != null) {

                Text(
                    text = "Selected Contact: $itemName",
                    color = Color(0xFF00D9A6)
                )
            }

            TextButton(
                onClick = {
                    itemName = "*"
                    selectedContactUri = null
                }
            ) {
                Text("Select All Contacts")
            }
        }

        // MESSAGES

        if (selectedCategory == "Messages") {

            OutlinedButton(
                onClick = {
                    contactPicker.launch(null)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select Message Sender")
            }

            if (selectedContactUri != null) {
                Text(
                    text = "Selected Sender: $itemName",
                    color = Color(0xFF00D9A6)
                )
            }

            TextButton(
                onClick = {
                    itemName = "*"
                    selectedContactUri = null
                }
            ) {
                Text("Select All Messages")
            }
        }
        // Show all item selection

        if (
            selectedCategory != "Apps" &&
            selectedCategory != "Messages" &&
            itemName == "*"
        ) {

            Text(
                text = "Selected: All $selectedCategory",
                color = Color(0xFF00D9A6)
            )
        }

        // 5. Choose access

        Text(
            text = "5. Choose Access",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Button(
                onClick = {
                    isHidden = true
                },

                modifier = Modifier.weight(1f),

                colors = ButtonDefaults.buttonColors(
                    containerColor =
                        if (isHidden)
                            Color(0xFFB3261E)
                        else Color.DarkGray
                )
            ) {
                Text("Hidden")
            }

            Button(
                onClick = {
                    isHidden = false
                },

                modifier = Modifier.weight(1f),

                colors = ButtonDefaults.buttonColors(
                    containerColor =
                        if (!isHidden)
                            Color(0xFF00A884)
                        else Color.DarkGray
                )
            ) {
                Text("Visible")
            }
        }

        // Save privacy rule

        Button(
            onClick = {

                scope.launch {

                    try {

                        if (selectedTarget.isBlank()) {

                            message =
                                "Please select a person or group."

                            return@launch
                        }

                        if (itemName.isBlank()) {

                            message =
                                "Please select an item or *."

                            return@launch
                        }

                        val rule = PrivacyRuleEntity(
                            targetType = targetType,
                            targetName = selectedTarget,
                            category = selectedCategory,
                            itemName = itemName.trim(),
                            isHidden = isHidden
                        )

                        privacyRuleDao.insertRule(rule)

                        refreshData()

                        message =
                            "Privacy rule saved successfully!"

                    } catch (e: Exception) {

                        message =
                            "Could not save the privacy rule."
                    }
                }
            },

            modifier = Modifier.fillMaxWidth(),

            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF00D9A6)
            )
        ) {

            Text(
                text = "Save Privacy Rule",
                color = Color.Black,
                fontWeight = FontWeight.Bold
            )
        }

        if (message.isNotEmpty()) {

            Text(
                text = message,

                color =
                    if (message.contains("successfully"))
                        Color(0xFF00D9A6)
                    else Color.Yellow
            )
        }

        HorizontalDivider(color = Color.Gray)

        // 6. Saved privacy rules

        Text(
            text = "6. Saved Privacy Rules",
            color = Color(0xFF00D9A6),
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )

        if (isLoading) {

            CircularProgressIndicator(
                modifier = Modifier.align(
                    Alignment.CenterHorizontally
                )
            )

        } else if (savedRules.isEmpty()) {

            Text(
                text = "No privacy rules saved yet.",
                color = Color.LightGray
            )

        } else {

            savedRules.forEach { rule ->

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF202B35))
                        .padding(12.dp),

                    verticalArrangement =
                        Arrangement.spacedBy(6.dp)
                ) {

                    Text(
                        text = "${rule.targetType}: ${rule.targetName}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Category: ${rule.category}",
                        color = Color.LightGray
                    )

                    Text(
                        text = "Item: ${
                            if (rule.itemName == "*")
                                "All items"
                            else
                                rule.itemName
                        }",
                        color = Color.LightGray
                    )

                    Text(
                        text = if (rule.isHidden)
                            "Access: Hidden"
                        else
                            "Access: Visible",

                        color = if (rule.isHidden)
                            Color(0xFFFF7777)
                        else
                            Color(0xFF00D9A6)
                    )

                    TextButton(
                        onClick = {

                            scope.launch {

                                try {

                                    privacyRuleDao.deleteRule(rule)

                                    refreshData()

                                    message =
                                        "Privacy rule deleted."

                                } catch (e: Exception) {

                                    message =
                                        "Could not delete the rule."
                                }
                            }
                        }
                    ) {

                        Text(
                            text = "Delete Rule",
                            color = Color(0xFFFF7777)
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back to Dashboard")
        }
    }
}