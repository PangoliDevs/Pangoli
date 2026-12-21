# Pangoli Known Issues & Message Meanings (v1.0.1)

This page documents every currently known bug/limitation in **Pangoli v1.0.1** and what common assistant messages actually mean.

---

## What Messages Mean

| Message you see | What it actually means | How to fix it |
| :--- | :--- | :--- |
| **`Bruh , no tokens?`** | The AI provider returned an HTTP error (401/402/403/429/5xx), timed out, or could not be reached. Most commonly your API key ran out of free quota/tokens, hit a rate limit, or the selected model is unavailable. | Open **Connect**, switch to another free model/provider (e.g., Groq, OpenRouter `:free`, Gemini), or paste a fresh API key and tap **Test & Save**. |
| **`Done` (when nothing actually happened on screen)** | The AI provider returned an empty, malformed, or premature response instead of a valid step action. Usually caused by insufficient tokens, rate limiting, or a small model not following the JSON action format. | Check **Connect → Test & Save**, try a stronger free model, or speak a more direct command (e.g., `"open chrome and search for 13 rajab"`). |
| **`Connect a free AI key in Connect for: ...`** | You are running with no API key saved and gave an open-ended command that isn't covered by the local fast path. | Add a free API key in **Connect**. |
| **`Enable Accessibility`** (Android) | Android Accessibility Service is turned off, so Pangoli cannot read the screen or tap buttons. | Open Android Settings → Accessibility → enable **Pangoli**. |
| **`Allow microphone first`** | Microphone permission is missing or denied. | Grant Microphone permission in Android Settings or Windows Privacy settings. |
| **`No speech heard` / `Didn't catch that`** | Speech recognition received silence or audio too quiet to transcribe. | Move closer to the mic, speak clearly after the waveform appears, or check your default input device. |
| **`Could not find '<name>' on screen`** | The UI Automation tree didn't expose a clickable element matching that name within the time budget. | Make sure the target window is visible and not minimized, or repeat with the exact visible button text. |

---

## Known Bugs & Limitations (v1.0.1)

1. **Android AdMob uses test IDs**
   - `AndroidManifest.xml` and `AdMobBanner.kt` ship with Google's official public **test** AdMob IDs. Live ads and Google UMP consent messaging must be added before publishing to Google Play.
2. **Instagram Share → Copy link timing varies by app version**
   - Instagram changes its UI tree across updates. If a reel is playing when Pangoli opens Instagram, it looks for `Share` / `Copy link` first, then returns Home and searches. On some app versions or languages, a step may need a retry.
3. **Roblox "latest game" card selection depends on Accessibility labels**
   - Roblox renders many game tiles inside custom views; if the `Continue` / `Recently Played` header text isn't exposed to Accessibility, Pangoli may need the game name spoken directly.
4. **PC `Pangoli.exe` is large (~198 MB) and uses Python + WebView2**
   - Packaging Python, `cv2`, `numpy`, `edge-tts`, and `pywebview` with PyInstaller makes the single-file executable large and heavier on RAM than a native binary.
   - **In progress:** A lightweight zero-dependency Rust scaffold has been added at `Pangoli-PC/rust_core/` (`Cargo.toml` + `src/main.rs`) as the starting point for migrating the PC backend and Dynamic Island to native Rust. (`rustc`/`cargo` was not installed on the build machine, so the current release continues to ship the Python/PyInstaller build.)
5. **Voice transcription relies on platform/Google STT**
   - Poor internet connectivity can slow down or drop transcription, and niche names/slang may occasionally be misheard.
6. **Non-English UI labels**
   - Local fallback rules (`open`, `search`, `copy link`, `continue`, `play`) currently match English UI labels best; non-English apps work better with a connected AI key.
7. **PC `send_to_phone` & Android remote server use local HTTP**
   - External AI API calls strictly enforce HTTPS, while local LAN phone↔PC pairing uses HTTP protected by a constant-time PIN check and rate limiting (`429` after 5 failed attempts/minute).
8. **GitHub skill installation (PC)**
   - Asking for project tasks (like `"create a presentation"`) searches GitHub and always asks before cloning a repository. Clones are restricted to `https://github.com/` URLs.

---

Found a new bug? Open an issue at [PangoliDevs/Pangoli/issues](https://github.com/PangoliDevs/Pangoli/issues).
