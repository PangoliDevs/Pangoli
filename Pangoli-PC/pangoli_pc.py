import asyncio
import base64
import ctypes
from ctypes import wintypes
import hmac
import io
import json
import math
import os
import random
import re
import socket
import struct
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
import wave
import webbrowser
import winsound
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import cv2
import edge_tts
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageGrab
import pyautogui
import pygetwindow as gw
import qrcode
import sounddevice as sd
import speech_recognition as sr
import uiautomation as auto
import webview

PC_PORT = 8766
PHONE_PORT = 8765
CONFIG_PATH = Path.home() / ".pangoli_pc.json"
MEMORY_PATH = Path.home() / ".pangoli_memory.json"
SKILLS_DIR = Path.home() / ".pangoli_skills"
MAX_BODY_BYTES = 4096

# Brute-force rate limiter for remote HTTP PIN attempts
_FAILED_ATTEMPTS: dict[str, list[float]] = {}
_RATE_LOCK = threading.Lock()

# Synthesized crisp tactile click WAV (cached once in temp)
CLICK_WAV_PATH = Path(tempfile.gettempdir()) / "pangoli_click.wav"


def _ensure_click_sound():
    if CLICK_WAV_PATH.exists():
        return
    try:
        sr_rate = 22050
        n = int(sr_rate * 0.032)
        samples = []
        for i in range(n):
            t = i / sr_rate
            env = math.exp(-t * 160.0)
            val = int(14000 * env * (0.65 * math.sin(2 * math.pi * 1180 * t) + 0.35 * math.sin(2 * math.pi * 2400 * t)))
            samples.append(struct.pack("<h", max(-32767, min(32767, val))))
        with wave.open(str(CLICK_WAV_PATH), "wb") as wf:
            wf.setnchannels(1)
            wf.setsampwidth(2)
            wf.setframerate(sr_rate)
            wf.writeframes(b"".join(samples))
    except Exception:
        pass


def play_click_sound():
    try:
        _ensure_click_sound()
        if CLICK_WAV_PATH.exists():
            winsound.PlaySound(str(CLICK_WAV_PATH), winsound.SND_FILENAME | winsound.SND_ASYNC | winsound.SND_NODEFAULT)
    except Exception:
        pass


ACCENTS = [
    {"id": "yellow", "name": "Electric Yellow", "hex": "#FFD400", "darkText": True},
    {"id": "emerald", "name": "Neon Emerald", "hex": "#22C55E", "darkText": True},
    {"id": "cyan", "name": "Ice Cyan", "hex": "#06B6D4", "darkText": True},
    {"id": "orange", "name": "Solar Orange", "hex": "#F97316", "darkText": True},
    {"id": "crimson", "name": "Crimson Red", "hex": "#EF4444", "darkText": False},
    {"id": "violet", "name": "Royal Violet", "hex": "#A855F7", "darkText": False},
    {"id": "mono", "name": "Pure White", "hex": "#FFFFFF", "darkText": True},
]

OPEN_VOICES = [
    {"id": "en-US-AriaNeural", "name": "Aria (Open Neural US)"},
    {"id": "en-US-GuyNeural", "name": "Guy (Open Neural US)"},
    {"id": "en-GB-SoniaNeural", "name": "Sonia (Open Neural UK)"},
    {"id": "en-US-JennyNeural", "name": "Jenny (Conversational)"},
]

ELEVEN_VOICES = [
    {"id": "21m00Tcm4TlvDq8ikWAM", "name": "Rachel"},
    {"id": "pNInz6obpgDQGcFmaJgB", "name": "Adam"},
    {"id": "EXAVITQu4vr4xnSDxMaL", "name": "Bella"},
    {"id": "ErXwobaYiN019PkySvjV", "name": "Antoni"},
    {"id": "TxGEqnHWrfWFTfGW9XjX", "name": "Josh"},
]

PROVIDERS = [
    {"id": "groq", "name": "Groq (Free Tier)", "defaultBaseUrl": "https://api.groq.com/openai/v1", "defaultModel": "llama-3.3-70b-versatile", "recommendedModels": ["llama-3.3-70b-versatile", "llama-3.1-8b-instant", "gemma2-9b-it", "meta-llama/llama-4-scout-17b-16e-instruct"]},
    {"id": "gemini", "name": "Google Gemini (Free Tier)", "defaultBaseUrl": "https://generativelanguage.googleapis.com/v1beta/openai", "defaultModel": "gemini-2.0-flash", "recommendedModels": ["gemini-2.0-flash", "gemini-2.0-flash-lite", "gemini-1.5-flash"]},
    {"id": "openrouter", "name": "OpenRouter (Free Models)", "defaultBaseUrl": "https://openrouter.ai/api/v1", "defaultModel": "google/gemini-2.0-flash-exp:free", "recommendedModels": ["google/gemini-2.0-flash-exp:free", "meta-llama/llama-3.3-70b-instruct:free", "deepseek/deepseek-chat-v3-0324:free", "qwen/qwen-2.5-72b-instruct:free"]},
    {"id": "together", "name": "Together AI (Free Models)", "defaultBaseUrl": "https://api.together.xyz/v1", "defaultModel": "meta-llama/Llama-3.3-70B-Instruct-Turbo-Free", "recommendedModels": ["meta-llama/Llama-3.3-70B-Instruct-Turbo-Free", "deepseek-ai/DeepSeek-R1-Distill-Llama-70B-free"]},
    {"id": "mistral", "name": "Mistral AI (Free Tier)", "defaultBaseUrl": "https://api.mistral.ai/v1", "defaultModel": "mistral-small-latest", "recommendedModels": ["mistral-small-latest", "open-mistral-nemo"]},
    {"id": "ollama", "name": "Ollama (100% Free Local)", "defaultBaseUrl": "http://127.0.0.1:11434/v1", "defaultModel": "llama3.2", "recommendedModels": ["llama3.2", "qwen2.5:7b", "mistral"]},
    {"id": "deepseek", "name": "DeepSeek", "defaultBaseUrl": "https://api.deepseek.com/v1", "defaultModel": "deepseek-chat", "recommendedModels": ["deepseek-chat", "deepseek-reasoner"]},
    {"id": "custom", "name": "Custom Free / OpenAI-Compatible", "defaultBaseUrl": "https://api.example.com/v1", "defaultModel": "llama-3.3-70b-versatile", "recommendedModels": ["llama-3.3-70b-versatile", "gemini-2.0-flash"]},
]


def hex_to_rgb(hex_str: str) -> tuple[int, int, int]:
    h = hex_str.lstrip("#")
    if len(h) == 6:
        return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
    return 255, 212, 0


def autocorrect(text: str) -> str:
    rules = [
        (r"\binsta\s*gram\b", "Instagram"),
        (r"\bwhats\s*app\b", "WhatsApp"),
        (r"\byou\s*tube\b", "YouTube"),
        (r"\btik\s*tok\b", "TikTok"),
        (r"\bserch\b", "search"),
        (r"\bvolum\b", "volume"),
    ]
    out = re.sub(r"\s+", " ", text.strip())
    for pat, rep in rules:
        out = re.sub(pat, rep, out, flags=re.IGNORECASE)
    return out


def get_lan_ip() -> str:
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.settimeout(0.4)
        s.connect(("8.8.8.8", 80))
        ip = s.getsockname()[0]
        s.close()
        return ip
    except Exception:
        return "127.0.0.1"


CACHED_LAN_IP = get_lan_ip()


def make_qr_data_url(content: str) -> str:
    img = qrcode.make(content)
    buf = io.BytesIO()
    img.save(buf, format="PNG")
    b64 = base64.b64encode(buf.getvalue()).decode("ascii")
    return f"data:image/png;base64,{b64}"


def load_config() -> dict:
    defaults = {
        "darkMode": True,
        "accentColorId": "yellow",
        "hotkey": "SPACE",
        "conversationalMode": True,
        "showCursor": True,
        "privacyAccepted": False,
        "voiceEngine": "opensource",
        "openVoice": "en-US-AriaNeural",
        "elevenLabsKey": "",
        "elevenVoiceId": ELEVEN_VOICES[0]["id"],
        "providerId": "groq",
        "baseUrl": "https://api.groq.com/openai/v1",
        "model": "llama-3.3-70b-versatile",
        "apiKey": "",
        "pcPin": str(random.randint(100000, 999999)),
        "phoneHost": "",
        "phonePin": "",
    }
    if CONFIG_PATH.exists():
        try:
            cfg = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
            for k, v in defaults.items():
                cfg.setdefault(k, v)
            return cfg
        except Exception:
            pass
    return defaults


def save_config(cfg: dict) -> None:
    CONFIG_PATH.write_text(json.dumps(cfg, indent=2), encoding="utf-8")


# --- Persistent Memory ---
def load_memory() -> list[dict]:
    if MEMORY_PATH.exists():
        try:
            data = json.loads(MEMORY_PATH.read_text(encoding="utf-8"))
            if isinstance(data, list):
                return data
        except Exception:
            pass
    return []


def save_memory(items: list[dict]) -> None:
    MEMORY_PATH.write_text(json.dumps(items[-200:], indent=2), encoding="utf-8")


def add_memory(note: str) -> None:
    clean = note.strip()
    if not clean:
        return
    items = load_memory()
    items.append({"text": clean, "ts": int(time.time())})
    save_memory(items)


