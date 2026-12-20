<div align="center">
  <img src="assets/pangoli_logo.png" alt="Pangoli Logo" width="128" />
  <h1>Pangoli</h1>
  <p><strong>A free, autonomous, hands-free AI assistant for Android and Windows PC</strong></p>
  <p>A free version of SkyDive by OpenAI, built as an independent open-source project.</p>
  <p>
    <a href="https://github.com/PangoliDevs/Pangoli/releases/latest"><strong>Download Pangoli-v1.0.0.apk</strong></a>
    &nbsp;|&nbsp;
    <a href="#installation">Installation</a>
    &nbsp;|&nbsp;
    <a href="#voice-commands">Voice Commands</a>
    &nbsp;|&nbsp;
    <a href="SECURITY.md">Security</a>
    &nbsp;|&nbsp;
    <a href="PRIVACY.md">Privacy</a>
  </p>
</div>

---

## About

**Pangoli** is a free alternative to **SkyDive by OpenAI** that brings hands-free, step-by-step AI control to both your Android phone and your Windows PC. You bring your own free AI provider key (Groq, Google Gemini, OpenRouter free models, Together, Mistral, Ollama, DeepSeek, or any custom OpenAI-compatible base URL).

> **Note:** Pangoli is an independent community project licensed under MIT. It is not affiliated with or endorsed by OpenAI.

## Key Features

- **Liquid Glass Dynamic Island**
  - **Android:** Floating curved pill overlay at the top with voice-reactive waveform (moves only while you speak).
  - **Windows PC:** Flush-top curved-bottom notch overlay with soft Gaussian-blurred glass highlights and adaptive mic sensitivity.
- **Step-by-Step Verified Automation**
  - Executes multi-step commands sequentially and checks the screen after each action (for example, opening Chrome, selecting an available profile if `"Who's using Chrome?"` appears, focusing the search bar, typing your query, and confirming results loaded).
- **Custom Animated Pixel Cursor**
  - Stays visible while Pangoli is active, tweens smoothly to every target, and plays a crisp click sound.
- **Phone-to-PC Remote Control with QR Pairing**
  - Link your Android phone and Windows PC by scanning the QR code, then send typed or **spoken** commands from mobile straight to your laptop.
- **Camera Vision & Memory**
  - Ask `"what am I holding"` or `"how many calories is this"` to capture a quick frame for analysis without opening the camera app.
  - Local memory persists facts you tell Pangoli (stored strictly on your device).
- **Internet Diagnostics & GitHub Skills**
  - Diagnose slow Wi-Fi / DNS issues and flush DNS automatically on PC.
  - Searches GitHub for helpful skills on project tasks and always asks for confirmation before installing.
- **Custom Themes & Voices**
  - Default **Black & Electric Yellow** dark mode with 7 selectable accent colors and Light/Dark toggle.
  - Open-source neural voices (`edge-tts` on PC, Android TTS) plus optional ElevenLabs support.
  - Global PC hotkey (`Ctrl + Space` by default, configurable in Settings).

## Visual Assets

| Pangoli App Icon | Custom Arrow Cursor | Custom Hand Cursor |
| :---: | :---: | :---: |
| <img src="assets/pangoli_logo.png" alt="Pangoli Icon" width="96" /> | <img src="assets/cursor_arrow.png" alt="Pangoli Arrow Cursor" width="64" /> | <img src="assets/cursor_hand.png" alt="Pangoli Hand Cursor" width="64" /> |

## Repository Structure

```text
Pangoli/                  # Android app (Kotlin, Jetpack Compose, Accessibility, AdMob test IDs)
Pangoli-PC/               # Windows PC companion (Python, pywebview, Win32 layered overlays)
assets/                   # Shared app icon and pixel cursor sprites
LICENSE                   # MIT License
PRIVACY.md                # Privacy, cookies, and data handling notice
SECURITY.md               # Security controls and vulnerability reporting
```

## Installation

### Android App (`Pangoli-v1.0.0.apk`)

