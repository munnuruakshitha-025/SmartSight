# SmartSight

### Identity-Based Dynamic Privacy Management System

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

### Dashboard

![SmartSight Dashboard](docs/screenshots/Dashboard.jpeg)
