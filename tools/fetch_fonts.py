"""Bundle the exact upstream OFL releases pinned to the Google Fonts commit."""
import pathlib
import time
import urllib.error
import urllib.request
import urllib.parse
REF = "1179807583d55291a13604e30b6affd988d08bb4"
BASE = "https://raw.githubusercontent.com/google/fonts/" + REF + "/ofl/"
FONTS = {
    "manrope": "Manrope[wght].ttf",
    "inter": "Inter[opsz,wght].ttf",
    "montserrat": "Montserrat[wght].ttf",
    "notosans": "NotoSans[wdth,wght].ttf",
    "notoserif": "NotoSerif[wdth,wght].ttf",
    "rubik": "Rubik[wght].ttf",
    "oswald": "Oswald[wght].ttf",
    "robotomono": "RobotoMono[wght].ttf",
    "onest": "Onest[wght].ttf",
    "golostext": "GolosText[wght].ttf",
    "commissioner": "Commissioner[FLAR,VOLM,slnt,wght].ttf",
    "unbounded": "Unbounded[wght].ttf",
    "nunito": "Nunito[wght].ttf",
    "exo2": "Exo2[wght].ttf",
    "comfortaa": "Comfortaa[wght].ttf",
}
OUT = pathlib.Path("app/src/main/assets/fonts")
OUT.mkdir(parents=True, exist_ok=True)
def fetch(family, filename):
    url = BASE + family + "/" + urllib.parse.quote(filename, safe="")
    req = urllib.request.Request(url, headers={"User-Agent":"Tsuna build fonts"})
    for attempt in range(5):
        try:
            with urllib.request.urlopen(req, timeout=40) as res:
                data = res.read(20 * 1024 * 1024 + 1)
            if len(data) > 20 * 1024 * 1024: raise ValueError("Oversized font")
            return data
        except (urllib.error.URLError, TimeoutError, OSError) as exc:
            if isinstance(exc, urllib.error.HTTPError) and exc.code not in (408, 429, 500, 502, 503, 504): raise
            if attempt == 4: raise
            delay = 2 ** (attempt + 1)
            print(f"Retry {family}/{filename}: {exc}; waiting {delay}s", flush=True)
            time.sleep(delay)
for family, filename in FONTS.items():
    font_path = OUT / (family + ".ttf")
    license_path = OUT / (family + "-OFL.txt")
    if font_path.is_file() and license_path.is_file() and font_path.read_bytes()[:4] in (b"\x00\x01\x00\x00", b"OTTO") and b"SIL OPEN FONT LICENSE" in license_path.read_bytes():
        print("Cached", family)
        continue
    data = fetch(family, filename)
    if data[:4] not in (b"\x00\x01\x00\x00", b"OTTO"): raise ValueError("Invalid font " + family)
    license_text = fetch(family, "OFL.txt")
    if b"SIL OPEN FONT LICENSE" not in license_text: raise ValueError("Missing OFL license " + family)
    (OUT / (family + ".ttf")).write_bytes(data)
    (OUT / (family + "-OFL.txt")).write_bytes(license_text)
    print("Bundled", family, len(data))
