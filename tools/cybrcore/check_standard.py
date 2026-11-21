#!/usr/bin/env python3
"""CI checks for the cybrcore UI standard (v1.1), adapted to this Views app.

Fails on:
  - a raw colour hex (#RRGGBB, #AARRGGBB, 0xAARRGGBB) outside the generated tokens files, except
    the named exceptions below;
  - white text sources: @android:color/white, Color.WHITE, #FFFFFF outside icon source art;
  - fontFamily="monospace" (the data font is the bundled JetBrains Mono);
  - buttons that wrap or scroll sideways (HorizontalScrollView, flexbox/flow layouts);
  - shadow glows (setShadowLayer, shadowColor): glows are drawn strokes;
  - ellipsize on the shared Hud components (labels are never truncated);
  - palette sentinel colours (@color/grey_*, search_bg, palette_option) in the tokens-only Settings
    layouts, which are never repainted, so a sentinel would render as-is (grey or near-white).
The tokens copy is checked separately by tools/cybrcore/gen_tokens.py --check.

The Compose-only rules of the standard (indication = null, shadow(), FlowRow, TextOverflow) have
no equivalent here; the Views checks above cover the same ground.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MAIN = ROOT / "app/src/main"

GENERATED = {
    "app/src/main/java/com/oni3xe/cybrlauncher/cybrcore/Tokens.kt",
    "app/src/main/res/values/cybrcore_tokens.xml",
}

# Named exceptions: (path regex, line regex, reason)
EXCEPTIONS = [
    (r"res/drawable/ic_[a-z_]+\.xml$", r"#(FFFFFFFF|00000000)\b",
     "icon source art stays white and is tinted by a token at runtime"),
    (r"res/drawable/ic_launcher_(background|foreground)\.xml$", r".",
     "launcher icon art"),
    (r"res/values/colors\.xml$", r"<color name=",
     "Palette role sentinels: recognised and repainted, never rendered"),
    (r"java/com/oni3xe/cybrlauncher/Palette\.kt$", r"private (val|const val) (XML_[A-Z_]+|IMPORTANT) = 0x",
     "Palette role sentinels matching res/values/colors.xml"),
    (r"java/com/oni3xe/cybrlauncher/Palette\.kt$", r"XML_FG, Color\.WHITE -> ROLE_FG",
     "recognises the legacy white sentinel so it is repainted"),
    (r"java/com/oni3xe/cybrlauncher/(Wallpaper|SoundBarView|Palette)\.kt$", r"(and|or) 0xFF000000\.toInt\(\)|0xFF000000\.toInt\(\)\) or|c and 0xFF000000",
     "alpha bit mask, not a colour"),
    (r"java/com/oni3xe/cybrlauncher/SoundBarView\.kt$", r"blendARGB\(c, Color\.WHITE, 0\.12f\)",
     "sound bar tip highlight blended from the user's bar colour (a graphic, not text)"),
]

HEX = re.compile(r"(?<![\w&])#(?:[0-9A-Fa-f]{8}|[0-9A-Fa-f]{6})\b|\b0x[0-9A-Fa-f]{8}\b")
WHITE = re.compile(r"@android:color/white|\bColor\.WHITE\b|#(?:FF)?FFFFFF\b", re.I)
RULES = [
    (re.compile(r'fontFamily="monospace"'), "use @font/jetbrains_mono_regular (bundled data font)"),
    (re.compile(r"\bHorizontalScrollView\b|flexbox|FlowLayout"), "buttons never wrap or scroll sideways"),
    (re.compile(r"setShadowLayer|shadowColor"), "glows are drawn strokes, never shadows"),
]


# Layouts that are not repainted by Palette.applyTo (Settings, cybrcore 1.1): token colours only.
TOKENS_ONLY = [
    "app/src/main/res/layout/activity_settings.xml",
    "app/src/main/res/layout/item_hud_row.xml",
    "app/src/main/res/layout/activity_gestures.xml",
]
SENTINEL = re.compile(r"@color/(grey_\w+|search_bg|palette_option)\b")


def excepted(rel: str, line: str) -> bool:
    return any(re.search(p, rel) and re.search(l, line) for p, l, _ in EXCEPTIONS)


def main() -> int:
    problems = []
    files = [p for p in MAIN.rglob("*") if p.suffix in (".kt", ".xml") and p.is_file()]
    for path in sorted(files):
        rel = str(path.relative_to(ROOT))
        if rel in GENERATED:
            continue
        for n, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            code = line.split("//", 1)[0] if path.suffix == ".kt" and not line.strip().startswith("*") else line
            if path.suffix == ".kt" and line.strip().startswith(("*", "/*")):
                continue
            if path.suffix == ".xml" and line.strip().startswith("<!--"):
                continue
            if HEX.search(code) and not excepted(rel, line):
                problems.append(f"{rel}:{n}: raw colour hex outside tokens: {line.strip()}")
            elif WHITE.search(code) and not excepted(rel, line):
                problems.append(f"{rel}:{n}: white or near-white colour: {line.strip()}")
            for rx, why in RULES:
                if rx.search(code):
                    problems.append(f"{rel}:{n}: {why}: {line.strip()}")
    for path in (MAIN / "java/com/oni3xe/cybrlauncher/cybrcore").glob("Hud*.kt"):
        for n, line in enumerate(path.read_text().splitlines(), 1):
            if "ellipsize" in line and "= null" not in line:
                problems.append(f"{path.relative_to(ROOT)}:{n}: Hud labels are never truncated")
    for rel in TOKENS_ONLY:
        for n, line in enumerate((ROOT / rel).read_text(encoding="utf-8").splitlines(), 1):
            if SENTINEL.search(line):
                problems.append(f"{rel}:{n}: tokens-only layout uses a palette sentinel; use @color/cybr_*: {line.strip()}")
    if problems:
        print("cybrcore standard check failed:")
        print("\n".join("  " + p for p in problems))
        return 1
    print(f"cybrcore standard check passed ({len(files)} files)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
