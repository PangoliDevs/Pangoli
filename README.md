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
    <a href="#free-ai-providers-30">30+ Free Providers</a>
    &nbsp;|&nbsp;
    <a href="#releases">Releases</a>
    &nbsp;|&nbsp;
    <a href="#known-issues--message-meanings">Known Issues</a>
    &nbsp;|&nbsp;
    <a href="SECURITY.md">Security</a>
    &nbsp;|&nbsp;
    <a href="PRIVACY.md">Privacy</a>
  </p>
</div>

---

## About

**Pangoli** is a free alternative to **SkyDive by OpenAI** that brings hands-free, step-by-step AI control to both your Android phone and your Windows PC. Bring your own free API key from any of **32 built-in providers** or connect a local server.

> **Note:** Pangoli is an independent community project licensed under MIT. It is not affiliated with or endorsed by OpenAI.

## Key Features

- **3 Themes:** **Dark** (obsidian black + Electric Yellow default), **Night Sky** (deep night-sky blue + pure white), and **Light**.
- **Dynamic Island Always Active:** Stays active on top once you click **Wake Me**, displays colored app logos right before status text (e.g. Chrome, Instagram, YouTube, WhatsApp, Roblox, Spotify, Edge, Telegram), smooth 2-layer mountain-ridge voice waveform, spinner, expandable reply sheet, and mathematically centered Stop/Mic button.
- **Opensky-Style Engine:** Ref-indexed control maps, fixed-path app launcher, clipboard-preserving Unicode paste, and verified step-by-step checks.
- **Rules, Correction Memory & Feedback Loops:** Ships with `RULES.md`, saves spoken corrections (`"when I say X do Y"`, `"not X use Y"`), injects structured JSON context into every AI call, and tracks `screen_changed` feedback.
- **Streaming STT with Barge-In:** Live partial transcripts, instant TTS interruption when you tap or talk, and adaptive turn-detection.
- **Parked Pixel Cursor (PC):** Rests cleanly on the right side of the screen when idle (never stuck to your mouse) and tweens out to click targets with sound.
- **Phone-to-PC QR Pairing:** Link Android and Windows via QR code and send typed or spoken commands remotely.

## Visual Assets

| Pangoli App Icon | Custom Arrow Cursor | Custom Hand Cursor |
| :---: | :---: | :---: |
| <img src="assets/pangoli_logo.png" alt="Pangoli Icon" width="96" /> | <img src="assets/cursor_arrow.png" alt="Pangoli Arrow Cursor" width="64" /> | <img src="assets/cursor_hand.png" alt="Pangoli Hand Cursor" width="64" /> |

## Installation

Visit the tabbed installation site: **https://pangolidevs.github.io/Pangoli/**

### Android (`Pangoli-v1.0.1.apk`)

