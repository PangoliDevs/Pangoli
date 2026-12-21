<div align="center">
  <img src="assets/pangoli_logo.png" alt="Pangoli Logo" width="128" />
  <h1>Pangoli</h1>
  <p><strong>A free, autonomous, hands-free AI assistant for Android and Windows PC</strong></p>
  <p>A free version of SkyDive by OpenAI, built as an independent open-source project.</p>
  <p>
    <a href="https://pangolidevs.github.io/Pangoli/"><strong>Installation Website</strong></a>
    &nbsp;|&nbsp;
    <a href="https://github.com/PangoliDevs/Pangoli/releases/latest"><strong>Download Pangoli-v1.0.1.apk</strong></a>
    &nbsp;|&nbsp;
    <a href="#voice-commands">Voice Commands</a>
    &nbsp;|&nbsp;
    <a href="KNOWN_ISSUES.md">Known Issues &amp; Meanings</a>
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

## What's New in v1.0.1

- **New Night-Sky & White Default Theme + Logo:** Deep night-sky blue (`#09132B` / `#102044`) with crisp white accents and the white pangolin silhouette logo across Android, Windows `Pangoli.exe`, Dynamic Island, and the installation site.
- **Explicit Rules, Persistent Correction Memory, Context & Feedback Loops:** Ships with `RULES.md` (and Android `PangoliAgentRules.kt`), saves spoken corrections (`"when I say X do Y"`, `"not X use Y"`), injects structured JSON context (active screen, memories, corrections, recent feedback) into every AI step, and reports `screen_changed` outcomes back to the planner.
- **Streaming STT with Barge-In & Turn-Detection:** Live partial transcripts inside the Dynamic Island, instant TTS interruption when you tap or start speaking, and longer/adaptive silence handling.
- **Rust Core Scaffold:** Added `Pangoli-PC/rust_core/` as the lightweight starting point for lowering PC RAM and binary size.
- **Opensky-Style Engine & 4-Mode Dynamic Island:** Fast ref-indexed control maps, 2-layer mountain-ridge voice waveform (flat when silent), working spinner, expandable reply sheet, and mathematically centered Stop/Mic button.
- **Instagram & Roblox Automation (Android):**
  - Instagram: if a video/reel is playing on open, copies the link first, goes back/home, opens Search, and searches your query.
  - Roblox: plays your latest game from Continue / Recently Played or searches Roblox directly.
- **Better Listening & Clean Human Replies:** Multi-candidate voice recognition, longer silence patience, no raw `action = ...` text leaked into replies, and friendly **`Bruh , no tokens?`** error message when an AI provider fails or runs out of quota.
- **PC App Fix & Larger Dynamic Island:** Fixed `pywebview` JS API introspection issue so `Pangoli.exe` opens reliably, and enlarged the PC Dynamic Island and its text.
- **GitHub Pages Installation Site:** Live at **https://pangolidevs.github.io/Pangoli/**.

## Visual Assets

| Pangoli App Icon | Custom Arrow Cursor | Custom Hand Cursor |
| :---: | :---: | :---: |
| <img src="assets/pangoli_logo.png" alt="Pangoli Icon" width="96" /> | <img src="assets/cursor_arrow.png" alt="Pangoli Arrow Cursor" width="64" /> | <img src="assets/cursor_hand.png" alt="Pangoli Hand Cursor" width="64" /> |

## Repository Structure

```text
Pangoli/                  # Android app (Kotlin, Jetpack Compose, Accessibility, AdMob test IDs)
Pangoli-PC/               # Windows PC companion (Python, pywebview, Win32 layered overlays)
docs/                     # GitHub Pages installation website (pangolidevs.github.io/Pangoli)
assets/                   # Shared app icon and pixel cursor sprites
KNOWN_ISSUES.md           # Known bugs & what every error/status message means
LICENSE                   # MIT License
PRIVACY.md                # Privacy, cookies, and data handling notice
SECURITY.md               # Security controls and vulnerability reporting
```

## Installation

Visit the live installation page: **https://pangolidevs.github.io/Pangoli/**

### Android App (`Pangoli-v1.0.1.apk`)

1. Download **`Pangoli-v1.0.1.apk`** from the [Releases](https://github.com/PangoliDevs/Pangoli/releases/latest) page.
2. Open the APK on Android 8.0+ (API 26+) and allow installing from unknown sources if prompted.
3. Grant Display over apps, Notifications, Microphone, and Accessibility Service.
4. Open **Connect**, choose a free AI provider, paste your API key, tap **Test & Save**, then open **Voice** and tap **Wake Me**.

### Windows PC App (`Pangoli-PC`)

```powershell
git clone https://github.com/PangoliDevs/Pangoli.git
cd Pangoli/Pangoli-PC
pip install pywebview pyinstaller pyautogui pygetwindow qrcode pillow sounddevice SpeechRecognition edge-tts uiautomation opencv-python-headless numpy
python pangoli_pc.py
```

Build standalone `Pangoli.exe`:

```powershell
cd Pangoli-PC
python -m PyInstaller --noconfirm Pangoli.spec
# Output: Pangoli-PC/dist/Pangoli.exe
```

## Voice Commands

- `"open chrome and search for example 13 rajab"` (opens Chrome, picks any available profile if prompted, searches & verifies)
- `"open instagram and search for BMW"` (copies playing video link first, goes home, searches BMW)
- `"open roblox and play latest game"` (opens Roblox, picks latest game under Continue / Recently Played, taps Play)
- `"open roblox and search for brookhaven"`
- `"volume up"` / `"volume down"` / `"mute"` / `"play"` / `"pause"` / `"scroll down"` / `"scroll up"` / `"minimize all"`
- `"press primary+l"` / `"press ctrl shift tab"` / `"press page down"` (PC)
- `"what am I holding"` / `"how many calories is this"` (silent front-camera vision)
- `"remember that <fact>"` / `"what do you remember"` (local memory)
- `"why is my internet slow"` / `"fix internet"` (PC ping/DNS diagnostics)
- `"create a presentation"` (searches GitHub skills and asks before installing)
- `"open chrome on my pc"` (spoken mobile-to-PC remote control after QR pairing)
- **`Ctrl + Space`** (configurable PC hotkey to wake Dynamic Island)

## Known Bugs & Message Meanings

See **[KNOWN_ISSUES.md](KNOWN_ISSUES.md)** for a full list of current bugs and what messages like **`Bruh , no tokens?`** or **`Done` (with no action)** mean (usually the AI provider didn't respond or ran out of tokens/quota).

## Roadmap

- Evaluate a **Rust** core / Tauri shell for the Windows PC companion to dramatically reduce RAM usage, executable size, and startup time.

## License

Released under the [MIT License](LICENSE).