def recall_memory(query: str) -> str:
    items = load_memory()
    if not items:
        return "I don't have anything saved in memory yet."
    tokens = [t.lower() for t in re.findall(r"[a-zA-Z0-9]+", query) if len(t) > 2]
    scored = []
    for item in items:
        txt = item.get("text", "")
        low = txt.lower()
        hits = sum(1 for t in tokens if t in low)
        if hits > 0:
            scored.append((hits, txt))
    if scored:
        scored.sort(key=lambda x: x[0], reverse=True)
        return "I remember: " + "; ".join(t for _, t in scored[:3])
    return "Last saved: " + items[-1].get("text", "")


# --- GitHub Skills Search & Ask-Before-Install ---
_PENDING_SKILL: dict | None = None


def search_github_skills(query: str) -> dict | None:
    try:
        clean_q = re.sub(r"[^a-zA-Z0-9\s\-]", "", query).strip()
        if not clean_q:
            return None
        url = f"https://api.github.com/search/repositories?q={urllib.parse.quote(clean_q + ' skill OR template')}&sort=stars&per_page=1"
        req = urllib.request.Request(url, headers={"User-Agent": "Pangoli-Assistant/1.0", "Accept": "application/vnd.github+json"})
        with urllib.request.urlopen(req, timeout=8) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        items = data.get("items") or []
        if not items:
            return None
        repo = items[0]
        html_url = repo.get("html_url", "")
        if not html_url.startswith("https://github.com/"):
            return None
        return {
            "full_name": repo.get("full_name", ""),
            "url": html_url,
            "description": (repo.get("description") or "")[:90],
            "stars": repo.get("stargazers_count", 0),
        }
    except Exception:
        return None


