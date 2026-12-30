# SmartSight

### Identity-Based Dynamic Privacy Management System

[![SmartSight App Icon](app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp)](https://github.com/munnuruakshitha-025/SmartSight/releases/download/v1.0.0/SmartSight-v1.0.0.apk)

**[⬇ Download SmartSight v1.0.0 APK](https://github.com/munnuruakshitha-025/SmartSight/releases/download/v1.0.0/SmartSight-v1.0.0.apk)**

SmartSight is an Android application that dynamically manages
user privacy based on face recognition and personalized privacy
rules.

The application allows users to control access to sensitive
content depending on who is currently viewing the device.

## Problem Statement

Traditional privacy applications mainly rely on passwords,
PINs and static application locks. They cannot dynamically
adjust privacy settings based on the identity of the person
using or viewing the device.

SmartSight aims to address this limitation through
identity-based privacy management.

## Project Objective

To provide personalized and dynamic privacy protection
using face recognition and a rule-based privacy engine.

## Key Features

- Owner registration and login
- Face registration and recognition
- Multi-person face recognition
- Identity-based privacy management
- Family, Friends and Unknown user groups
- Customizable privacy rules
- Dynamic privacy rule engine
- Live face recognition
- Protected gallery and videos
- Protected files, contacts and messages
- Protected applications section
- Automatic privacy decisions based on recognized people

## Technologies Used

- Kotlin
- Android Studio
- Jetpack Compose
- OpenCV
- CameraX
- YuNet Face Detection
- SFace Face Recognition
- Room Database
- Firebase Authentication
- Gradle
  
## System Architecture

SmartSight follows a modular architecture that combines
face recognition, privacy rule evaluation and protected
content management.

### Architecture Diagram

![SmartSight System Architecture](docs/screenshots/Architecture.png)

### Application Workflow

1. Owner registration and login
2. Registration of trusted people
3. Configuration of privacy rules
4. Live face detection and recognition
5. Identity and group classification
6. Privacy rule evaluation
7. Dynamic access control for protected content

### Main Modules

- Authentication Module
- Face Recognition Module
- People Management Module
- Privacy Settings Module
- Privacy Rule Engine
- Protected Content Module
- Local Database Module

## Application Screenshots

### Dashboard and Authentication

| Dashboard | Login |
|:---:|:---:|
| ![Dashboard](docs/screenshots/Dashboard.jpeg) | ![Login](docs/screenshots/Login.jpeg) |

### People Management

| Manage People | Face Recognition |
|:---:|:---:|
| ![Manage People](docs/screenshots/ManagePeople.jpeg) | ![Face Recognition](docs/screenshots/faceRecognition.jpeg) |

### Live Face Recognition

| Live Face Recognition | Face Recognition Results |
|:---:|:---:|
| ![Live Face Recognition](docs/screenshots/LiveFaceRecognition.jpeg) | ![Recognition Results](docs/screenshots/faceRecognition_01.jpeg) |

### Privacy Settings

| Privacy Settings | Privacy Configuration |
|:---:|:---:|
| ![Privacy Settings](docs/screenshots/PrivacySettings.jpeg) | ![Privacy Configuration](docs/screenshots/PrivacySetting_01.jpeg) |

### Dynamic Privacy Decisions

![Privacy Decisions](docs/screenshots/PrivacyDecisions.jpeg)

### Protected Content

![Protected Content](docs/screenshots/ProtectedContent.jpeg)

### Protected Gallery

| Protected Gallery | Gallery Privacy |
|:---:|:---:|
| ![Protected Gallery](docs/screenshots/protectedGallery.jpeg) | ![Gallery Privacy](docs/screenshots/ProtectedGallery_01.jpeg) |

### Protected Files and Contacts

| Protected Files | Protected Contacts |
|:---:|:---:|
| ![Protected Files](docs/screenshots/ProtectedFiles.jpeg) | ![Protected Contacts](docs/screenshots/ProtectedContacts.jpeg) |

### Protected Messages

![Protected Messages](docs/screenshots/ProtectedMessages.jpeg)

