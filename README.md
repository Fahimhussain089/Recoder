# CallRecoder (Android)

Kotlin + Jetpack Compose app for call recording and personal backup sync.

## Folder layout (important)

```
Testing/
├── basic/      ← Android phone backup app (uploads data)
├── dashboard/  ← Android viewer app (reads GET APIs — live SMS dashboard)
└── backend/    ← Python FastAPI server (separate project, sibling folder)
```

Python code is **not** inside `basic/`. Run the server from the sibling folder:

```bash
cd ../backend
source venv/bin/activate
python run.py
```

Swagger: http://localhost:8000/docs

**Viewer app:** Open sibling folder `../dashboard` to monitor server data (SMS live feed, contacts, calls) on another device. See `../dashboard/README.md`.

## Requirements

- Android Studio (latest stable recommended)
- JDK 17
- Android SDK with API level 36

## Getting Started

1. Open **`basic`** in Android Studio (not the parent `Testing` folder).
2. Let Gradle sync complete.
3. Start backend on PC: `cd ../backend && python run.py`
4. Phone and PC on same WiFi; base URL in app: `http://192.168.1.36:8000/`
5. Run the app on device or emulator.

## Build from Command Line

```bash
./gradlew assembleDebug
```

## Tech Stack

- Kotlin 2.0.21
- Jetpack Compose
- Material 3
- Android Gradle Plugin 9.0.0
- Gradle 9.1.0

## License

This project is for educational purposes.
```
==================Logcate::=========================
SmsContentSync ya BackupSync

LocalHttpClient / SmsApiUploader
```