1. Download **`Pangoli-v1.0.1.apk`** from [Releases](https://github.com/PangoliDevs/Pangoli/releases/latest).
2. Open the APK on Android 8.0+ (API 26+) and allow unknown sources if prompted.
3. Grant Display over apps, Notifications, Microphone, and Accessibility Service.
4. Open **Connect**, choose any free provider, paste your API key, tap **Test & Save**, then open **Voice** and tap **Wake Me**.

### Windows PC (`Pangoli-PC`)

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
```

## Free AI Providers (30+)

| Provider | Base URL | Default Model |
| :--- | :--- | :--- |
| Groq (Free Tier) | `https://api.groq.com/openai/v1` | `llama-3.3-70b-versatile` |
| Google Gemini (Free Tier) | `https://generativelanguage.googleapis.com/v1beta/openai` | `gemini-2.0-flash` |
| OpenRouter (`:free`) | `https://openrouter.ai/api/v1` | `google/gemini-2.0-flash-exp:free` |
| Together AI (Free) | `https://api.together.xyz/v1` | `meta-llama/Llama-3.3-70B-Instruct-Turbo-Free` |
| Mistral AI (Free Tier) | `https://api.mistral.ai/v1` | `mistral-small-latest` |
| Cerebras (Free Tier) | `https://api.cerebras.ai/v1` | `llama3.3-70b` |
| SambaNova Cloud (Free Tier) | `https://api.sambanova.ai/v1` | `Meta-Llama-3.3-70B-Instruct` |
| GitHub Models (Free Tier) | `https://models.inference.ai.azure.com` | `gpt-4o-mini` |
| Hugging Face Router (Free) | `https://router.huggingface.co/v1` | `meta-llama/Llama-3.2-3B-Instruct` |
| Cohere (Free Trial) | `https://api.cohere.com/compatibility/v1` | `command-r-plus` |
| Cloudflare Workers AI (Free) | `https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1` | `@cf/meta/llama-3.1-8b-instruct` |
| Fireworks AI (Free Credit) | `https://api.fireworks.ai/inference/v1` | `accounts/fireworks/models/llama-v3p3-70b-instruct` |
| DeepInfra (Free Tier) | `https://api.deepinfra.com/v1/openai` | `meta-llama/Llama-3.3-70B-Instruct` |
| SiliconFlow (Free Tier) | `https://api.siliconflow.cn/v1` | `Qwen/Qwen2.5-7B-Instruct` |
| NVIDIA NIM (Free Credits) | `https://integrate.api.nvidia.com/v1` | `meta/llama-3.3-70b-instruct` |
| Novita AI (Free Credit) | `https://api.novita.ai/v3/openai` | `meta-llama/llama-3.3-70b-instruct` |
| Chutes AI (Free Tier) | `https://llm.chutes.ai/v1` | `deepseek-ai/DeepSeek-V3-0324` |
| Hyperbolic (Free Credit) | `https://api.hyperbolic.xyz/v1` | `meta-llama/Llama-3.3-70B-Instruct` |
| GLHF.chat (Free) | `https://glhf.chat/api/openai/v1` | `hf:meta-llama/Llama-3.3-70B-Instruct` |
| Nebius AI Studio (Free Credit) | `https://api.studio.nebius.ai/v1` | `meta-llama/Llama-3.3-70B-Instruct` |
| Scaleway GenAI (Free Tier) | `https://api.scaleway.ai/v1` | `llama-3.1-70b-instruct` |
| OVHcloud AI Endpoints (Free) | `https://oai.endpoints.kepler.ai.cloud.ovh.net/v1` | `Meta-Llama-3_3-70B-Instruct` |
| Kluster AI (Free Credit) | `https://api.kluster.ai/v1` | `klusterai/Meta-Llama-3.3-70B-Instruct-Turbo` |
| Featherless AI | `https://api.featherless.ai/v1` | `meta-llama/Meta-Llama-3.1-8B-Instruct` |
| DeepSeek | `https://api.deepseek.com/v1` | `deepseek-chat` |
| xAI Grok | `https://api.x.ai/v1` | `grok-2-latest` |
| Ollama (Local Free) | `http://127.0.0.1:11434/v1` | `llama3.2` |
| LM Studio (Local Free) | `http://127.0.0.1:1234/v1` | `local-model` |
| Jan AI (Local Free) | `http://127.0.0.1:1337/v1` | `llama3.2` |
| KoboldCpp (Local Free) | `http://127.0.0.1:5001/v1` | `default` |
| vLLM (Local Free) | `http://127.0.0.1:8000/v1` | `default` |
| Custom OpenAI-Compatible | `https://api.example.com/v1` | any model |

## Releases

### v1.0.1 (Latest)
- Added separate **Dark**, **Night Sky**, and **Light** themes with the new white pangolin on night-sky blue logo.
- Added **30+ free AI providers** on both Android and Windows PC.
- Added **colored app logos** inline before status text inside the Dynamic Island on both PC and Android.
- Fixed PC cursor to stay **parked cleanly on the right side** instead of following your real mouse.
- Dynamic Island now stays **Active** continuously after clicking **Wake Me**.
- Ported Opensky-style ref-indexed automation engine, 4-mode Dynamic Island, and mathematically centered Stop/Mic button.
- Added `RULES.md`, persistent correction memory, structured JSON state/context injection, feedback loops, streaming STT with barge-in, and `Pangoli-PC/rust_core/` scaffold.
- Fixed `pywebview` startup bug on PC, enlarged PC Dynamic Island text, stripped raw `action =` replies, and added **`Bruh , no tokens?`** on provider/HTTP errors.
- [Download Pangoli-v1.0.1.apk](https://github.com/PangoliDevs/Pangoli/releases/tag/v1.0.1)

### v1.0.0 (Initial Public Release)
- First public release of Pangoli for Android and Windows PC.
- Liquid Glass Dynamic Island (floating pill on Android, flush-top notch on Windows PC).
- QR pairing for phone-to-PC remote control (typed & spoken commands).
- Custom pixel-art cursor with click sound, camera vision, local memory, internet diagnostics, and ask-before-install GitHub skills.
- Google AdMob banner integration (using official test IDs) and MIT / Privacy / Security docs.
- [View v1.0.0 Release](https://github.com/PangoliDevs/Pangoli/releases/tag/v1.0.0)

## Known Issues & Message Meanings

### What Messages Mean

| Message | Meaning | How to Fix |
| :--- | :--- | :--- |
| **`Bruh , no tokens?`** | The AI provider returned an HTTP error (401/402/403/429/5xx), timed out, or ran out of free tokens/quota. | Open **Connect**, switch to another free provider/model, or paste a fresh API key and tap **Test & Save**. |
| **`Done` (when nothing happened)** | The AI provider didn't respond with a valid action (usually due to insufficient tokens, rate limits, or a small model ignoring JSON format). | Check **Connect → Test & Save** or pick a stronger free model. |
| **`Enable Accessibility`** | Android Accessibility Service is off. | Enable **Pangoli** in Android Settings → Accessibility. |
| **`Allow microphone first`** | Microphone permission is missing. | Grant Microphone permission in OS settings. |
| **`No speech heard` / `Didn't catch that`** | Silence or unclear audio reached STT. | Speak closer to the mic after the waveform appears. |
| **`Could not find '<name>' on screen`** | UI Automation didn't expose that button within the time budget. | Ensure the window is visible and repeat with the exact label. |

### Current Limitations
- **Android AdMob test IDs:** Replace the public test IDs in `AndroidManifest.xml` and `AdMobBanner.kt` and add Google UMP consent before Play Store publishing.
- **PC executable size:** PyInstaller bundles Python, `cv2`, `numpy`, `edge-tts`, and `pywebview` (~198 MB). A zero-dependency Rust scaffold is available in `Pangoli-PC/rust_core/` for a future lightweight native port.
- **Non-English UI labels & dynamic app layouts:** Some apps change accessibility trees across updates; connecting an AI key improves reliability.
- **Local HTTP pairing:** External AI calls enforce HTTPS; LAN phone↔PC pairing uses HTTP with constant-time PIN verification and rate limiting.

## License

Released under the [MIT License](LICENSE).