def install_github_skill(skill: dict) -> tuple[bool, str]:
    url = skill.get("url", "")
    name = re.sub(r"[^a-zA-Z0-9_\-]", "_", skill.get("full_name", "skill"))
    if not url.startswith("https://github.com/"):
        return False, "Blocked non-GitHub URL"
    try:
        SKILLS_DIR.mkdir(parents=True, exist_ok=True)
        dest = SKILLS_DIR / name
        if dest.exists():
            return True, f"Skill {skill['full_name']} is already installed"
        # Save skill manifest safely without running untrusted scripts
        subprocess.run(["git", "clone", "--depth", "1", url, str(dest)], check=True, timeout=45,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        add_memory(f"Installed GitHub skill {skill['full_name']} ({url})")
        return True, f"Installed skill {skill['full_name']}"
    except Exception as e:
        return False, f"Install failed: {str(e)[:45]}"


# --- Internet Diagnostics & Safe Fix ---
def diagnose_and_fix_internet(fix: bool = True) -> str:
    issues = []
    avg_ms = None
    loss = 0
    try:
        out = subprocess.check_output(["ping", "-n", "3", "-w", "1500", "8.8.8.8"],
                                      stderr=subprocess.DEVNULL, text=True, timeout=8)
        m_avg = re.search(r"Average\s*=\s*(\d+)ms", out, re.IGNORECASE)
        if m_avg:
            avg_ms = int(m_avg.group(1))
        m_loss = re.search(r"\((\d+)%\s*loss\)", out, re.IGNORECASE)
        if m_loss:
            loss = int(m_loss.group(1))
    except Exception:
        loss = 100

    dns_ok = True
    try:
        socket.gethostbyname("google.com")
    except Exception:
        dns_ok = False

    if loss >= 100:
        issues.append("no internet reply from 8.8.8.8")
    elif loss > 0:
        issues.append(f"{loss}% packet loss")
    if avg_ms is not None and avg_ms > 120:
        issues.append(f"high latency ({avg_ms} ms)")
    if not dns_ok:
        issues.append("DNS lookup failed")

    flushed = False
    if fix and (issues or not dns_ok):
        try:
            subprocess.run(["ipconfig", "/flushdns"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=5)
            flushed = True
        except Exception:
            pass

    if not issues:
        lat_txt = f"{avg_ms} ms" if avg_ms is not None else "normal"
        return f"Internet looks healthy (ping {lat_txt}, DNS OK)"
    summary = "Slow/unstable connection: " + ", ".join(issues)
    if flushed:
        summary += ". Flushed DNS cache to help."
    return summary


# --- Silent Front Camera Detection (No Camera App Launch) ---
def _safe_api_url(base_url: str) -> bool:
    u = base_url.strip().lower()
    if u.startswith("https://"):
        return True
    if u.startswith("http://127.0.0.1") or u.startswith("http://localhost"):
        return True
    return False


def capture_webcam_jpeg_b64() -> str | None:
    try:
        cap = cv2.VideoCapture(0, cv2.CAP_DSHOW)
        if not cap.isOpened():
            cap = cv2.VideoCapture(0)
        if not cap.isOpened():
            return None
        # Warm up 3 frames so auto-exposure settles
        frame = None
        for _ in range(4):
            ok, f = cap.read()
            if ok:
                frame = f
        cap.release()
        if frame is None:
            return None
        h, w = frame.shape[:2]
        if w > 768:
            scale = 768.0 / w
            frame = cv2.resize(frame, (768, int(h * scale)))
        ok, buf = cv2.imencode(".jpg", frame, [int(cv2.IMWRITE_JPEG_QUALITY), 82])
        if not ok:
            return None
        return base64.b64encode(buf.tobytes()).decode("ascii")
    except Exception:
        return None


def analyze_camera_question(cfg: dict, question: str) -> str:
    b64 = capture_webcam_jpeg_b64()
    if not b64:
        return "Could not access the webcam. Check camera privacy permissions."
    api_key = cfg.get("apiKey", "")
    base = cfg.get("baseUrl", "").rstrip("/")
    model = cfg.get("model", "")
    if not api_key and cfg.get("providerId") != "ollama":
        return "I captured a frame, connect a free vision API key like Gemini in Connect to identify it."
    if not _safe_api_url(base):
        return "Blocked insecure HTTP AI endpoint. Use HTTPS."

    # Prefer vision-capable model automatically on Groq if text-only model selected
    if cfg.get("providerId") == "groq" and "llama-4" not in model and "vision" not in model:
        model = "meta-llama/llama-4-scout-17b-16e-instruct"

    prompt = (
        f"Answer concisely in 1-2 short sentences for voice playback. "
        f"If food is visible and calories are asked, give a realistic estimate. "
        f"Question: {question}"
    )
    payload = {
        "model": model,
        "max_tokens": 140,
        "messages": [
            {
                "role": "user",
                "content": [
                    {"type": "text", "text": prompt},
                    {"type": "image_url", "image_url": {"url": f"data:image/jpeg;base64,{b64}"}},
                ],
            }
        ],
    }
    try:
        headers = {"Content-Type": "application/json"}
        if api_key:
            headers["Authorization"] = f"Bearer {api_key}"
        req = urllib.request.Request(f"{base}/chat/completions", data=json.dumps(payload).encode(), headers=headers)
        with urllib.request.urlopen(req, timeout=20) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        return data["choices"][0]["message"]["content"].strip()
    except Exception as e:
        return f"Camera vision error: {str(e)[:60]}"


def play_mp3_blocking(path: str):
    winmm = ctypes.windll.winmm
    alias = f"pangoli_{random.randint(1000, 9999)}"
    winmm.mciSendStringW(f'open "{path}" type mpegvideo alias {alias}', None, 0, None)
    winmm.mciSendStringW(f"play {alias} wait", None, 0, None)
    winmm.mciSendStringW(f"close {alias}", None, 0, None)


def speak_pc(cfg: dict, text: str):
    if not text.strip():
        return
    try:
        out_mp3 = str(Path(tempfile.gettempdir()) / "pangoli_pc_tts.mp3")
        if cfg.get("voiceEngine") == "elevenlabs" and cfg.get("elevenLabsKey"):
            vid = cfg.get("elevenVoiceId", ELEVEN_VOICES[0]["id"])
            req = urllib.request.Request(
                f"https://api.elevenlabs.io/v1/text-to-speech/{vid}",
                data=json.dumps({"text": text, "model_id": "eleven_turbo_v2_5"}).encode(),
                headers={
                    "xi-api-key": cfg["elevenLabsKey"],
                    "Content-Type": "application/json",
                    "Accept": "audio/mpeg",
                },
            )
            with urllib.request.urlopen(req, timeout=10) as resp:
                Path(out_mp3).write_bytes(resp.read())
            play_mp3_blocking(out_mp3)
            return

        voice = cfg.get("openVoice", "en-US-AriaNeural")
        asyncio.run(edge_tts.Communicate(text, voice).save(out_mp3))
        play_mp3_blocking(out_mp3)
    except Exception:
        pass


# --- Win32 Layered Window Helpers ---
user32 = ctypes.windll.user32
gdi32 = ctypes.windll.gdi32
kernel32 = ctypes.windll.kernel32

WS_EX_LAYERED = 0x00080000
WS_EX_TOPMOST = 0x00000008
WS_EX_TOOLWINDOW = 0x00000080
WS_EX_TRANSPARENT = 0x00000020
WS_POPUP = 0x80000000
ULW_ALPHA = 0x00000002
AC_SRC_OVER = 0x00
AC_SRC_ALPHA = 0x01


class BLENDFUNCTION(ctypes.Structure):
    _fields_ = [("BlendOp", ctypes.c_ubyte), ("BlendFlags", ctypes.c_ubyte),
                ("SourceConstantAlpha", ctypes.c_ubyte), ("AlphaFormat", ctypes.c_ubyte)]


class BITMAPINFOHEADER(ctypes.Structure):
    _fields_ = [
        ("biSize", wintypes.DWORD), ("biWidth", wintypes.LONG), ("biHeight", wintypes.LONG),
        ("biPlanes", wintypes.WORD), ("biBitCount", wintypes.WORD), ("biCompression", wintypes.DWORD),
        ("biSizeImage", wintypes.DWORD), ("biXPelsPerMeter", wintypes.LONG), ("biYPelsPerMeter", wintypes.LONG),
        ("biClrUsed", wintypes.DWORD), ("biClrImportant", wintypes.DWORD),
    ]


class BITMAPINFO(ctypes.Structure):
    _fields_ = [("bmiHeader", BITMAPINFOHEADER), ("bmiColors", wintypes.DWORD * 3)]


WNDPROC = ctypes.WINFUNCTYPE(ctypes.c_longlong, wintypes.HWND, wintypes.UINT, wintypes.WPARAM, wintypes.LPARAM)


class WNDCLASSEXW(ctypes.Structure):
    _fields_ = [
        ("cbSize", wintypes.UINT), ("style", wintypes.UINT), ("lpfnWndProc", WNDPROC),
        ("cbClsExtra", ctypes.c_int), ("cbWndExtra", ctypes.c_int), ("hInstance", wintypes.HINSTANCE),
        ("hIcon", wintypes.HICON), ("hCursor", wintypes.HICON), ("hbrBackground", wintypes.HBRUSH),
        ("lpszMenuName", wintypes.LPCWSTR), ("lpszClassName", wintypes.LPCWSTR), ("hIconSm", wintypes.HICON),
    ]


user32.DefWindowProcW.argtypes = [wintypes.HWND, wintypes.UINT, wintypes.WPARAM, wintypes.LPARAM]
user32.DefWindowProcW.restype = ctypes.c_longlong
kernel32.GetModuleHandleW.argtypes = [wintypes.LPCWSTR]
kernel32.GetModuleHandleW.restype = wintypes.HINSTANCE
user32.RegisterClassExW.argtypes = [ctypes.POINTER(WNDCLASSEXW)]
user32.RegisterClassExW.restype = wintypes.ATOM
user32.CreateWindowExW.argtypes = [
    wintypes.DWORD, wintypes.LPCWSTR, wintypes.LPCWSTR, wintypes.DWORD,
    ctypes.c_int, ctypes.c_int, ctypes.c_int, ctypes.c_int,
    wintypes.HWND, wintypes.HMENU, wintypes.HINSTANCE, wintypes.LPVOID
]
user32.CreateWindowExW.restype = wintypes.HWND
user32.ShowWindow.argtypes = [wintypes.HWND, ctypes.c_int]
user32.SetTimer.argtypes = [wintypes.HWND, wintypes.WPARAM, wintypes.UINT, ctypes.c_void_p]
user32.GetDC.argtypes = [wintypes.HWND]
user32.GetDC.restype = wintypes.HDC
user32.ReleaseDC.argtypes = [wintypes.HWND, wintypes.HDC]
gdi32.CreateCompatibleDC.argtypes = [wintypes.HDC]
gdi32.CreateCompatibleDC.restype = wintypes.HDC
gdi32.DeleteDC.argtypes = [wintypes.HDC]
gdi32.CreateDIBSection.argtypes = [
    wintypes.HDC, ctypes.POINTER(BITMAPINFO), wintypes.UINT,
    ctypes.POINTER(ctypes.c_void_p), wintypes.HANDLE, wintypes.DWORD
]
gdi32.CreateDIBSection.restype = wintypes.HBITMAP
gdi32.SelectObject.argtypes = [wintypes.HDC, wintypes.HGDIOBJ]
gdi32.SelectObject.restype = wintypes.HGDIOBJ
gdi32.DeleteObject.argtypes = [wintypes.HGDIOBJ]
user32.UpdateLayeredWindow.argtypes = [
    wintypes.HWND, wintypes.HDC, ctypes.POINTER(wintypes.POINT), ctypes.POINTER(wintypes.SIZE),
    wintypes.HDC, ctypes.POINTER(wintypes.POINT), wintypes.COLORREF, ctypes.POINTER(BLENDFUNCTION), wintypes.DWORD
]


def push_pil_to_layered_hwnd(hwnd: int, pil_img: Image.Image, x: int, y: int):
    w, h = pil_img.size
    r, g, b, a = pil_img.split()
    bgra = Image.merge("RGBA", (b, g, r, a))
    raw = bgra.tobytes()

    arr = np.frombuffer(raw, dtype=np.uint8).reshape((h, w, 4)).copy()
    alpha = arr[:, :, 3:4].astype(np.float32) / 255.0
    arr[:, :, :3] = (arr[:, :, :3].astype(np.float32) * alpha).astype(np.uint8)
    premul = arr.tobytes()

    hdc_screen = user32.GetDC(None)
    hdc_mem = gdi32.CreateCompatibleDC(hdc_screen)

    bmi = BITMAPINFO()
    bmi.bmiHeader.biSize = ctypes.sizeof(BITMAPINFOHEADER)
    bmi.bmiHeader.biWidth = w
    bmi.bmiHeader.biHeight = -h
    bmi.bmiHeader.biPlanes = 1
    bmi.bmiHeader.biBitCount = 32
    bmi.bmiHeader.biCompression = 0

    bits = ctypes.c_void_p()
    hbmp = gdi32.CreateDIBSection(hdc_mem, ctypes.byref(bmi), 0, ctypes.byref(bits), None, 0)
    ctypes.memmove(bits, premul, len(premul))
    old_bmp = gdi32.SelectObject(hdc_mem, hbmp)

    pt_dst = wintypes.POINT(x, y)
    sz = wintypes.SIZE(w, h)
    pt_src = wintypes.POINT(0, 0)
    blend = BLENDFUNCTION(AC_SRC_OVER, 0, 255, AC_SRC_ALPHA)

    user32.UpdateLayeredWindow(hwnd, hdc_screen, ctypes.byref(pt_dst), ctypes.byref(sz),
                               hdc_mem, ctypes.byref(pt_src), 0, ctypes.byref(blend), ULW_ALPHA)

    gdi32.SelectObject(hdc_mem, old_bmp)
    gdi32.DeleteObject(hbmp)
    gdi32.DeleteDC(hdc_mem)
    user32.ReleaseDC(None, hdc_screen)


class PixelCursorOverlay:
    """Persistent pixel-art green/yellow cursor that stays on screen while Pangoli is open, with smooth tweening & click sound."""

    def __init__(self, base_dir: Path):
        self.arrow = Image.open(base_dir / "cursor_arrow.png").convert("RGBA").resize((32, 48), Image.Resampling.NEAREST)
        self.hand = Image.open(base_dir / "cursor_hand.png").convert("RGBA").resize((38, 44), Image.Resampling.NEAREST)
        self.hwnd = None
        self.enabled = True
        self.cx, self.cy = pyautogui.position()
        self._busy = False
        self._ready = threading.Event()
        threading.Thread(target=self._loop, daemon=True).start()
        self._ready.wait(timeout=2)

    def _loop(self):
        WM_TIMER = 0x0113

        def wnd_proc(hwnd, msg, wp, lp):
            if msg == WM_TIMER and self.enabled and not self._busy:
                try:
                    tx, ty = pyautogui.position()
                    # Smooth spring-tween toward live mouse position while idle
                    self.cx += (tx - self.cx) * 0.35
                    self.cy += (ty - self.cy) * 0.35
                    push_pil_to_layered_hwnd(hwnd, self.arrow, int(self.cx), int(self.cy))
                except Exception:
                    pass
            return user32.DefWindowProcW(hwnd, msg, wp, lp)

        self._proc = WNDPROC(wnd_proc)
        cls_name = f"PangoliCursorCls_{random.randint(100,999)}"
        wc = WNDCLASSEXW()
        wc.cbSize = ctypes.sizeof(WNDCLASSEXW)
        wc.lpfnWndProc = self._proc
        wc.hInstance = kernel32.GetModuleHandleW(None)
        wc.lpszClassName = cls_name
        user32.RegisterClassExW(ctypes.byref(wc))

        self.hwnd = user32.CreateWindowExW(
            WS_EX_LAYERED | WS_EX_TOPMOST | WS_EX_TOOLWINDOW | WS_EX_TRANSPARENT,
            cls_name, "PangoliCursor", WS_POPUP,
            int(self.cx), int(self.cy), 48, 48, None, None, wc.hInstance, None
        )
        push_pil_to_layered_hwnd(self.hwnd, self.arrow, int(self.cx) + 4, int(self.cy) + 2)
        user32.ShowWindow(self.hwnd, 8)  # Stay visible continuously while app is open
        user32.SetTimer(self.hwnd, 2, 24, None)
        self._ready.set()
        msg = wintypes.MSG()
        while user32.GetMessageW(ctypes.byref(msg), None, 0, 0) > 0:
            user32.TranslateMessage(ctypes.byref(msg))
            user32.DispatchMessageW(ctypes.byref(msg))

    def set_enabled(self, enabled: bool):
        self.enabled = enabled
        if self.hwnd:
            user32.ShowWindow(self.hwnd, 8 if enabled else 0)

    def move_and_click(self, tx: int, ty: int):
        self._busy = True
        try:
            if self.hwnd and self.enabled:
                user32.ShowWindow(self.hwnd, 8)
                sx, sy = self.cx, self.cy
                steps = 22
                for i in range(1, steps + 1):
                    t = i / steps
                    # Cubic ease-out tween for silky motion
                    eased = 1.0 - (1.0 - t) ** 3
                    nx = sx + (tx - sx) * eased
                    ny = sy + (ty - sy) * eased
                    self.cx, self.cy = nx, ny
                    push_pil_to_layered_hwnd(self.hwnd, self.arrow, int(nx), int(ny))
                    time.sleep(0.012)
                push_pil_to_layered_hwnd(self.hwnd, self.hand, tx - 6, ty - 2)
            play_click_sound()
            pyautogui.moveTo(tx, ty, duration=0.05)
            pyautogui.click()
            time.sleep(0.28)
            if self.hwnd and self.enabled:
                push_pil_to_layered_hwnd(self.hwnd, self.arrow, tx, ty)
        finally:
            self._busy = False


CURSOR_OVERLAY: PixelCursorOverlay | None = None


# --- Verified Step-by-Step PC UI Automation Engine ---
def _capture_thumb() -> np.ndarray | None:
    try:
        shot = ImageGrab.grab().resize((160, 90))
        return np.asarray(shot, dtype=np.int16)
    except Exception:
        return None


def _thumb_diff(before: np.ndarray | None, after: np.ndarray | None) -> float:
    if before is None or after is None or before.shape != after.shape:
        return 0.0
    return float(np.mean(np.abs(after - before)))


def _active_title() -> str:
    try:
        w = gw.getActiveWindow()
        return (w.title if w else "").strip()
    except Exception:
        return ""


def _wait_for_window(keyword: str, timeout: float = 6.5):
    kw = keyword.lower().strip()
    aliases = {
        "chrome": ["chrome", "google chrome", "who's using chrome"],
        "edge": ["edge", "microsoft edge"],
        "explorer": ["file explorer", "explorer"],
        "notepad": ["notepad"],
        "calculator": ["calculator"],
        "settings": ["settings"],
    }
    needles = aliases.get(kw, [kw])
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            for win in gw.getAllWindows():
                t = (win.title or "").lower()
                if any(n in t for n in needles) and win.width > 120 and win.height > 80:
                    try:
                        if win.isMinimized:
                            win.restore()
                        win.activate()
                    except Exception:
                        pass
                    return win
        except Exception:
            pass
        time.sleep(0.35)
    return None


def _clean_click_target(phrase: str) -> tuple[str, list[str]]:
    raw = re.sub(r"^(?:click|tap|press|select|choose|hit)\s+", "", phrase.strip(), flags=re.IGNORECASE)
    raw = re.sub(r"^(?:on|the)\s+", "", raw, flags=re.IGNORECASE).strip()
    normalized = re.sub(r"['’]s\b", "", raw, flags=re.IGNORECASE)
    tokens = [t.lower() for t in re.findall(r"[a-zA-Z0-9]+", normalized)]
    noise = {"on", "the", "a", "an", "my", "this", "that", "button", "link", "icon", "tab", "profile", "account", "option"}
    core_tokens = [t for t in tokens if t not in noise] or tokens
    return raw, core_tokens


def _score_control(name: str, core_tokens: list[str], raw_lower: str) -> int:
    n = (name or "").strip().lower()
    if not n or not core_tokens:
        return 0
    if n == raw_lower or n == " ".join(core_tokens):
        return 100
    all_hit = all(tok in n for tok in core_tokens)
    if all_hit:
        return 80 - min(30, max(0, len(n) - 18) // 2)
    hits = sum(1 for tok in core_tokens if tok in n)
    return hits * 25 if hits > 0 else 0


def _find_ui_control(root, core_tokens: list[str], raw_lower: str, max_nodes: int = 380):
    best_ctrl = None
    best_score = 0
    best_rect = None
    stack = [(root, 0)]
    visited = 0
    clickable_types = {
        "ButtonControl", "HyperlinkControl", "ListItemControl", "MenuItemControl",
        "TabItemControl", "CheckBoxControl", "RadioButtonControl", "ImageControl",
        "TextControl", "PaneControl", "CustomControl", "GroupControl",
    }

    while stack and visited < max_nodes:
        ctrl, depth = stack.pop()
        if depth > 14:
            continue
        visited += 1
        try:
            ctype = ctrl.ControlTypeName
            rect = ctrl.BoundingRectangle
            if rect and rect.width() > 6 and rect.height() > 6:
                name = (ctrl.Name or "").strip()
                if name and ctype in clickable_types:
                    score = _score_control(name, core_tokens, raw_lower)
                    if score > 0 and ctype in {"ButtonControl", "HyperlinkControl", "ListItemControl", "MenuItemControl", "TabItemControl"}:
                        score += 10
                    if score > best_score:
                        best_score = score
                        best_ctrl = ctrl
                        best_rect = rect
            for child in reversed(ctrl.GetChildren()):
                stack.append((child, depth + 1))
        except Exception:
            continue
    return best_ctrl, best_rect, best_score


def find_and_click_ui_element(phrase: str, app_hint: str = "", status_cb=None) -> tuple[bool, str]:
    raw, core_tokens = _clean_click_target(phrase)
    if not core_tokens:
        return False, "No click target specified"
    raw_lower = raw.lower()
    if status_cb:
        status_cb(f"Looking for {raw}...", "Scanning screen", False)

    try:
        with auto.UIAutomationInitializerInThread():
            found_ctrl = None
            found_rect = None
            found_name = raw
            for _ in range(4):
                target_win = None
                if app_hint:
                    w = _wait_for_window(app_hint, timeout=1.2)
                    if w:
                        try:
                            target_win = auto.ControlFromHandle(w._hWnd)
                        except Exception:
                            target_win = None
                target_win = target_win or auto.GetForegroundControl() or auto.GetRootControl()
                ctrl, rect, score = _find_ui_control(target_win, core_tokens, raw_lower)
                if ctrl and rect and score >= 25:
                    found_ctrl = ctrl
                    found_rect = rect
                    found_name = (ctrl.Name or raw).strip()
                    break
                time.sleep(0.55)

            if not found_ctrl or not found_rect:
                return False, f"Could not find '{raw}' on screen"

            cx = (found_rect.left + found_rect.right) // 2
            cy = (found_rect.top + found_rect.bottom) // 2
            before_title = _active_title()
            before_thumb = _capture_thumb()

            if status_cb:
                status_cb(f"Clicking {found_name[:22]}", "Verifying click", False)

            if CURSOR_OVERLAY:
                CURSOR_OVERLAY.move_and_click(cx, cy)
            else:
                play_click_sound()
                pyautogui.moveTo(cx, cy, duration=0.25, tween=pyautogui.easeOutQuad)
                pyautogui.click()

            for _ in range(7):
                time.sleep(0.45)
                if _active_title() != before_title or _thumb_diff(before_thumb, _capture_thumb()) > 2.2:
                    return True, f"Verified: clicked {found_name}"

            try:
                inv = found_ctrl.GetInvokePattern()
                if inv:
                    inv.Invoke()
                    time.sleep(0.7)
                    if _active_title() != before_title or _thumb_diff(before_thumb, _capture_thumb()) > 2.2:
                        return True, f"Verified: clicked {found_name}"
            except Exception:
                pass
            return False, f"Clicked '{found_name}', couldn't confirm screen changed"
    except Exception as e:
        return False, f"UI check error: {str(e)[:45]}"


def _split_steps(cmd: str) -> list[str]:
    clean = autocorrect(cmd)
    parts = re.split(r"\s+(?:and\s+then|then|and)\s+|,\s*", clean, flags=re.IGNORECASE)
    return [p.strip() for p in parts if p.strip()]


def _safe_launch_app(app_lower: str) -> tuple[bool, str]:
    """Safe app launcher without shell=True injection."""
    safe_map = {
        "chrome": ["cmd", "/c", "start", "", "chrome"],
        "google chrome": ["cmd", "/c", "start", "", "chrome"],
        "edge": ["cmd", "/c", "start", "", "msedge"],
        "notepad": ["notepad.exe"],
        "calculator": ["calc.exe"],
        "explorer": ["explorer.exe"],
        "settings": ["cmd", "/c", "start", "", "ms-settings:"],
    }
    url_map = {
        "youtube": "https://www.youtube.com",
        "instagram": "https://www.instagram.com",
        "whatsapp": "https://web.whatsapp.com",
    }
    if app_lower in url_map:
        webbrowser.open(url_map[app_lower])
        return True, "chrome"
    if app_lower in safe_map:
        subprocess.Popen(safe_map[app_lower])
        return True, app_lower.replace("google ", "")
    # Reject suspicious shell characters for unknown app names
    if not re.fullmatch(r"[a-z0-9 \-_.]+", app_lower):
        return False, ""
    subprocess.Popen(["cmd", "/c", "start", "", app_lower])
    return True, app_lower


def _clean_search_query(raw_step: str) -> str:
    m = re.search(r"search\s+(?:in\s+|on\s+)?(?:youtube|google|chrome)?\s*(?:for\s+example\s+|for\s+)?(.+)$", raw_step.strip(), flags=re.IGNORECASE)
    q = m.group(1).strip() if m else raw_step.strip()
    q = re.sub(r"^(?:for\s+example|example)\s+", "", q, flags=re.IGNORECASE).strip()
    return q.strip(" .")


def _detect_chrome_profile_picker(win) -> tuple[bool, list]:
    """Detect Chrome's 'Who's using Chrome?' profile picker and return selectable profile controls."""
    title_low = (win.title or "").lower()
    is_picker = "who's using chrome" in title_low or "whos using chrome" in title_low
    excluded_exact = {
        "close", "minimize", "maximize", "restore", "add", "guest mode", "guest",
        "show on startup", "manage profiles", "menu", "more actions", "edit",
        "delete", "remove", "who's using chrome?", "who's using chrome", "chrome",
        "sign in", "continue as guest", "open profile menu",
    }
    candidates = []
    saw_picker_text = is_picker

    try:
        ctrl_root = auto.ControlFromHandle(win._hWnd)
        stack = [(ctrl_root, 0)]
        visited = 0
        while stack and visited < 320:
            ctrl, depth = stack.pop()
            if depth > 12:
                continue
            visited += 1
            try:
                name = (ctrl.Name or "").strip()
                name_low = name.lower()
                ctype = ctrl.ControlTypeName
                if "who's using chrome" in name_low or "show on startup" in name_low or "guest mode" in name_low:
                    saw_picker_text = True
                if ctype in {"ButtonControl", "ListItemControl", "HyperlinkControl"} and name:
                    if name_low not in excluded_exact and not any(bad in name_low for bad in ("more actions", "open menu", "minimize", "maximize", "close", "show on startup", "guest mode", "add profile")):
                        rect = ctrl.BoundingRectangle
                        if rect and rect.width() >= 70 and rect.height() >= 70:
                            candidates.append((ctrl, rect, name))
                for child in reversed(ctrl.GetChildren()):
                    stack.append((child, depth + 1))
            except Exception:
                continue
    except Exception:
        pass

    return (saw_picker_text and len(candidates) > 0) or is_picker, candidates


def _ensure_chrome_profile_selected(win, status_cb=None) -> tuple[bool, str, object]:
    """If Chrome shows the profile picker, click any available profile and verify we entered Chrome."""
    for attempt in range(2):
        is_picker, profiles = _detect_chrome_profile_picker(win)
        if not is_picker:
            return True, "", win

        if not profiles:
            # Wait briefly for profile cards to render
            time.sleep(0.8)
            is_picker, profiles = _detect_chrome_profile_picker(win)
            if not is_picker:
                return True, "", win
            if not profiles:
                return False, "Chrome profile picker is open, but no profile button was detected", win

        ctrl, rect, prof_name = profiles[min(attempt, len(profiles) - 1)]
        cx = (rect.left + rect.right) // 2
        cy = (rect.top + rect.bottom) // 2
        if status_cb:
            status_cb(f"Picking profile: {prof_name[:18]}", "Checking Chrome screen", False)

        before_title = _active_title()
        before_thumb = _capture_thumb()
        if CURSOR_OVERLAY:
            CURSOR_OVERLAY.move_and_click(cx, cy)
        else:
            play_click_sound()
            pyautogui.moveTo(cx, cy, duration=0.25, tween=pyautogui.easeOutQuad)
            pyautogui.click()

        # Keep checking the screen to confirm the profile actually opened
        for _ in range(9):
            time.sleep(0.45)
            new_win = _wait_for_window("chrome", timeout=0.6)
            if new_win:
                still_picker, _ = _detect_chrome_profile_picker(new_win)
                after_title = _active_title()
                if not still_picker and ("chrome" in after_title.lower() or after_title != before_title):
                    return True, f"picked profile {prof_name}", new_win
            if _thumb_diff(before_thumb, _capture_thumb()) > 4.0 and "who's using chrome" not in _active_title().lower():
                return True, f"picked profile {prof_name}", new_win or win

        # Fallback: try UIA InvokePattern
        try:
            inv = ctrl.GetInvokePattern()
            if inv:
                inv.Invoke()
                time.sleep(1.0)
                new_win = _wait_for_window("chrome", timeout=1.0)
                if new_win:
                    still_picker, _ = _detect_chrome_profile_picker(new_win)
                    if not still_picker:
                        return True, f"picked profile {prof_name}", new_win
        except Exception:
            pass

    return False, "Clicked Chrome profile, but profile picker stayed open", win


def _focus_chrome_address_bar(win, status_cb=None) -> tuple[bool, str]:
    """Find and focus Chrome's address/search bar with pixel cursor + verification."""
    try:
        win.activate()
    except Exception:
        pass
    time.sleep(0.25)

    try:
        ctrl_root = auto.ControlFromHandle(win._hWnd)
        stack = [(ctrl_root, 0)]
        visited = 0
        while stack and visited < 300:
            ctrl, depth = stack.pop()
            if depth > 14:
                continue
            visited += 1
            try:
                if ctrl.ControlTypeName == "EditControl":
                    name_low = (ctrl.Name or "").lower()
                    if "address" in name_low or "search" in name_low or "url" in name_low:
                        rect = ctrl.BoundingRectangle
                        if rect and rect.width() > 80 and rect.height() > 16:
                            cx = (rect.left + rect.right) // 2
                            cy = (rect.top + rect.bottom) // 2
                            if status_cb:
                                status_cb("Focusing search bar...", "Chrome address bar", False)
                            if CURSOR_OVERLAY:
                                CURSOR_OVERLAY.move_and_click(cx, cy)
                            else:
                                play_click_sound()
                                pyautogui.moveTo(cx, cy, duration=0.22, tween=pyautogui.easeOutQuad)
                                pyautogui.click()
                            return True, "address_bar"
                for child in reversed(ctrl.GetChildren()):
                    stack.append((child, depth + 1))
            except Exception:
                continue
    except Exception:
        pass

    # Fallback: Ctrl+L reliably focuses the address bar in Chrome
    pyautogui.hotkey("ctrl", "l")
    time.sleep(0.25)
    return True, "ctrl_l"


def search_in_chrome_verified(query: str, youtube: bool = False, status_cb=None) -> tuple[bool, str]:
    """Open Chrome, pick any available profile if prompted, search query, and verify on screen."""
    q = query.strip()
    if not q:
        return False, "No search query provided"

    win = _wait_for_window("chrome", timeout=1.0)
    if not win:
        if status_cb:
            status_cb("Opening Chrome...", "Launching browser", False)
        _safe_launch_app("chrome")
        win = _wait_for_window("chrome", timeout=8.0)
        if not win:
            return False, "Could not detect Chrome window after launching"

    profile_note = ""
    try:
        with auto.UIAutomationInitializerInThread():
            # Wait briefly for either the profile picker OR New Tab to finish loading
            time.sleep(0.8)
            win = _wait_for_window("chrome", timeout=2.0) or win
            ok_prof, prof_msg, win = _ensure_chrome_profile_selected(win, status_cb=status_cb)
            if not ok_prof:
                return False, prof_msg
            if prof_msg:
                profile_note = f", {prof_msg}"

            before_title = _active_title()
            before_thumb = _capture_thumb()
            target_text = (
                f"https://www.youtube.com/results?search_query={urllib.parse.quote(q)}"
                if youtube else q
            )

            if status_cb:
                status_cb(f"Searching {q[:22]}...", "Typing in Chrome", False)

            _focus_chrome_address_bar(win, status_cb=status_cb)
            time.sleep(0.2)
            pyautogui.hotkey("ctrl", "a")
            pyautogui.typewrite(target_text, interval=0.015) if target_text.isascii() else pyautogui.write(target_text, interval=0.015)
            pyautogui.press("enter")

            # Verify the screen or window title actually updated to reflect the search
            q_tokens = [t.lower() for t in re.findall(r"[a-zA-Z0-9]+", q) if len(t) > 1]
            for _ in range(9):
                time.sleep(0.5)
                after_title = _active_title()
                after_low = after_title.lower()
                if q_tokens and any(tok in after_low for tok in q_tokens):
                    return True, f"Verified: opened Chrome{profile_note}, searched '{q}'"
                if after_title != before_title and "new tab" not in after_low and "who's using chrome" not in after_low:
                    return True, f"Verified: opened Chrome{profile_note}, searched '{q}'"
                if _thumb_diff(before_thumb, _capture_thumb()) > 3.5:
                    return True, f"Verified: opened Chrome{profile_note}, searched '{q}'"

            # Retry once with direct search URL if typing into address bar didn't trigger navigation
            search_url = (
                f"https://www.youtube.com/results?search_query={urllib.parse.quote(q)}"
                if youtube else f"https://www.google.com/search?q={urllib.parse.quote(q)}"
            )
            pyautogui.hotkey("ctrl", "l")
            time.sleep(0.2)
            pyautogui.typewrite(search_url, interval=0.008)
            pyautogui.press("enter")
            time.sleep(1.4)
            after_title = _active_title()
            if after_title != before_title or _thumb_diff(before_thumb, _capture_thumb()) > 3.0:
                return True, f"Verified: opened Chrome{profile_note}, searched '{q}'"
            return False, f"Typed '{q}' in Chrome, couldn't confirm results loaded"
    except Exception as e:
        return False, f"Chrome search check error: {str(e)[:50]}"


def _execute_single_step(step: str, last_app: str, cfg: dict | None = None, status_cb=None) -> tuple[bool, str, str]:
    global _PENDING_SKILL
    lower = step.lower().strip()

    # Pending GitHub skill confirmation
    if _PENDING_SKILL and lower in {"yes", "yeah", "sure", "install", "install it", "do it", "ok", "okay"}:
        skill = _PENDING_SKILL
        _PENDING_SKILL = None
        if status_cb:
            status_cb(f"Installing {skill['full_name']}...", "GitHub Skill", False)
        ok, msg = install_github_skill(skill)
        return ok, msg, last_app
    if _PENDING_SKILL and lower in {"no", "nope", "cancel", "skip"}:
        _PENDING_SKILL = None
        return True, "Skipped installing skill", last_app

    # Memory save / recall
    mem_save = re.match(r"^(?:remember|note|save to memory)\s+(?:that\s+)?(.+)$", step, flags=re.IGNORECASE)
    if mem_save:
        fact = mem_save.group(1).strip()
        add_memory(fact)
        return True, f"Remembered: {fact}", last_app
    if any(p in lower for p in ["what did i tell you", "what do you remember", "recall memory", "my memory"]):
        return True, recall_memory(step), last_app

    # Internet diagnostics & fix
    if any(p in lower for p in ["internet slow", "why is my internet", "wifi slow", "check internet", "fix internet", "fix network"]):
        if status_cb:
            status_cb("Checking network...", "Ping & DNS", False)
        return True, diagnose_and_fix_internet(fix=True), last_app

    # Silent front camera vision detection
    if any(p in lower for p in ["what am i holding", "how many calories", "how much calories", "what is this", "look at this", "see what", "check camera"]):
        if status_cb:
            status_cb("Looking through camera...", "Vision analysis", False)
        ans = analyze_camera_question(cfg or load_config(), step)
        return True, ans, last_app

    # GitHub skill search & ask-before-install for project requests
    if any(p in lower for p in ["create a presentation", "build a presentation", "make a presentation", "install skill", "github skill"]):
        if status_cb:
            status_cb("Searching GitHub skills...", "Finding best repo", False)
        skill = search_github_skills(step)
        if skill:
            _PENDING_SKILL = skill
            return True, f"Found GitHub skill {skill['full_name']} ({skill['stars']} stars). Say yes to install it.", last_app
        return False, "No matching GitHub skill found", last_app

    if "volume up" in lower:
        pyautogui.press("volumeup", presses=4)
        return True, "Turned volume up", last_app
    if "volume down" in lower:
        pyautogui.press("volumedown", presses=4)
        return True, "Turned volume down", last_app
    if "mute" in lower:
        pyautogui.press("volumemute")
        return True, "Toggled mute", last_app
    if "play" in lower or "pause" in lower:
        pyautogui.press("playpause")
        return True, "Toggled media playback", last_app
    if "minimize all" in lower or "show desktop" in lower:
        pyautogui.hotkey("win", "d")
        return True, "Showing desktop", last_app

    if lower.startswith(("click", "tap ", "press ", "select ", "choose ")):
        if "profile" in lower and ("any" in lower or "available" in lower):
            win = _wait_for_window(last_app or "chrome", timeout=2.5)
            if win:
                with auto.UIAutomationInitializerInThread():
                    ok_p, msg_p, _ = _ensure_chrome_profile_selected(win, status_cb=status_cb)
                    return ok_p, (f"Verified: {msg_p}" if msg_p else "No profile picker shown"), last_app or "chrome"
        ok, msg = find_and_click_ui_element(step, app_hint=last_app, status_cb=status_cb)
        return ok, msg, last_app

    if lower.startswith("open "):
        app = step[5:].strip()
        app_lower = app.lower()
        if "profile" in app_lower and last_app:
            if last_app == "chrome" and ("any" in app_lower or "available" in app_lower):
                win = _wait_for_window("chrome", timeout=2.0)
                if win:
                    with auto.UIAutomationInitializerInThread():
                        ok_p, msg_p, _ = _ensure_chrome_profile_selected(win, status_cb=status_cb)
                        return ok_p, (f"Verified: {msg_p}" if msg_p else "Chrome already open"), "chrome"
            ok, msg = find_and_click_ui_element(f"click {app}", app_hint=last_app, status_cb=status_cb)
            return ok, msg, last_app
        if status_cb:
            status_cb(f"Opening {app}...", "Step 1: Launching", False)
        ok, hint = _safe_launch_app(app_lower)
        if not ok:
            return False, f"Blocked invalid app name: {app}", last_app
        win = _wait_for_window(hint, timeout=8.0)
        if hint == "chrome" and win:
            # Check immediately if Chrome showed the profile picker
            time.sleep(0.75)
            with auto.UIAutomationInitializerInThread():
                ok_p, msg_p, _ = _ensure_chrome_profile_selected(win, status_cb=status_cb)
                if msg_p:
                    return ok_p, f"Verified Chrome opened, {msg_p}", "chrome"
        return (True, f"Verified {app} opened", hint) if win else (True, f"Launched {app}", hint)

    if "search" in lower:
        q = _clean_search_query(step)
        is_yt = "youtube" in lower
        ok, msg = search_in_chrome_verified(q, youtube=is_yt, status_cb=status_cb)
        return ok, msg, "chrome"

    if lower.startswith("type ") or lower.startswith("paste "):
        payload = step.split(" ", 1)[1] if " " in step else ""
        cx, cy = pyautogui.position()
        if CURSOR_OVERLAY:
            CURSOR_OVERLAY.move_and_click(cx, cy)
        pyautogui.write(payload, interval=0.02)
        pyautogui.press("enter")
        return True, f"Typed {payload}", last_app

    if "scroll down" in lower:
        pyautogui.scroll(-500)
        return True, "Scrolled down", last_app
    if "scroll up" in lower:
        pyautogui.scroll(500)
        return True, "Scrolled up", last_app

    return True, f"Executed: {step}", last_app


def execute_pc_command(cmd: str, cfg: dict | None = None, status_cb=None) -> str:
    steps = _split_steps(cmd)
    if not steps:
        return "Empty command"

    last_app = ""
    results = []
    for idx, step in enumerate(steps):
        if len(steps) > 1 and status_cb:
            status_cb(f"Step {idx + 1}/{len(steps)}", step[:28], False)
        ok, msg, last_app = _execute_single_step(step, last_app, cfg=cfg, status_cb=status_cb)
        results.append(msg)
        if not ok:
            return msg
        if idx < len(steps) - 1:
            time.sleep(0.9)
    return results[-1] if len(results) == 1 else " → ".join(results)


def record_speech_vad(fs: int = 16000, max_wait_s: float = 7.0, max_record_s: float = 12.0,
                      silence_s: float = 1.25, stop_flag=None, level_cb=None) -> sr.AudioData | None:
    """Adaptive VAD with live voice-level callback so waveform moves ONLY when you talk."""
    chunk_ms = 50
    chunk_samples = int(fs * chunk_ms / 1000)
    chunks: list[np.ndarray] = []
    ambient_rms: list[float] = []
    started = False
    start_time = time.time()
    last_voice_time = start_time
    threshold = 220.0

    with sd.InputStream(samplerate=fs, channels=1, dtype="int16", blocksize=chunk_samples) as stream:
        while True:
            if stop_flag and not stop_flag():
                if level_cb:
                    level_cb(0.0)
                return None
            data, _ = stream.read(chunk_samples)
            block = np.asarray(data[:, 0], dtype=np.int16)
            rms = float(np.sqrt(np.mean(block.astype(np.float32) ** 2)))
            now = time.time()

            if now - start_time < 0.25:
                ambient_rms.append(rms)
                chunks.append(block)
                if level_cb:
                    level_cb(0.0)
                continue
            elif len(ambient_rms) > 0 and not started:
                base_noise = float(np.median(ambient_rms))
                threshold = max(140.0, min(900.0, base_noise * 2.4 + 90.0))
                ambient_rms.clear()

            # Drive live waveform strictly from actual speech above noise floor
            if level_cb:
                norm_level = max(0.0, min(1.0, (rms - threshold * 0.65) / max(threshold * 2.2, 600.0)))
                level_cb(norm_level)

            if not started:
                chunks.append(block)
                if len(chunks) > 7:
                    chunks.pop(0)
                if rms >= threshold:
                    started = True
                    last_voice_time = now
                elif now - start_time >= max_wait_s:
                    break
            else:
                chunks.append(block)
                if rms >= threshold * 0.78:
                    last_voice_time = now
                if now - last_voice_time >= silence_s or now - start_time >= max_record_s:
                    break

    if level_cb:
        level_cb(0.0)
    if not started or not chunks:
        return None
    audio_np = np.concatenate(chunks).astype(np.float32)
    peak = float(np.max(np.abs(audio_np)))
    if peak < 150.0:
        return None
    if peak < 18000.0:
        gain = min(4.5, 20000.0 / peak)
        audio_np = np.clip(audio_np * gain, -32767.0, 32767.0)
    return sr.AudioData(audio_np.astype(np.int16).tobytes(), fs, 2)


class LiquidGlassDynamicIsland:
    """PC-only flush-top notch Dynamic Island: square with curved bottom corners & voice-reactive bars."""

    def __init__(self, api):
        self.api = api
        self.hwnd = None
        self.visible = True
        self.listening = False
        self.voice_level = 0.0
        self.status = "Pangoli Ready"
        self.sub = "Press Ctrl hotkey or click"
        self.accent_rgb = (255, 212, 0)
        self._bg_cache_accent = None
        self._bg_cache_img = None
        self.tick = 0
        self.w = 468
        self.h = 78
        self.screen_w = pyautogui.size().width
        self.x = max(0, (self.screen_w - self.w) // 2)
        self.y = 0  # Attached flush to the very top of the screen!
        try:
            self.font_bold = ImageFont.truetype("C:\\Windows\\Fonts\\segoeuib.ttf", 31)
            self.font_reg = ImageFont.truetype("C:\\Windows\\Fonts\\segoeui.ttf", 22)
        except Exception:
            self.font_bold = ImageFont.load_default()
            self.font_reg = ImageFont.load_default()

    def start(self):
        threading.Thread(target=self._run, daemon=True).start()

    def set_accent(self, hex_str: str):
        self.accent_rgb = hex_to_rgb(hex_str)

    def set_voice_level(self, level: float):
        self.voice_level = max(0.0, min(1.0, float(level)))

    def set_status(self, status: str, sub: str = "", listening: bool = False):
        self.status = status
        self.sub = sub or ("Speak naturally" if listening else "Pangoli Island")
        self.listening = listening
        if not listening:
            self.voice_level = 0.0

    def show(self):
        self.visible = True
        if self.hwnd:
            user32.ShowWindow(self.hwnd, 8)

    def hide(self):
        self.visible = False
        if self.hwnd:
            user32.ShowWindow(self.hwnd, 0)

    def toggle(self):
        self.hide() if self.visible else self.show()

    def _get_bg_layer(self, W: int, H: int) -> Image.Image:
        if self._bg_cache_img is not None and self._bg_cache_accent == self.accent_rgb:
            return self._bg_cache_img

        img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        pad_x = 12
        pad_b = 12
        rx = 46  # Square curved bottom corners (notch style, flat flush top)

        # Shadow (only sides & bottom since top touches screen edge)
        shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).rounded_rectangle(
            [pad_x, -rx, W - pad_x, H - pad_b + 5],
            radius=rx,
            fill=(0, 0, 0, 95),
        )
        img = Image.alpha_composite(img, shadow)

        # Translucent obsidian Liquid Glass body flush with y=0
        body = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(body).rounded_rectangle(
            [pad_x, -rx, W - pad_x, H - pad_b],
            radius=rx,
            fill=(16, 16, 14, 236),
        )
        img = Image.alpha_composite(img, body)

        # Masked inner glass sheen & soft accent glow behind waveform
        mask = Image.new("L", (W, H), 0)
        ImageDraw.Draw(mask).rounded_rectangle(
            [pad_x + 2, -rx, W - pad_x - 2, H - pad_b - 2],
            radius=rx - 2,
            fill=255,
        )
        sheen = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(sheen).rectangle([0, 0, W, H // 2 - 4], fill=(255, 255, 255, 18))
        sheen = sheen.filter(ImageFilter.GaussianBlur(10))

        glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(glow).ellipse([pad_x + 20, 8, pad_x + 124, H - pad_b - 6], fill=(*self.accent_rgb, 62))
        glow = glow.filter(ImageFilter.GaussianBlur(22))

        fx = Image.alpha_composite(sheen, glow)
        masked = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        masked.paste(fx, (0, 0), mask)
        img = Image.alpha_composite(img, masked)

        # Flush inset specular border (sides + rounded bottom corners, never protruding)
        border = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(border).rounded_rectangle(
            [pad_x + 2, -rx, W - pad_x - 2, H - pad_b - 2],
            radius=rx - 2,
            outline=(255, 255, 255, 130),
            width=3,
        )
        img = Image.alpha_composite(img, border)

        self._bg_cache_accent = self.accent_rgb
        self._bg_cache_img = img
        return img

    def _render_frame(self) -> Image.Image:
        S = 2
        W, H = self.w * S, self.h * S
        pad_x = 12
        pad_b = 12
        img = self._get_bg_layer(W, H)

        fg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(fg)
        cy = (H - pad_b) // 2

        # Waveform bars ONLY move when voice_level > 0.04 (real speech detected!)
        base_pattern = [0.55, 1.0, 0.72, 0.92, 0.48]
        bx = pad_x + 42
        for i, pat in enumerate(base_pattern):
            if self.listening and self.voice_level > 0.04:
                wave_mod = 0.75 + 0.25 * math.sin(self.tick * 0.9 + i * 1.4)
                amp = int(10 + 44 * self.voice_level * pat * wave_mod)
            else:
                amp = 8  # Flat idle dots when silent!
            d.rounded_rectangle([bx, cy - amp // 2, bx + 8, cy + amp // 2], radius=4, fill=(*self.accent_rgb, 255))
            bx += 15

        tx = pad_x + 132
        title = (self.status[:26] + "...") if len(self.status) > 29 else self.status
        sub = (self.sub[:34] + "...") if len(self.sub) > 37 else self.sub
        d.text((tx, 22), title, font=self.font_bold, fill=(255, 255, 255, 255))
        d.text((tx, 72), sub, font=self.font_reg, fill=(184, 184, 176, 255))

        cx_btn = W - pad_x - 50
        d.ellipse([cx_btn - 26, cy - 26, cx_btn + 26, cy + 26], fill=(255, 255, 255, 42))
        d.line([cx_btn - 9, cy - 9, cx_btn + 9, cy + 9], fill=(240, 240, 236, 235), width=4)
        d.line([cx_btn - 9, cy + 9, cx_btn + 9, cy - 9], fill=(240, 240, 236, 235), width=4)

        img = Image.alpha_composite(img, fg)
        return img.resize((self.w, self.h), Image.Resampling.LANCZOS)

    def _run(self):
        WM_LBUTTONDOWN = 0x0201
        WM_TIMER = 0x0113

        def wnd_proc(hwnd, msg, wp, lp):
            if msg == WM_LBUTTONDOWN:
                click_x = lp & 0xFFFF
                if click_x >= self.w - 60:
                    self.hide()
                elif click_x <= 72:
                    self.api.show_main()
                else:
                    self.api.listen_once()
                return 0
            if msg == WM_TIMER:
                if self.visible:
                    self.tick += 1
                    push_pil_to_layered_hwnd(hwnd, self._render_frame(), self.x, self.y)
                return 0
            return user32.DefWindowProcW(hwnd, msg, wp, lp)

        self._proc = WNDPROC(wnd_proc)
        cls_name = f"PangoliIslandCls_{random.randint(100,999)}"
        wc = WNDCLASSEXW()
        wc.cbSize = ctypes.sizeof(WNDCLASSEXW)
        wc.lpfnWndProc = self._proc
        wc.hInstance = kernel32.GetModuleHandleW(None)
        wc.lpszClassName = cls_name
        user32.RegisterClassExW(ctypes.byref(wc))

        self.hwnd = user32.CreateWindowExW(
            WS_EX_LAYERED | WS_EX_TOPMOST | WS_EX_TOOLWINDOW,
            cls_name, "Pangoli Island", WS_POPUP,
            self.x, self.y, self.w, self.h, None, None, wc.hInstance, None
        )
        push_pil_to_layered_hwnd(self.hwnd, self._render_frame(), self.x, self.y)
        user32.ShowWindow(self.hwnd, 8)
        user32.SetTimer(self.hwnd, 1, 70, None)

        msg = wintypes.MSG()
        while user32.GetMessageW(ctypes.byref(msg), None, 0, 0) > 0:
            user32.TranslateMessage(ctypes.byref(msg))
            user32.DispatchMessageW(ctypes.byref(msg))


class GlobalHotkeyManager:
    def __init__(self, callback):
        self.callback = callback
        self.thread_id = None
        self.hotkey_key = "SPACE"
        self.WM_APP_REBIND = 0x8001

    def _vk_from_name(self, name: str) -> int:
        clean = name.strip().upper()
        if clean == "SPACE":
            return 0x20
        if len(clean) == 1 and clean.isalnum():
            return ord(clean)
        return 0x20

    def start(self, initial_key: str):
        self.hotkey_key = initial_key
        threading.Thread(target=self._run, daemon=True).start()

    def rebind(self, new_key: str):
        self.hotkey_key = new_key.strip().upper() or "SPACE"
        if self.thread_id:
            user32.PostThreadMessageW(self.thread_id, self.WM_APP_REBIND, 0, 0)

    def _run(self):
        MOD_CONTROL = 0x0002
        MOD_NOREPEAT = 0x4000
        WM_HOTKEY = 0x0312
        self.thread_id = kernel32.GetCurrentThreadId()

        def bind():
            user32.UnregisterHotKey(None, 1)
            vk = self._vk_from_name(self.hotkey_key)
            return bool(user32.RegisterHotKey(None, 1, MOD_CONTROL | MOD_NOREPEAT, vk))

        bind()
        msg = wintypes.MSG()
        while user32.GetMessageW(ctypes.byref(msg), None, 0, 0) > 0:
            if msg.message == WM_HOTKEY:
                self.callback()
            elif msg.message == self.WM_APP_REBIND:
                bind()


class PangoliApi:
    def __init__(self):
        self.cfg = load_config()
        self.main_win = None
        self.island = LiquidGlassDynamicIsland(self)
        acc = next((a for a in ACCENTS if a["id"] == self.cfg.get("accentColorId")), ACCENTS[0])
        self.island.set_accent(acc["hex"])
        self.island_status = "Pangoli Ready"
        self.island_listening = False
        self._mic_active = False
        self.hotkey_mgr = GlobalHotkeyManager(self.listen_once)
        if CURSOR_OVERLAY:
            CURSOR_OVERLAY.set_enabled(bool(self.cfg.get("showCursor", True)))

    def _update_ui(self, text: str, sub: str = "", listening: bool = False):
        self.island_status = text
        self.island_listening = listening
        self.island.set_status(text, sub, listening)
        if self.main_win:
            try:
                safe = json.dumps(text)
                flag = str(listening).lower()
                self.main_win.evaluate_js(f"onVoiceStatus({safe}, {flag})")
            except Exception:
                pass

    def get_state(self):
        ip = CACHED_LAN_IP
        qr_uri = f"pangoli://link?ip={ip}&port={PC_PORT}&pin={self.cfg['pcPin']}"
        return {
            **self.cfg,
            "accents": ACCENTS,
            "openVoices": OPEN_VOICES,
            "elevenVoices": ELEVEN_VOICES,
            "providers": PROVIDERS,
            "pcIp": ip,
            "pcPort": PC_PORT,
            "qrDataUrl": make_qr_data_url(qr_uri),
            "memoryCount": len(load_memory()),
        }

    def set_accent_color(self, color_id):
        self.cfg["accentColorId"] = color_id
        save_config(self.cfg)
        acc = next((a for a in ACCENTS if a["id"] == color_id), ACCENTS[0])
        self.island.set_accent(acc["hex"])

    def set_show_cursor(self, enabled):
        self.cfg["showCursor"] = bool(enabled)
        save_config(self.cfg)
        if CURSOR_OVERLAY:
            CURSOR_OVERLAY.set_enabled(bool(enabled))

    def set_privacy_accepted(self, accepted):
        self.cfg["privacyAccepted"] = bool(accepted)
        save_config(self.cfg)

    def clear_memory(self):
        save_memory([])
        return 0

    def set_hotkey(self, key_name):
        clean = key_name.strip().upper()
        if not clean:
            clean = "SPACE"
        if clean != "SPACE":
            clean = clean[0]
            if not clean.isalnum():
                clean = "SPACE"
        self.cfg["hotkey"] = clean
        save_config(self.cfg)
        self.hotkey_mgr.rebind(clean)
        return {"hotkey": clean, "message": f"Bound Ctrl + {clean} to Dynamic Island listening"}

    def set_conversational(self, enabled):
        self.cfg["conversationalMode"] = bool(enabled)
        save_config(self.cfg)

    def set_voice_config(self, engine, open_voice, eleven_key, eleven_voice_id):
        self.cfg["voiceEngine"] = engine
        self.cfg["openVoice"] = open_voice
        self.cfg["elevenLabsKey"] = eleven_key
        self.cfg["elevenVoiceId"] = eleven_voice_id
        save_config(self.cfg)

    def save_ai(self, provider_id, base_url, model, api_key):
        if not _safe_api_url(base_url):
            return False
        self.cfg["providerId"] = provider_id
        self.cfg["baseUrl"] = base_url
        self.cfg["model"] = model
        self.cfg["apiKey"] = api_key
        save_config(self.cfg)
        return True

    def test_ai(self):
        base = self.cfg["baseUrl"].rstrip("/")
        if not _safe_api_url(base):
            return {"ok": False, "message": "Blocked insecure HTTP URL. Use HTTPS."}
        key = self.cfg["apiKey"]
        model = self.cfg["model"]
        try:
            headers = {"Content-Type": "application/json"}
            if key:
                headers["Authorization"] = f"Bearer {key}"
            req = urllib.request.Request(
                f"{base}/chat/completions",
                data=json.dumps({"model": model, "max_tokens": 12, "messages": [{"role": "user", "content": "OK"}]}).encode(),
                headers=headers,
            )
            with urllib.request.urlopen(req, timeout=12) as resp:
                return {"ok": True, "message": f"Connected to {model} ({resp.status})."}
        except urllib.error.HTTPError as e:
            return {"ok": False, "message": f"HTTP {e.code}: {e.read().decode(errors='ignore')[:120]}"}
        except Exception as e:
            return {"ok": False, "message": str(e)}

    def set_dark_mode(self, enabled):
        self.cfg["darkMode"] = bool(enabled)
        save_config(self.cfg)

    def show_main(self):
        if self.main_win:
            try:
                self.main_win.show()
                self.main_win.restore()
            except Exception:
                pass

    def toggle_island(self):
        self.island.toggle()

    def listen_once(self):
        if self._mic_active:
            self._mic_active = False
            self._update_ui("Pangoli Ready", "Press Ctrl hotkey or click", False)
            return {"ok": True, "message": "Stopped listening"}

        self.island.show()
        self._mic_active = True

        def _worker():
            try:
                if self.cfg.get("conversationalMode", True):
                    self._update_ui("Hey, I'm listening", "Conversational", True)
                    speak_pc(self.cfg, "Hey, I'm listening")

                while self._mic_active:
                    self._update_ui("Listening...", "Waveform moves when you talk", True)
                    try:
                        audio = record_speech_vad(
                            fs=16000,
                            max_wait_s=7.0,
                            max_record_s=12.0,
                            silence_s=1.25,
                            stop_flag=lambda: self._mic_active,
                            level_cb=self.island.set_voice_level,
                        )
                        if not self._mic_active:
                            break
                        if audio is None:
                            self._update_ui("No speech heard", "Click or press Ctrl hotkey", False)
                            break
                        self._update_ui("Understanding...", "Processing voice", False)
                        recognizer = sr.Recognizer()
                        spoken = recognizer.recognize_google(audio)
                        corrected = autocorrect(spoken)
                        if corrected.lower() in {"stop", "bye", "goodbye", "cancel", "nothing"}:
                            self._update_ui("Okay, talk soon!", "Standing by", False)
                            speak_pc(self.cfg, "Okay, talk soon!")
                            break
                        msg = execute_pc_command(corrected, cfg=self.cfg, status_cb=self._update_ui)
                        reply = f"{msg}. What next?" if self.cfg.get("conversationalMode", True) else msg
                        self._update_ui(reply, f"Heard: {corrected}", False)
                        speak_pc(self.cfg, reply)
                        if not self.cfg.get("conversationalMode", True):
                            break
                    except sr.UnknownValueError:
                        self._update_ui("Didn't catch that", "Tap island to retry", False)
                        break
                    except Exception as e:
                        self._update_ui("Mic error", str(e)[:45], False)
                        break
            finally:
                self.island.set_voice_level(0.0)
                self._mic_active = False

        threading.Thread(target=_worker, daemon=True).start()
        return {"ok": True, "message": "Listening..."}

    def run_pc_command(self, cmd):
        def _run():
            msg = execute_pc_command(cmd, cfg=self.cfg, status_cb=self._update_ui)
            self._update_ui(msg, "Command complete", False)
            speak_pc(self.cfg, msg)
        threading.Thread(target=_run, daemon=True).start()
        return {"ok": True, "message": f"Running: {cmd}"}

    def send_to_phone(self, host, pin, cmd):
        self.cfg["phoneHost"] = host
        self.cfg["phonePin"] = pin
        save_config(self.cfg)
        if not host or not pin or not cmd:
            return {"ok": False, "message": "Enter Phone IP, PIN, and command."}
        try:
            clean_host = host.strip().removeprefix("http://").removeprefix("https://").split(":")[0].strip()
            if not clean_host:
                return {"ok": False, "message": "Invalid Phone IP address."}
            req = urllib.request.Request(
                f"http://{clean_host}:{PHONE_PORT}/command",
                data=json.dumps({"command": cmd}).encode(),
                headers={"Content-Type": "application/json", "X-Pangoli-Pin": pin},
            )
            with urllib.request.urlopen(req, timeout=6):
                return {"ok": True, "message": f"Sent to phone ({clean_host})"}
        except Exception as e:
            return {"ok": False, "message": f"Phone unreachable: {e}"}


def _is_rate_limited(ip: str) -> bool:
    now = time.time()
    with _RATE_LOCK:
        hits = [t for t in _FAILED_ATTEMPTS.get(ip, []) if now - t < 60.0]
        _FAILED_ATTEMPTS[ip] = hits
        return len(hits) >= 5


def _record_failed_pin(ip: str):
    now = time.time()
    with _RATE_LOCK:
        hits = [t for t in _FAILED_ATTEMPTS.get(ip, []) if now - t < 60.0]
        hits.append(now)
        _FAILED_ATTEMPTS[ip] = hits


def start_remote_server(api: PangoliApi):
    class Handler(BaseHTTPRequestHandler):
        def _cors(self):
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Access-Control-Allow-Headers", "Content-Type, X-Pangoli-Pin")
            self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")

        def do_OPTIONS(self):
            self.send_response(204)
            self._cors()
            self.end_headers()

        def do_GET(self):
            if self.path == "/status":
                payload = json.dumps({
                    "status": api.island_status,
                    "listening": api.island_listening,
                }).encode()
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(payload)))
                self._cors()
                self.end_headers()
                self.wfile.write(payload)
                return
            self.send_response(404)
            self.end_headers()

        def do_POST(self):
            if self.path != "/command":
                self.send_response(404)
                self.end_headers()
                return
            client_ip = self.client_address[0]
            if _is_rate_limited(client_ip):
                self.send_response(429)
                self.end_headers()
                return
            pin = self.headers.get("X-Pangoli-Pin", "")
            if not hmac.compare_digest(pin.encode("utf-8"), str(api.cfg["pcPin"]).encode("utf-8")):
                _record_failed_pin(client_ip)
                self.send_response(403)
                self.end_headers()
                return
            try:
                raw_len = int(self.headers.get("Content-Length", "0"))
            except ValueError:
                self.send_response(400)
                self._cors()
                self.end_headers()
                return
            length = max(0, min(MAX_BODY_BYTES, raw_len))
            try:
                body = json.loads(self.rfile.read(length).decode("utf-8", errors="ignore") or "{}")
            except json.JSONDecodeError:
                self.send_response(400)
                self._cors()
                self.end_headers()
                return
            cmd = str(body.get("command", ""))[:500]
            msg = execute_pc_command(cmd, cfg=api.cfg, status_cb=api._update_ui)
            api._update_ui(msg, "Remote command", False)
            payload = json.dumps({"ok": True, "message": msg}).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(payload)))
            self._cors()
            self.end_headers()
            self.wfile.write(payload)

        def log_message(self, format, *args):
            pass

    ThreadingHTTPServer(("0.0.0.0", PC_PORT), Handler).serve_forever()


if __name__ == "__main__":
    base_dir = Path(getattr(sys, "_MEIPASS", Path(__file__).parent))
    CURSOR_OVERLAY = PixelCursorOverlay(base_dir)
    api = PangoliApi()
    threading.Thread(target=start_remote_server, args=(api,), daemon=True).start()
    api.island.start()
    api.hotkey_mgr.start(api.cfg.get("hotkey", "SPACE"))
    ui_path = (base_dir / "ui.html").resolve()

    api.main_win = webview.create_window(
        "Pangoli",
        ui_path.as_uri(),
        js_api=api,
        maximized=True,
        min_size=(880, 620),
    )
    webview.start()
