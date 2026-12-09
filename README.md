# JARVIS Local Assistant

A **100% on-device, zero-cloud** Android voice assistant built with Kotlin, Jetpack Compose (Material 3), Room, and Google MediaPipe Tasks GenAI. All wake-word detection, trilingual speech recognition, local LLM reasoning, and British AI butler voice replies run privately on your phone with zero cloud APIs or API keys.

---

## Core Capabilities

- **Hands-Free Single Wake Word (`"Jarvis"`)**: Persistent `FOREGROUND_SERVICE_MICROPHONE` standby listener supporting English, Indian English, and Devanagari Hindi pronunciation variants, with a one-tap pause/resume toggle in both the HUD and Settings.
- **Trilingual Understanding**: Natively parses pure English, Devanagari Hindi (`टॉर्च जला दो`), and code-switched Hinglish (`YouTube par Arijit Singh ka song chalao`, `Subah 7 baje ka alarm laga do`, `Rahul ko WhatsApp kar ki 10 minute mein pahunch raha hoon`).
- **Authentic Jarvis Persona**: Calm British male AI butler offline TTS (`en-GB` / `en-IN` / `hi-IN`) with 3 reply styles: **Classic British Jarvis**, **Hinglish Jarvis**, and **Match User Language**.
- **On-Device AI Brain**:
  - **MediaPipe Tasks GenAI** (`com.google.mediapipe:tasks-genai:0.10.35`) with Mutex-locked `Dispatchers.IO` inference and CPU / GPU (OpenCL) toggle.
  - **Localhost Server Mode** (`http://127.0.0.1:11434`) for Termux Ollama or `llama.cpp`.
  - **Instant Trilingual Quick Rules** ready immediately on first launch before loading any LLM file.
- **Modular Connector Hub**: Phone System, WhatsApp & SMS (safe pre-filled composers), Web Search & Media, Local Smart Home (Home Assistant LAN REST API), Private Local Notes & Calendar, and unlimited user-defined **Custom LAN Webhooks** (`GET`/`POST` + multilingual voice triggers + live test).

---

## 1. Building the APK

1. Open the project in **Android Studio** (or build via Gradle CLI):
   ```bash
   ./gradlew :app:assembleDebug
   ```
2. Install the APK located at `app/build/outputs/apk/debug/app-debug.apk` on an Android 8.0+ (API 26+) device.
3. Grant **Microphone** (and **Notifications** on Android 13+) when prompted to enable voice capture and hands-free `"Jarvis"` standby.

---

## 2. Loading a Local Multilingual `.task` Model

1. Download a quantized MediaPipe GenAI multilingual model to your phone's `Downloads` folder:
   - **Gemma 3 1B Instruct (`gemma3-1b-it-int4.task`)** — fast, compact, strong English/Hindi/Hinglish comprehension.
   - **Qwen2.5-1.5B-Instruct (`.task` / `.litertlm` / `.bin`)** — strong multilingual JSON tool-calling accuracy.
2. Open **JARVIS Local Assistant → AI & Voice** tab.
3. Tap **Pick Local Model** and choose your downloaded `.task`, `.litertlm`, or `.bin` file.
   - The app safely copies the model into private internal storage (`filesDir/models/`) via Android Storage Access Framework (no broad storage permissions required).
4. Keep **CPU (Universal)** selected for maximum compatibility, or toggle **GPU (OpenCL)** on Snapdragon devices for faster inference (automatically falls back to CPU if unsupported).

### Optional: On-Phone Localhost Server (Termux Ollama / llama.cpp)
1. In Termux, run `ollama serve` and pull a multilingual model (e.g., `ollama pull qwen2.5:1.5b`).
2. In **AI & Voice → Local AI Brain Mode**, select **Localhost Server**, verify `http://127.0.0.1:11434`, and tap **Test Localhost**.

---

## 3. Setting Up Offline Hinglish Speech Pack, Wake Word & British Voice

### Offline Multilingual Speech Recognition (Hindi + English + Hinglish)
1. On your Android device, open **Settings → System → Languages & input → On-device speech recognition** (or **Google → Voice → Offline speech recognition**).
2. Download the offline language packs for **English (India)** (`en-IN`), **Hindi (India)** (`hi-IN`), and **English (UK)** (`en-GB`).
3. Inside **JARVIS → AI & Voice → Trilingual Voice Input Mode**, select **Auto Hinglish (Hindi + English Mixed)** (or lock to `hi-IN` / `en-IN`).

### Offline British Male Jarvis Voice
1. On Android, open **Settings → Accessibility / System → Text-to-speech output → Speech Recognition & Synthesis from Google → Install voice data**.
2. Download **English (United Kingdom)** high-quality offline male voices (e.g., `en-gb-x-gbd-local` / `en-gb-x-gbb-local`) plus **English (India)** and **Hindi (India)** for Hinglish/Hindi mode.
3. Optionally import a local Piper/Sherpa `.onnx` British voice file (`en_GB-alan-medium.onnx` or `en_GB-northern_english_male-medium.onnx`) using **Import Piper** in **AI & Voice**.
4. Tap **Test Jarvis Voice** to audition your selected Reply Style.

### Hands-Free `"Jarvis"` Wake-Word Standby
- Toggle **Listening for Jarvis…** in the HUD header or **Always-On Offline Listening** in **AI & Voice**.
- Optionally import a local Sherpa-ONNX / Vosk wake-word pack in **AI & Voice → Import Optional Local Wake-Word Pack**.
- Say **"Jarvis"** alone (waits for your command after the chime) or in one phrase like **"Jarvis, टॉर्च जला दो"** or **"Jarvis, YouTube par Arijit Singh chalao"**.
