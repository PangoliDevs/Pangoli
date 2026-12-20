from pathlib import Path
from PIL import Image, ImageDraw

# Unified Pangoli Emblem (exact same geometry as Android ic_pangoli_launcher.xml & PangoliIcons.PangoliScaleMark)
out = Path(__file__).parent / "pangoli.ico"
size = 512
img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
draw = ImageDraw.Draw(img)

# Obsidian black rounded squircle
draw.rounded_rectangle([16, 16, size - 16, size - 16], radius=120, fill=(11, 11, 11, 255))
# Subtle light-reflection top-left rim
draw.rounded_rectangle([16, 16, size - 16, size - 16], radius=120, outline=(255, 255, 255, 65), width=6)

# Outer Pangoli Yellow ring
cx, cy = size // 2, size // 2
r_outer = 152
draw.ellipse([cx - r_outer, cy - r_outer, cx + r_outer, cy + r_outer], fill=(245, 196, 0, 255))

# Inner spiral cut (exact pangolin curl motif)
r_spiral = 96
draw.arc([cx - r_spiral, cy - r_spiral, cx + r_spiral, cy + r_spiral], start=25, end=305, fill=(11, 11, 11, 255), width=42)
r_mid = 54
draw.arc([cx - r_mid, cy - r_mid, cx + r_mid, cy + r_mid], start=190, end=70, fill=(11, 11, 11, 255), width=28)

# Crisp white center core
r_core = 26
draw.ellipse([cx - r_core, cy - r_core, cx + r_core, cy + r_core], fill=(255, 255, 255, 255))

# Downsample to crisp multi-size ICO
img_256 = img.resize((256, 256), Image.Resampling.LANCZOS)
img_256.save(out, format="ICO", sizes=[(256, 256), (128, 128), (64, 64), (32, 32), (16, 16)])

# Also export PNG for PC UI header & Android verification
img_256.save(Path(__file__).parent / "pangoli_logo.png", format="PNG")
print(f"Generated unified Pangoli logo at {out}")
