# WinkIt

**Gesture-triggered automation for Android — record a wink or hand sign, map it to an action, and trigger it from anywhere.**

> **Created by [Abhirup Guha](https://github.com/fir3storm)**

WinkIt is an Android app that uses your front camera and on-device machine learning to recognize **custom gestures you record yourself** — such as a left wink, a specific hand pose, or a facial expression — and automatically runs **system actions** like locking the phone, turning off the screen, opening an app, or force-stopping WhatsApp.

All gesture processing happens **on your device**. No cloud, no accounts, no data collection.

---

## Table of contents

- [Features](#features)
- [How it works](#how-it-works)
- [Screenshots & flow](#screenshots--flow)
- [Requirements](#requirements)
- [Getting started](#getting-started)
- [Usage guide](#usage-guide)
- [Supported actions](#supported-actions)
- [Permissions explained](#permissions-explained)
- [Architecture](#architecture)
- [Project structure](#project-structure)
- [Building from source](#building-from-source)
- [Troubleshooting](#troubleshooting)
- [Known limitations](#known-limitations)
- [Tech stack](#tech-stack)
- [Author](#author)
- [License](#license)

---

## Features

| Feature | Description |
|---------|-------------|
| **Custom gesture recording** | Record your own face/wink or hand-pose gestures with 5 guided samples |
| **On-device ML** | MediaPipe Face & Hand Landmarkers — no internet required after model download |
| **Action mapping** | Assign one or more actions per gesture (lock, home, open app, force-stop, flashlight) |
| **Background monitoring** | Foreground service keeps watching via front camera while you use other apps |
| **Prototype matching** | Lightweight k-NN / distance matching — no Python training pipeline needed |
| **Adjustable sensitivity** | Per-gesture threshold slider + global cooldown in Settings |
| **Privacy-first** | Camera frames are processed in memory only; nothing is saved to disk |

---

## How it works

```mermaid
flowchart LR
    Camera[Front camera] --> ML[MediaPipe ML]
    ML --> Match[Gesture matcher]
    Match --> Actions[Action executor]
    Actions --> Lock[Lock screen]
    Actions --> Home[Go home]
    Actions --> Apps[Open / force-stop apps]
```

1. **Record** — You perform a gesture 5 times. WinkIt extracts face blendshapes (for winks) or normalized hand landmarks (for poses) and stores them as prototypes in a local Room database.
2. **Map** — You link each saved gesture to actions (e.g. *left wink → lock screen*).
3. **Monitor** — A foreground service reads camera frames at ~15 FPS, runs MediaPipe, and compares live features against your saved prototypes.
4. **Act** — On a confident match (with cooldown debouncing), WinkIt executes the mapped actions via an AccessibilityService.

---

## Screenshots & flow

```
┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│  Permissions    │ ──► │  Record gesture │ ──► │  Map actions    │
│  wizard         │     │  (Face / Hand)  │     │  (Lock, etc.)   │
└─────────────────┘     └─────────────────┘     └─────────────────┘
                                                        │
                                                        ▼
                                               ┌─────────────────┐
                                               │  Home: toggle   │
                                               │  Monitoring ON  │
                                               └─────────────────┘
```

---

## Requirements

| Requirement | Details |
|-------------|---------|
| **Android version** | Android 9+ (API 28 minimum), tested against API 35 |
| **Hardware** | Front-facing camera |
| **Device** | Physical phone (emulator lacks reliable camera + ML) |
| **IDE** | Android Studio Ladybug or newer |
| **JDK** | Java 17+ (Android Studio bundled JBR works) |

---

## Getting started

### Option A — Build in Android Studio (recommended)

1. Clone the repository:
   ```bash
   git clone https://github.com/fir3storm/WinkIt.git
   cd WinkIt
   ```
2. Open the folder in **Android Studio**.
3. Create `local.properties` if missing (Android Studio usually does this automatically):
   ```properties
   sdk.dir=C\:\\Users\\YOUR_USER\\AppData\\Local\\Android\\Sdk
   ```
4. Sync Gradle. On first build, MediaPipe models download automatically:
   - `face_landmarker.task`
   - `hand_landmarker.task`
5. Connect a physical device, enable **USB debugging**, and click **Run**.

### Option B — Command line

```bash
git clone https://github.com/fir3storm/WinkIt.git
cd WinkIt
# Ensure local.properties points to your Android SDK
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## Usage guide

### First launch — permissions

WinkIt walks you through four permission areas:

| Permission | Why it's needed |
|------------|-----------------|
| **Camera** | Capture frames for gesture detection |
| **Notifications** | Show persistent "monitoring active" status (Android 13+) |
| **Accessibility** | Lock screen, go home, force-stop apps |
| **Battery optimization** | Keeps the monitor service alive (recommended) |

> **Accessibility is mandatory** for lock screen and force-stop. Open system Settings → Accessibility → enable **WinkIt**.

### Recording a gesture

1. Tap the **+** button on the home screen.
2. Enter a name (e.g. `Left wink`, `Peace sign`).
3. Choose **Face / Wink** or **Hand pose**.
4. Follow the on-screen prompts:
   - **Face:** 3 s calibration (eyes open) → wink 5 times
   - **Hand:** Hold your pose steady for 5 takes (~4 s each)
5. Tap **Done**.

### Mapping actions

1. Tap a saved gesture on the home screen.
2. Pick an **action type** and (if needed) a **target app**.
3. Tap **Add**, then **Test** to verify it works.
4. Adjust the **sensitivity slider** if matches are too loose or too strict.

### Starting background monitoring

1. Return to the home screen.
2. Toggle **Monitoring** ON.
3. A persistent notification appears: *"WinkIt is watching for gestures"*.
4. Switch to any app and perform your gesture — mapped actions fire automatically.

> **Android 14+ rule:** You must start monitoring while the WinkIt app is **visible on screen**. After that, it continues in the background.

---

## Supported actions

| Action | Mechanism | Accessibility required? |
|--------|-----------|-------------------------|
| **Lock screen / screen off** | `GLOBAL_ACTION_LOCK_SCREEN` | Yes |
| **Go home** | `GLOBAL_ACTION_HOME` | Yes |
| **Open app** | Standard `Intent` launch | No |
| **Force-stop app** | Opens App Info → taps Force Stop via accessibility | Yes |
| **Toggle flashlight** | `CameraManager.setTorchMode` | No |

### Example: wink to lock, hand sign to stop WhatsApp

1. Record gesture `Left wink` (Face).
2. Map → **Lock screen**.
3. Record gesture `Fist` (Hand).
4. Map → **Force stop app** → select **WhatsApp**.
5. Enable monitoring. Wink to lock; show fist to kill WhatsApp.

---

## Permissions explained

WinkIt requests sensitive Android capabilities. Here is exactly what each does — and what WinkIt **does not** do:

- **Camera** — Read live preview frames for ML inference only. Frames are never written to storage or transmitted.
- **Accessibility** — Perform lock, home, and automated taps on system Settings for force-stop. WinkIt does not read message content, passwords, or personal data.
- **Foreground service (camera type)** — Required by Android 14+ to access the camera from the background. Shows a visible notification at all times while monitoring.
- **Notifications** — Display monitoring status only.

---

## Architecture

```mermaid
flowchart TB
    subgraph ui [UI - Jetpack Compose]
        Home[HomeScreen]
        Record[RecordGestureScreen]
        Map[ActionMappingScreen]
        Perms[PermissionsScreen]
        Settings[SettingsScreen]
    end

    subgraph data [Data - Room]
        Gestures[(GestureProfiles)]
        Mappings[(ActionMappings)]
    end

    subgraph runtime [Runtime]
        FGS[GestureMonitorService]
        Cam[CameraX]
        Face[FaceLandmarker]
        Hand[HandLandmarker]
        Matcher[GestureMatcher]
        Exec[ActionExecutor]
        A11y[WinkItAccessibilityService]
    end

    Record --> Gestures
    Map --> Mappings
    Home --> FGS
    FGS --> Cam --> Face & Hand
    Face & Hand --> Matcher --> Gestures
    Matcher --> Exec --> Mappings --> A11y
```

### Gesture matching algorithm

**Hand poses:** 21 landmarks normalized relative to the wrist → 63-dimensional feature vector. At runtime, Euclidean distance to stored prototypes; match if distance < threshold.

**Face / wink:** MediaPipe blendshape scores (`eyeBlinkLeft`, `eyeBlinkRight`). Wink events detected by asymmetry + duration (80–500 ms). Matched against recorded wink samples.

**Debouncing:** 2 s default cooldown per gesture (configurable in Settings).

---

## Project structure

```
WinkIt/
├── app/
│   ├── src/main/java/com/winkit/app/
│   │   ├── detection/          # Camera pipeline, ML, matcher, foreground service
│   │   │   ├── CameraPipeline.kt
│   │   │   ├── FaceDetector.kt
│   │   │   ├── HandDetector.kt
│   │   │   ├── GestureMatcher.kt
│   │   │   └── GestureMonitorService.kt
│   │   ├── actions/              # Accessibility service & action execution
│   │   │   ├── WinkItAccessibilityService.kt
│   │   │   ├── ForceStopAutomation.kt
│   │   │   └── ActionExecutor.kt
│   │   ├── data/                 # Room database & repository
│   │   ├── ui/                   # Compose screens
│   │   ├── model/                # Gesture & action types
│   │   └── util/                 # Permission helpers
│   ├── download_models.gradle    # Auto-downloads MediaPipe .task files
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## Building from source

| Step | Command / action |
|------|------------------|
| JDK | Set `org.gradle.java.home` in `gradle.properties` to JDK 17+ if needed |
| SDK | `local.properties` → `sdk.dir=...` |
| Debug APK | `./gradlew assembleDebug` |
| Output | `app/build/outputs/apk/debug/app-debug.apk` |

Models are fetched from Google Cloud Storage on first build (~15 MB total).

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| Monitoring won't start | Grant camera + notifications; start toggle while app is in foreground |
| Lock screen doesn't work | Enable WinkIt in Accessibility settings |
| Force-stop fails | Device UI may use non-English labels — use **Test** button; try English system language |
| Too many false triggers | Lower sensitivity (smaller threshold number = stricter) |
| Gesture not detected | Re-record with better lighting; hold hand pose steadier |
| Service killed by OEM | Disable battery optimization for WinkIt; pin app in recents (Samsung/Xiaomi) |
| Build: SDK not found | Create `local.properties` with correct `sdk.dir` |
| Build: Java 17 required | Point `org.gradle.java.home` to Android Studio JBR |

---

## Known limitations

- **Force-stop automation** is fragile across OEMs and locales — it navigates Settings UI via accessibility.
- **Background camera** consumes noticeable battery; disable monitoring when not needed.
- **Play Store distribution** requires strict review for accessibility + background camera apps; v1 is best suited for personal/sideload use.
- **Dynamic gestures** (waves, swipes) are not supported in v1 — static poses and winks only.
- **Custom ML model training** (MediaPipe Model Maker) is not included; prototypes are recorded on-device.

---

## Tech stack

| Layer | Technology |
|-------|------------|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Camera | CameraX (front camera, ImageAnalysis) |
| ML | MediaPipe Tasks Vision 0.10.26 (`face_landmarker`, `hand_landmarker`) |
| Database | Room |
| Background | Foreground Service (type: `camera`) |
| System actions | AccessibilityService |
| Async | Kotlin Coroutines |
| Min / Target SDK | 28 / 35 |

---

## Author

**Abhirup Guha**

- GitHub: [@fir3storm](https://github.com/fir3storm)
- Project: **WinkIt** — gesture-triggered Android automation

*Created by Abhirup Guha.*

---

## License

This project is provided as-is for personal and educational use. Add an explicit open-source license before public redistribution or Play Store publication.