1. Download **`Pangoli-v1.0.0.apk`** from the [Releases](https://github.com/PangoliDevs/Pangoli/releases/latest) page.
2. Open the APK on your Android phone (Android 8.0 / API 26 or newer) and allow installing from unknown sources if prompted.
3. Complete the onboarding permissions:
   - **Display over other apps** (for the Dynamic Island and cursor overlay)
   - **Notifications**
   - **Microphone**
   - **Accessibility Service** (so Pangoli can tap, type, and verify steps on screen)
   - **Default Digital Assistant** (optional, for instant wake-up)
4. Open the **Connect** tab, pick a free AI provider, paste your API key, tap **Test & Save**, and then open **Voice** to tap **Wake Me**.

#### Building Android from Source

```bash
cd Pangoli
# Requires JDK 17+, Android SDK (compileSdk 35, buildTools 36.0.0)
# Create Pangoli/local.properties with your sdk.dir path
.\gradlew.bat assembleDebug
# Output: Pangoli/app/build/outputs/apk/debug/Pangoli-v1.0.0.apk
```

> Before publishing to Google Play, replace the official Google AdMob test IDs in `Pangoli/app/src/main/AndroidManifest.xml` and `Pangoli/app/src/main/java/com/pangoli/app/ui/components/AdMobBanner.kt` with your live IDs and enable Google UMP consent messaging.

### Windows PC App (`Pangoli-PC`)

1. Install **Python 3.12** on Windows 10/11.
2. Install dependencies:
   ```powershell
   pip install pywebview pyinstaller pyautogui pygetwindow qrcode pillow sounddevice SpeechRecognition edge-tts uiautomation opencv-python-headless numpy
   ```
3. Run from source:
   ```powershell
   cd Pangoli-PC
   python pangoli_pc.py
   ```
4. Or build a standalone `Pangoli.exe`:
   ```powershell
   cd Pangoli-PC
   python -m PyInstaller --noconfirm Pangoli.spec
   # Output: Pangoli-PC/dist/Pangoli.exe
   ```

## Voice Commands

### Apps & Browsing (PC & Mobile)
- `"open chrome and search for example 13 rajab"` (opens Chrome, selects an available profile if prompted, verifies it opened, searches, and confirms results loaded)
- `"open chrome and click on <profile name>"`
- `"open youtube and search for <query>"`
- `"open instagram and search for <username>"`
- `"open notepad"` / `"open calculator"` / `"open explorer"` / `"open settings"`

### System & Media (PC)
- `"volume up"` / `"volume down"` / `"mute"`
- `"play"` / `"pause"`
- `"scroll down"` / `"scroll up"`
- `"minimize all"` / `"show desktop"`
- Press **`Ctrl + Space`** (configurable in Settings) from anywhere on Windows to wake the Dynamic Island.

### Camera Vision
- `"what am I holding"`
- `"how many calories is this"`
- `"what is this"`

### Memory & Network Diagnostics
- `"remember that <fact>"`
- `"what do you remember"`
- `"why is my internet slow"` / `"fix internet"`

### GitHub Skills (Ask Before Install)
- `"create a presentation"` (searches GitHub for relevant skills and asks for confirmation before cloning any repository)
- Reply `"yes"` to install or `"no"` to skip.

### Remote Mobile-to-PC Control
- Pair your phone via **Settings -> Scan QR** using the QR code shown in the PC app.
- Use **Speak to PC** (voice) or **Send to PC** (text) to run commands remotely on your laptop.

## Security & Privacy

- No API keys, tokens, or personal credentials are committed to this repository.
- External AI provider calls enforce HTTPS (`network_security_config.xml` on Android and URL validation on PC).
- Remote PC HTTP server uses constant-time PIN comparison (`hmac.compare_digest`), rate limiting (`HTTP 429` after 5 failed attempts/minute), and a `4096`-byte body cap.
- Local preferences and memory stay on your device (`SharedPreferences` on Android, `~/.pangoli_pc.json` and `~/.pangoli_memory.json` on PC).
- See [SECURITY.md](SECURITY.md) and [PRIVACY.md](PRIVACY.md) for full details.

## License

Released under the [MIT License](LICENSE).
