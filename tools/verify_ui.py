"""Install the signed APK and exercise the real app process. Save screenshots and logs."""
import pathlib
import re
import subprocess
import sys
import time
import tempfile
import wave
import math
import struct
import xml.etree.ElementTree as ET

OUT = pathlib.Path("ui-smoke")
OUT.mkdir(exist_ok=True)
PACKAGE = "com.tarjamp.music"

def adb(*args, binary=False):
    try:
        return subprocess.check_output(["adb", *args], stderr=subprocess.STDOUT, text=not binary, timeout=90 if args and args[0] in ("install", "push") else 30)
    except subprocess.TimeoutExpired as exc:
        print("ADB timeout: "+repr(args), flush=True)
        raise

def shot(name):
    print("Screenshot: "+name, flush=True)
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p", binary=True))

def check_cover(name, channel):
    # The fixture has red/green rings. Verify the artwork is in the top
    # square on screen, even if MediaSession has the correct artwork.
    frame=subprocess.check_output(["ffmpeg","-v","error","-i",str(OUT/(name+".png")),"-vf","scale=24:48","-pix_fmt","rgb24","-f","rawvideo","-"])
    def contrast(x,y):
        off=(y*24+x)*3
        return frame[off+channel]-frame[off+1-channel]
    for left,right in [(0,5),(9,15),(19,24)]:
        values=[contrast(x,y) for x in range(left,right) for y in range(3,16)]
        if sum(values)/len(values)<18:
            raise AssertionError("Cover missing or misplaced in "+name+" at "+str(left))
    print("Artwork visible across the top of "+name)

def dump(name):
    print("Hierarchy: "+name, flush=True)
    error = None
    traces = []
    # UiAutomator sometimes returns 0 even when it cannot acquire an idle window.
    # Check its actual output and the XML; never accept an empty hierarchy.
    path = "/data/local/tmp/tsunade-window.xml"
    for attempt in range(6):
        try:
            adb("shell", "rm", "-f", path)
            args = ["shell", "uiautomator", "dump"]
            if attempt % 2:
                args.append("--compressed")
            output = adb(*args, path)
            traces.append(f"{attempt+1}: {output.strip()}")
            if "ERROR" in output.upper():
                raise RuntimeError(output.strip())
            data = adb("shell", "cat", path)
            root = ET.fromstring(data)
            if not any(n.get("package")==PACKAGE for n in root.iter("node")):
                # The permission/immersive tutorial is a legitimate system window.
                if not any(n.get("package") in ("android","com.android.permissioncontroller","com.google.android.permissioncontroller") for n in root.iter("node")):
                    raise RuntimeError("No application or expected system nodes")
            if attempt:
                (OUT / (name+"-dump-retries.txt")).write_text("\n".join(traces), encoding="utf-8")
            break
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired, ET.ParseError, RuntimeError) as e:
            error = e
            traces.append(repr(e))
            time.sleep(1.2)
    else:
        (OUT / (name+"-dump-errors.txt")).write_text("\n".join(traces), encoding="utf-8")
        for label, args in [("window",("shell","dumpsys","window")),("activity",("shell","dumpsys","activity","activities")),("media",("shell","dumpsys","media_session")),("events",("logcat","-d","-b","events"))]:
            try:
                (OUT / (name+"-"+label+".txt")).write_text(adb(*args),encoding="utf-8")
            except Exception as diagnostic:
                print("Diagnostic capture failed:",repr(diagnostic))
        shot(name+"-dump-failed")
        raise AssertionError("UI hierarchy unavailable: "+name) from error
    (OUT / (name + ".xml")).write_text(data, encoding="utf-8")
    return root

def label_matches(node, label):
    for value in (node.get("text",""), node.get("content-desc","")):
        if value.strip() in (label, label+".wav", label+".mp3") or any(part.strip() in (label, label+".wav", label+".mp3") for part in re.split(r"\n|, ",value)):
            return True
    return False

def has_label(root, label):
    return any(label_matches(n, label) for n in root.iter("node"))

def wait_label(name, label, timeout=35):
    deadline = time.monotonic() + timeout
    while True:
        root = dump(name)
        if has_label(root, label):
            return root
        if dismiss_immersive(root):
            continue
        if time.monotonic() >= deadline:
            shot(name+"-missing")
            raise AssertionError("Missing expected label: "+label)
        time.sleep(1)

def find_setting(name,label):
    for attempt in range(7):
        root=dump(name+"-"+str(attempt))
        if has_label(root,label): return root
        width,height=map(int,re.findall(r"(\d+)x(\d+)",adb("shell","wm","size"))[-1])
        adb("shell","input","swipe",str(width//2),str(int(height*.79)),str(width//2),str(int(height*.35)),"350")
        time.sleep(.45)
    raise AssertionError("Setting not found: "+label)

def dismiss_immersive(root):
    for node in root.iter("node"):
        if node.get("package")=="android" and node.get("resource-id")=="android:id/ok" and any(n.get("resource-id")=="android:id/immersive_cling_title" for n in root.iter("node")):
            print("Acknowledging Android first-run fullscreen tutorial", flush=True)
            tap_label(root, node.get("text") or "Got it")
            return True
    return False

def seed_music():
    # Real MediaStore files: exercise a populated nested folder tree, not
    # only the empty-state screen. The short WAVs are generated for this test.
    fixture = [("AlbumA","TarjaSmokeA.mp3"),("AlbumA/Nested","TarjaSmokeNested.wav"),("AlbumB","TarjaSmokeB.mp3"),("AlbumB","TarjaSmokeZ.mp3")]
    with tempfile.TemporaryDirectory() as temp:
        for index, (folder, name) in enumerate(fixture):
            local = pathlib.Path(temp)/name
            source=local.with_suffix(".source.wav") if local.suffix==".mp3" else local
            with wave.open(str(source),"wb") as w:
                w.setnchannels(1)
                w.setsampwidth(2)
                w.setframerate(22050)
                tone = b"".join(struct.pack("<h",int(3500*math.sin(2*math.pi*(220+110*index)*i/22050))) for i in range(22050))
                w.writeframes(tone*90)
            if local.suffix==".mp3":
                art=pathlib.Path(temp)/(local.stem+".ppm")
                pixels=bytearray()
                for y in range(320):
                    for x in range(320):
                        radius=math.hypot(x-160,y-160)
                        ring=24 if int(radius/17)%2==0 else 0
                        if index==0:
                            pixels.extend((min(255,125+x//3+ring), 30+y//8, 36+y//6))
                        else:
                            pixels.extend((18+x//9, min(255,100+y//3+ring), 85+x//4))
                art.write_bytes(b"P6\n320 320\n255\n"+pixels)
                subprocess.run(["ffmpeg","-v","error","-y","-i",str(source),"-i",str(art),"-map","0:a:0","-map","1:v:0","-c:a","libmp3lame","-b:a","128k","-c:v","mjpeg","-q:v","3","-id3v2_version","3","-metadata","title="+local.stem,"-metadata","artist=Tarja Test Artist "+str(index),"-metadata","album=Shared Album","-metadata","lyrics=[00:00.00] Smoke line one\n[00:12.00] Smoke line two\n[00:38.00] Smoke line three","-disposition:v:0","attached_pic",str(local)],check=True,timeout=60)
            remote = "/storage/emulated/0/Music/TarjaSmoke/"+folder
            adb("shell","mkdir","-p",remote)
            adb("push",str(local),remote+"/"+name)
            adb("shell","am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file://"+remote+"/"+name)
    deadline=time.monotonic()+35
    while time.monotonic()<deadline:
        rows=adb("shell","content","query","--uri","content://media/external/audio/media","--projection","_display_name")
        primary=adb("shell","content","query","--uri","content://media/external_primary/audio/media","--projection","_display_name")
        if all(name in rows and name in primary for _,name in fixture):
            print("MediaStore fixture: four tracks in nested folders")
            return
        time.sleep(2)
    raise AssertionError("Fixture not indexed in MediaStore")

def dock_bounds(root):
    controls={}
    for n in root.iter("node"):
        label=n.get("content-desc")
        if n.get("package")==PACKAGE and label in ("Рекомендации","ЦУНАМИ","Настройки"):
            controls[label]=n.get("bounds")
    if len(controls)!=3:
        raise AssertionError("Missing dock controls: "+str(controls))
    return controls

def tap_label(root, label):
    print("Tap: "+label, flush=True)
    for node in root.iter("node"):
        if label_matches(node,label):
            bounds = [int(x) for x in re.findall(r"\d+", node.attrib["bounds"])]
            if len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                adb("shell", "input", "tap", str((bounds[0]+bounds[2])//2), str((bounds[1]+bounds[3])//2))
                time.sleep(1.5)
                return
    raise AssertionError("Missing navigation control: " + label)

def swipe_fraction(x1, y1, x2, y2, duration, name):
    size = adb("shell", "wm", "size")
    w,h = map(int,re.findall(r"(\d+)x(\d+)",size)[-1])
    p = subprocess.Popen(["adb","shell","input","swipe",str(int(x1*w)),str(int(y1*h)),str(int(x2*w)),str(int(y2*h)),str(duration)])
    time.sleep(duration/2000)
    shot(name+"-mid")
    if p.wait(timeout=10)!=0:
        raise AssertionError("Swipe command failed")
    time.sleep(1.5)
    alive()
    shot(name+"-end")

def wait_media(name, track, state, timeout=25, require_art=False):
    deadline=time.monotonic()+timeout
    while True:
        raw=adb("shell","dumpsys","media_session")
        (OUT/(name+"-media-session.txt")).write_text(raw,encoding="utf-8")
        matches=list(re.finditer(r"(?m)^\s*package="+re.escape(PACKAGE)+r"\s*$",raw))
        # Android versions differ in the package line formatting; use the session tag as a fallback.
        if not matches:
            matches=list(re.finditer(r"(?m)^\s*Tsuna\s+"+re.escape(PACKAGE),raw))
        for match in matches:
            section=raw[match.start():match.start()+9000]
            cut=re.search(r"(?m)^\s*package=(?!"+re.escape(PACKAGE)+r"\s*$)",section[match.end()-match.start():])
            if cut: section=section[:match.end()-match.start()+cut.start()]
            status=re.search(r"state=PlaybackState\s*\{state=(?:[A-Z_]+\()?([0-9]+)\)?,\s*position=(-?\d+)",section)
            if status and int(status.group(1))==state and track in section:
                metadata=re.search(r"metadata: size=(\d+)",section)
                if not require_art or metadata and int(metadata.group(1))>=8:
                    return int(status.group(2))
        if time.monotonic()>deadline:
            shot(name+"-failed")
            raise AssertionError("MediaSession did not reach "+track+" state="+str(state))
        time.sleep(1)

def wait_audio_log(message, timeout=15):
    deadline=time.monotonic()+timeout
    while True:
        log=adb("logcat","-d","-s","TarjaAudio:I","*:S")
        (OUT/"audio-decoder-metrics.txt").write_text(log,encoding="utf-8")
        if message in log:
            return
        if time.monotonic()>=deadline:
            raise AssertionError("Missing BASS decoder checkpoint: "+message)
        time.sleep(1)

def alive():
    if not adb("shell", "pidof", PACKAGE).strip():
        raise AssertionError("Player process stopped")
    activities = adb("shell", "dumpsys", "activity", "activities")
    if PACKAGE not in activities:
        raise AssertionError("Player activity not found")

try:
    with tempfile.TemporaryDirectory() as classes:
        subprocess.run(["javac","-d",classes,"app/src/main/java/com/tarjamp/music/PreviewBuffer.java","tools/PreviewBufferTest.java"],check=True)
        subprocess.run(["java","-cp",classes,"com.tarjamp.music.PreviewBufferTest"],check=True)
    if len(sys.argv)>3 and sys.argv[2]=="--de11":
        previous=sys.argv[3]
        print("Upgrade check: install TsunaDE 1.0, save a named preset, then replace with 1.1")
        adb("shell","wm","size","720x1560")
        adb("shell","wm","density","280")
        assert "Success" in adb("install","-r","-g",previous)
        adb("shell","pm","grant",PACKAGE,"android.permission.READ_MEDIA_AUDIO")
        adb("shell","am","start","-W","-n",PACKAGE+"/.MainActivity")
        tap_label(wait_label("00-old-settings","Настройки"),"Настройки")
        tap_label(wait_label("00-old-hub","Настройки интерфейса"),"Настройки интерфейса")
        tap_label(wait_label("00-old-themes","DeTits Light"),"DeTits Light")
        tap_label(wait_label("00-old-profile","Сохранить пресет"),"Сохранить пресет")
        field=wait_label("00-old-preset-input","Название пресета")
        tap_label(field,"Название пресета")
        adb("shell","input","text","MigrationSmoke")
        tap_label(wait_label("00-old-save","Сохранить"),"Сохранить")
        tap_label(wait_label("00-old-presets","Мои пресеты"),"Мои пресеты")
        wait_label("00-old-preset-confirm","MigrationSmoke")
        shot("00-before-upgrade")
        adb("shell","am","force-stop",PACKAGE)
        assert "Success" in adb("install","-r","-g",sys.argv[1]),"Upgrade install failed"
        adb("shell","am","start","-W","-n",PACKAGE+"/.MainActivity")
        tap_label(wait_label("00-new-settings","Настройки"),"Настройки")
        tap_label(wait_label("00-new-quick","Все настройки"),"Все настройки")
        tap_label(wait_label("00-new-hub","Настройки интерфейса"),"Настройки интерфейса")
        tap_label(wait_label("00-new-themes","DeTits Light"),"DeTits Light")
        tap_label(wait_label("00-new-profile","Мои пресеты"),"Мои пресеты")
        wait_label("00-new-preset-confirm","MigrationSmoke")
        shot("00-after-upgrade")
        print("In-place signed upgrade preserved named preset")
        # Reset only the disposable emulator after the upgrade check; legacy smoke begins from clean state.
        adb("shell","am","force-stop",PACKAGE)
        adb("shell","pm","clear",PACKAGE)
    result = adb("install", "-r", "-g", sys.argv[1])
    print(result)
    if "Success" not in result:
        raise AssertionError("APK installation failed")
    adb("shell","pm","grant",PACKAGE,"android.permission.READ_MEDIA_AUDIO")
    adb("shell","am","force-stop",PACKAGE)
    adb("shell","wm","size","720x1560")
    adb("shell","wm","density","280")
    seed_music()
    adb("logcat", "-c")
    print(adb("shell", "am", "start", "-W", "-n", PACKAGE+"/.MainActivity"))
    time.sleep(3)
    alive()
    for attempt in range(5):
        start = dump("01-start")
        nodes = list(start.iter("node"))
        if any(n.get("package")==PACKAGE and (n.get("text")=="ЦУНАМИ" or n.get("content-desc")=="ЦУНАМИ") for n in nodes):
            break
        if dismiss_immersive(start):
            continue
        launcher_anr = any(n.get("package")=="android" and n.get("text")=="Pixel Launcher isn't responding" for n in nodes)
        if launcher_anr:
            shot("01-launcher-anr-"+str(attempt))
            print("Emulator Pixel Launcher ANR: dismissing unrelated system dialog")
            tap_label(start, "Close app")
            print(adb("shell", "am", "start", "-W", "-n", PACKAGE+"/.MainActivity"))
        elif any(n.get("package")==PACKAGE for n in nodes):
            time.sleep(2)
        else:
            print("Unexpected foreground packages:", sorted({n.get("package","") for n in nodes}))
            time.sleep(2)
        alive()
    shot("01-start")
    start = dump("01-start")
    start = wait_label("01-library-entry","Открыть медиатеку ниже")
    tap_label(start, "Открыть медиатеку ниже")
    alive()
    shot("02-library")
    library = wait_label("02-library","Папки")
    print("STARTUP VERIFIED: player launched and library opened", flush=True)
    expected_dock=dock_bounds(library)
    if has_label(library,"0 треков"):
        print("Initial library still loading; requesting indexed refresh")
    screen_width=int(re.findall(r"(\d+)x",adb("shell","wm","size"))[-1])
    def visible_tracks(tree):
        return [n for n in tree.iter("node") if n.get("text","").startswith("TarjaSmoke") and int(re.findall(r"\d+",n.get("bounds"))[0])<screen_width*.45]
    library=wait_label("02-ready","4 трека")
    initial=visible_tracks(library)
    if len(initial)!=3: raise AssertionError("Expected three visible songs per page")
    bounds=list(map(int,re.findall(r"\d+",initial[1].get("bounds"))))
    y=str((bounds[1]+bounds[3])//2)
    width=int(re.findall(r"(\d+)x",adb("shell","wm","size"))[-1])
    adb("shell","input","swipe",str(int(width*.88)),y,str(int(width*.06)),y,"960")
    time.sleep(2)
    library=dump("02-carousel")
    shot("02-carousel")
    if not visible_tracks(library) or visible_tracks(library)[0].get("text")==initial[0].get("text"):
        raise AssertionError("Horizontal swipe did not change tracks")
    tap_label(library, "Папки")
    alive()
    shot("02a-folders")
    # Default root on a fresh install is the full indexed catalog.
    for depth,label in enumerate(["storage","emulated","0","Music","TarjaSmoke","AlbumA","Nested"]):
        folders=wait_label("02a-folder-"+str(depth),label)
        if dock_bounds(folders)!=expected_dock: raise AssertionError("Dock geometry changed at "+label+": "+str(dock_bounds(folders)))
        if label=="Nested":
            def cover_width(key):
                row=next(n for n in folders.iter("node") if n.get("content-desc")==key)
                art=next(n for n in row if n.get("class")=="android.widget.ImageView")
                l,t,r,b=map(int,re.findall(r"[0-9]+",art.get("bounds")))
                return r-l
            if cover_width("Nested")<=cover_width("TarjaSmokeA"):
                raise AssertionError("Folder and track thumbnail sizes were not separated")
            shot("02a-mixed-sizes")
        tap_label(folders,label)
        alive()
    shot("02a-nested")
    wait_label("02a-nested","TarjaSmokeNested")
    swipe_fraction(.8,.48,.65,.48,900,"02a-folder-cancel")
    wait_label("02a-folder-cancel-state","TarjaSmokeNested")
    swipe_fraction(.8,.48,.16,.48,950,"02a-folder-commit")
    parent = wait_label("02a-folder-commit-state","Nested")
    tap_label(parent,"Nested")
    wait_label("02a-right-ready","TarjaSmokeNested")
    swipe_fraction(.2,.48,.84,.48,720,"02a-folder-right-commit")
    wait_label("02a-right-parent","Nested")
    for _ in range(7):
        adb("shell", "input", "keyevent", "4")
        time.sleep(.8)
        alive()
    library = wait_label("02b-library-return","Все треки")
    tap_label(library,"Артисты")
    artists=wait_label("02c-artists","Tarja Test Artist 0")
    trace=subprocess.Popen(["adb","logcat","-T","1","-v","threadtime"],stdout=(OUT/"artist-trace.txt").open("wb"),stderr=subprocess.STDOUT)
    tap_label(artists,"Tarja Test Artist 0")
    def tabs_top(tree):
        tab=next(n for n in tree.iter("node") if label_matches(n,"Новинки"))
        return int(re.findall(r"\d+",tab.get("bounds"))[1])
    profile=wait_label("02c-profile","Новинки")
    for label in ("Популярные треки","Альбомы","Папка","Слушать","Перемешать","Поиск в разделе","Об артисте"):
        if not has_label(profile,label): raise AssertionError("Artist profile missing "+label)
    opened=tabs_top(profile)
    if not screen_width*.85 <= opened <= screen_width*1.30:
        raise AssertionError("Artist image height differs from viewport width: "+str(opened))
    shot("02c-profile")
    # Image picker must be a live dialog, not a Compose view attached to an
    # ownerless platform window. Exercise reopening and provider cancellation.
    if not has_label(profile,"Фотографии артиста"):
        raise AssertionError("Artist image picker entry is missing")
    if has_label(profile,"Фотографии артиста"):
        for attempt in range(2):
            tap_label(wait_label("02c-photo-entry","Фотографии артиста"),"Фотографии артиста")
            tap_label(wait_label("02c-photo-menu","Найти и добавить фото"),"Найти и добавить фото")
            picker=wait_label("02c-photo-picker","Deezer")
            alive()
            tap_label(picker,"Deezer")
            tap_label(wait_label("02c-photo-openverse","Openverse"),"Openverse")
            time.sleep(.8)
            alive()
            adb("shell","input","keyevent","4")
            if has_label(dump("02c-photo-dismiss"),"Deezer"): adb("shell","input","keyevent","4")
            wait_label("02c-photo-reopen","Новинки")
        print("IMAGE PICKER VERIFIED: opened, switched providers and reopened",flush=True)
    # A slow partial drag must retain an intermediate position; a fast drag
    # then carries its remaining velocity through the header into the list.
    swipe_fraction(.5,.31,.5,.21,900,"02c-partial")
    partial=tabs_top(wait_label("02c-partial-end","Новинки"))
    if not opened*.42 < partial < opened-8:
        raise AssertionError("Slow drag did not preserve intermediate header position: "+str(partial))
    swipe_fraction(.5,.44,.5,.07,145,"02c-fling")
    closed=tabs_top(wait_label("02c-fling-end","Новинки"))
    if closed>=opened*.4: raise AssertionError("Fast swipe did not collapse header: "+str(closed))
    swipe_fraction(.5,.12,.5,.78,145,"02c-expand")
    restored=tabs_top(wait_label("02c-expand-end","Новинки"))
    if abs(restored-opened)>6:
        swipe_fraction(.5,.12,.5,.78,250,"02c-expand-again")
        restored=tabs_top(wait_label("02c-expand-again-end","Новинки"))
    if abs(restored-opened)>6: raise AssertionError("Artist did not restore original height: "+str(restored))
    adb("shell","input","keyevent","4")
    wait_label("02c-index","Tarja Test Artist 0")
    trace.terminate()
    trace.wait(timeout=10)
    adb("shell","input","keyevent","4")
    library=wait_label("02c-return","Все треки")
    tap_label(library, "Все треки")
    alive()
    shot("03-tracks")
    tracks=wait_label("03-tracks","Вид списка")
    tap_label(tracks,"Сортировка")
    tap_label(wait_label("03-sort","Название"),"Название")
    tap_label(wait_label("03-sorted","Вид списка"),"Вид списка")
    editor=wait_label("03-editor","Галерея")
    tap_label(editor,"Галерея")
    editor=wait_label("03-gallery-draft","Применить здесь")
    shot("03-gallery-draft")
    tap_label(editor,"Применить здесь")
    gallery=wait_label("03-gallery","TarjaSmokeA")
    shot("03-gallery")
    def artwork_x(root,name):
        node=next(n for n in root.iter("node") if label_matches(n,name))
        return int(re.findall(r"\d+",node.attrib["bounds"])[0])
    if artwork_x(gallery,"TarjaSmokeA")==artwork_x(gallery,"TarjaSmokeB"):
        raise AssertionError("Gallery did not place the first two tracks in distinct columns")
    swipe_fraction(.8,.48,.65,.48,900,"03a-cancel-swipe")
    swipe_fraction(.8,.48,.16,.48,950,"03b-commit-swipe")
    gestures = adb("logcat", "-d", "-s", "TarjaMotion:I", "*:S")
    if not re.search(r"gestureRelease fraction=.* commit=false", gestures) or not re.search(r"gestureRelease fraction=.* commit=true", gestures):
        raise AssertionError("Interactive cancel and commit not recorded")
    current = dump("04-back")
    tap_label(current, "Открыть плеер")
    alive()
    shot("05-player")
    player = dump("05-player")
    tap_label(player, "eq")
    alive()
    shot("06-equalizer")
    equalizer = dump("06-equalizer")
    if dock_bounds(equalizer)!=expected_dock: raise AssertionError("Dock geometry differs in equalizer: "+str(dock_bounds(equalizer)))
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.3)
    alive()
    player_after_eq = dump("06a-player-return")
    if not has_label(player_after_eq, "Обложка плеера"):
        raise AssertionError("Back from EQ did not return to the player")
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.3)
    alive()
    shot("07-return")
    returned = dump("07-return")
    if has_label(returned, "Обложка плеера") or has_label(returned, "BASS · параметры звука") or has_label(returned, "Графический EQ · Android") or not has_label(returned, "Все треки"):
        raise AssertionError("Back from player returned to EQ or stayed in player")
    tap_label(returned, "Настройки")
    alive()
    shot("08-settings-menu")
    tap_label(wait_label("08-quick-settings","Все настройки"),"Все настройки")
    settings=wait_label("08-settings-menu","Звук")
    tap_label(settings,"Плеер")
    tap_label(wait_label("08-player-root","Предпросмотр и компоновка"),"Предпросмотр и компоновка")
    studio=wait_label("08-appearance","Классический")
    tap_label(studio,"Классический")
    classic=wait_label("08-classic","Куб")
    for number,mode in enumerate(("Параллакс","Диафрагма","Стопка","Переворот","Веер","Изгиб","Зум","Сдвиг","Растворение","Куб")):
        node=next(n for n in classic.iter("node") if label_matches(n,mode))
        l,t,r,b=map(int,re.findall(r"[0-9]+",node.attrib["bounds"]))
        adb("shell","input","tap",str((l+r)//2),str((t+b)//2))
        time.sleep(.43)
        shot("08-motion-"+str(number))
        time.sleep(.56)
        alive()
    shot("08-appearance")
    tap_label(wait_label("08-preview","Применить"),"Применить")
    tap_label(wait_label("08-applied","Предпросмотр и компоновка"),"Предпросмотр и компоновка")
    saved=wait_label("08-reopened","Куб")
    for option in ("Классический","Куб"):
        if not any(label_matches(n,option) and n.get("selected")=="true" for n in saved.iter("node")):
            raise AssertionError("Lost appearance option "+option)
    tap_label(saved,"Отмена")
    adb("shell","input","keyevent","4")
    settings=wait_label("08-settings-return","Звук")
    tap_label(settings,"Звук")
    sound=wait_label("08-sound","Переходы между треками")
    tap_label(sound,"Переходы между треками")
    wait_label("08-fades","Автоматический кроссфейд")
    shot("08-fades")
    adb("shell","input","keyevent","4")
    time.sleep(.8)
    adb("shell","input","keyevent","4")
    hub=wait_label("08-settings-collapsed","Внешний вид")
    tap_label(hub,"Медиатека")
    height_panel=find_setting("08-heights","Высота шапки папок")
    shot("08-heights")
    adb("shell","input","keyevent","4")
    hub=wait_label("08-after-heights","Внешний вид")
    tap_label(hub,"Плеер")
    tap_label(wait_label("08-player-category","Обложка и отражение"),"Обложка и отражение")
    find_setting("08-player-settings","Размер на паузе")
    shot("08-player-settings")
    swipe_fraction(.18,.12,.29,.12,760,"08-settings-cancel")
    wait_label("08-after-cancel","Обложка и отражение")
    swipe_fraction(.12,.12,.91,.12,620,"08-settings-commit")
    wait_label("08-player-back","Предпросмотр и компоновка")
    adb("shell","input","keyevent","4")
    hub=wait_label("08-settings-back","Внешний вид")
    tap_label(hub,"ЦУНАМИ")
    wait_label("08-wave-settings","Степень случайности")
    shot("08-wave-settings")
    tap_label(wait_label("08-portal-choice","Редактор портала"),"Редактор портала")
    find_setting("08-portal-editor","Плотность световых потоков")
    shot("08-portal-editor")
    adb("shell","input","keyevent","4")
    time.sleep(.5)
    adb("shell","input","keyevent","4")
    wait_label("08-settings-home","Внешний вид")
    frames = adb("logcat", "-d", "-s", "TarjaMotion:I", "*:S")
    (OUT / "motion-frame-metrics.txt").write_text(frames, encoding="utf-8")
    enters=[int(n) for n in re.findall(r"libraryEnter frames=(\d+)",frames)]
    if len([n for n in enters if n>=2])<3:
        raise AssertionError("Folder animations did not render multiple frames: "+str(enters))
    if "libraryLive ready=true interactive=true" not in frames or "librarySurface committed=false interactive=true" not in frames or "librarySurface committed=true interactive=true" not in frames:
        raise AssertionError("Live folder preview / reverse / commit not exercised")
    if "librarySwipe begin direction=left" not in frames or "librarySwipe begin direction=right" not in frames:
        raise AssertionError("Both full-area back swipe directions must be exercised")
    if "libraryCover exclusive=false" in frames:
        raise AssertionError("Shared artwork had more than one visible owner")
    if "libraryShared active=true reverse=false" not in frames or "libraryShared active=true reverse=true" not in frames:
        raise AssertionError("Forward and reverse live library transitions were not exercised")
    if re.search(r"libraryLive ready=true[^\n]*title=true",frames):
        raise AssertionError("Folder header must not use a morphing row-font overlay")
    if "overBudget=" not in frames:
        raise AssertionError("Native motion timing not recorded")
    # Exercise actual local media transport in addition to the navigation-only assertions.
    adb("shell","input","keyevent","4")
    home=wait_label("09-playback-home","Все треки")
    tap_label(home,"Все треки")
    songs=wait_label("09-playback-library","TarjaSmokeA")
    tap_label(songs,"TarjaSmokeA")
    wait_media("10-play","TarjaSmokeA",3,require_art=True)
    playing_list=wait_label("10-playing-list","Открыть плеер")
    shot("10-highlight")
    tap_label(playing_list,"Открыть плеер")
    time.sleep(1)
    shot("10-playing-art-a")
    check_cover("10-playing-art-a",0)
    glass = adb("logcat","-d","-s","TarjaGlass:I","*:S")
    (OUT/"glass-renderer.txt").write_text(glass,encoding="utf-8")
    if "Shader unavailable" in glass:
        raise AssertionError("Native glass shader failed at runtime")
    print("Glass lens drawn on GPU" if "AGSL lens drawn" in glass else "GPU glass path not confirmed on this emulator")

    time.sleep(3)
    adb("shell","input","keyevent","127")
    position=wait_media("11-pause","TarjaSmokeA",2)
    time.sleep(.6)
    shot("11-paused-art")
    check_cover("11-paused-art",0)
    paused=wait_label("11-player-art","Обложка плеера")
    if not has_label(paused,"Папка") and not has_label(paused,"folder"): raise AssertionError("Missing folder shortcut")
    for key,choice,tag in [("Перемешивание","Альбомы случайно, треки по порядку","order"),("Режим воспроизведения","Текущая папка","scope")]:
        node=next(n for n in paused.iter("node") if label_matches(n,key))
        l,t,r,b=map(int,re.findall(r"[0-9]+",node.attrib["bounds"]))
        x,y=str((l+r)//2),str((t+b)//2)
        adb("shell","input","swipe",x,y,x,y,"1800")
        wait_label("11-"+tag,choice)
        shot("11-"+tag)
        adb("shell","input","keyevent","4")
        time.sleep(.6)
    # Real ID3 lyrics fixture: open, sync, check the compact dock and step selection.
    player=wait_label("11-lyric-entry","Текст")
    tap_label(player,"Текст")
    lyrics=wait_label("11-lyrics-fixture","Smoke line one")
    tap_label(lyrics,"more")
    tap_label(wait_label("11-lyrics-menu","Muse Lyrics Sync"),"Muse Lyrics Sync")
    editor=wait_label("11-lyrics-editor","Поставить таймкод →")
    for label in ("Сохранить LRC","Перемотка назад","Перемотка вперёд","Воспроизведение / пауза"):
        if not has_label(editor,label): raise AssertionError("Missing lyrics studio control: "+label)
    if has_label(editor,"ЦУНАМИ") or has_label(editor,"Открыть плеер"):
        raise AssertionError("Playback dock intrudes on lyrics sync editor")
    tap_label(editor,"Шаг перемотки: 1 секунд")
    step=wait_label("11-lyrics-step-three","Шаг перемотки: 3 секунд")
    tap_label(step,"Шаг перемотки: 3 секунд")
    step=wait_label("11-lyrics-step-five","Шаг перемотки: 5 секунд")
    shot("11-lyrics-sync")
    tap_label(step,"Шаг перемотки: 5 секунд")
    adb("shell","input","keyevent","4")
    wait_label("11-lyrics-read","Smoke line one")
    adb("shell","input","keyevent","4")
    wait_label("11-lyrics-return","Обложка плеера")
    print("Lyrics studio controls, tempo step and hidden navigation passed",flush=True)
    # Regression: retained player must not record the mini-player Y coordinate.
    adb("shell","input","keyevent","4")
    library=wait_label("11b-return","Открыть плеер")
    mini=next(n for n in library.iter("node") if label_matches(n,"Открыть плеер"))
    left,top,right,bottom=map(int,re.findall(r"[0-9]+",mini.attrib["bounds"]))
    width,height=map(int,re.findall(r"(\d+)x(\d+)",adb("shell","wm","size"))[-1])
    mx=(left+right)/(2*width)
    swipe_fraction(mx,(top+bottom)/(2*height),mx,.13,650,"11c-expand")
    wait_label("11c-expanded","Обложка плеера")
    check_cover("11c-expand-end",0)
    swipe_fraction(.52,.21,.52,.30,850,"11d-cancel")
    wait_label("11d-restored","Обложка плеера")
    check_cover("11d-cancel-end",0)
    if position<100: raise AssertionError("Playback position did not advance before pause")
    adb("shell","input","keyevent","126")
    wait_media("12-resume","TarjaSmokeA",3)
    native_audio="BASS open delivered" in adb("logcat","-d","-s","TarjaAudio:I","*:S")
    if native_audio:
        wait_audio_log("next source prepared off UI thread")
    else:
        print("Native BASS decoder not confirmed on this emulator; MediaSession fallback tested only")
    adb("shell","input","keyevent","87")
    wait_media("13-next","TarjaSmokeB",3,require_art=True)
    if native_audio:
        wait_audio_log("manual crossfade reused prepared source")
    time.sleep(1)
    shot("13-playing-next")
    check_cover("13-playing-next",1)
    if native_audio:
        # Validate automatic crossfade while the original ordered queue still
        # owns playback. Tsunami below creates a different, randomized queue.
        wait_media("13g-ordered-current","TarjaSmokeB",3)
        wait_audio_log("automatic crossfade started ms=",timeout=105)
        wait_media("13h-automatic","TarjaSmokeNested",3,timeout=18)
        adb("shell","input","keyevent","127")
    adb("shell","input","keyevent","4")
    wait_label("13-track-list","TarjaSmokeA")
    alive()
    # The portal is inactive even when another library queue is playing.
    adb("shell","input","keyevent","4")
    mix_nav=wait_label("13a-tsunami-nav","ЦУНАМИ")
    tap_label(mix_nav,"ЦУНАМИ")
    tsunami=wait_label("13b-tsunami","Воспроизвести ЦУНАМИ")
    def bounds_for(root, label):
        for node in root.iter("node"):
            if label_matches(node,label):
                b=tuple(map(int,re.findall(r"\d+",node.get("bounds",""))))
                if len(b)==4 and b[2]>b[0] and b[3]>b[1]: return b
        raise AssertionError("Missing Tsunami element: "+label)
    bounds_for(tsunami,"Воспроизвести ЦУНАМИ")
    bounds_for(tsunami,"Открыть плеер")
    bounds_for(tsunami,"Логотип ЦУНАМИ")
    if any(" / " in n.get("text","") and "Далее:" in n.get("text","") for n in tsunami.iter("node")):
        raise AssertionError("Queue displayed before portal activation")
    shot("13c-tsunami-full-width")
    tap_label(tsunami,"Воспроизвести ЦУНАМИ")
    wait_media("13d-tsunami-play","TarjaSmoke",3)
    time.sleep(1)
    active=wait_label("13d-portal-active","Пауза")
    shot("13d-portal-active")
    portal_log=adb("logcat","-d","-s","TsunaPortal:I","*:S")
    (OUT / "portal-renderer.txt").write_text(portal_log,encoding="utf-8")
    if "renderer=" not in portal_log:
        raise AssertionError("Neither portal renderer executed on the actual Tsunami screen")
    tap_label(active,"Пауза")
    wait_media("13d-tsunami-pause","TarjaSmoke",2)
    wait_label("13d-paused-portal","Воспроизвести ЦУНАМИ")
    shot("13d-paused-portal")
    alive()
    lower=wait_label("13d-library-link","Открыть медиатеку ниже")
    swipe_fraction(.5,.62,.5,.18,650,"13d-wave-scroll")
    if not has_label(dump("13d-wave-scroll-state"),"Папки"):
        lower=wait_label("13d-library-link-fallback","Открыть медиатеку ниже")
        tap_label(lower,"Открыть медиатеку ниже")
    lower=wait_label("13d-library-lower","Папки")
    shot("13d-library-lower")
    rec_nav=wait_label("13e-recommendations-nav","Рекомендации")
    tap_label(rec_nav,"Рекомендации")
    rec=wait_label("13f-discovery","Что послушать")
    bounds_for(rec,"Открыть плеер")
    rec=wait_label("13f-queues","4  ›")
    bounds_for(rec,"Для тебя")
    shot("13f-discovery")
    tap_label(rec,"4  ›")
    queue=wait_label("13f-queue","TarjaSmokeA")
    for title in ("TarjaSmokeA","TarjaSmokeB","TarjaSmokeNested","TarjaSmokeZ"):
        bounds_for(queue,title)
    shot("13f-queue")
    adb("shell","input","keyevent","4")
    tap_label(wait_label("13f-after-queue","Подписки"),"Подписки")
    subscriptions=wait_label("13f-followed","Последние релизы")
    shot("13f-followed")
    tap_label(subscriptions,"Онлайн")
    online=wait_label("13f-online","Источники музыки")
    shot("13f-online")
    tap_label(online,"Murglar")
    wait_label("13f-services","Подключить сервис")
    shot("13f-services")
    adb("shell","input","keyevent","4")
    online=wait_label("13f-online-return","Онлайн")
    tap_label(online,"Для тебя")
    wait_label("13f-local-return","4  ›")
    alive()
    print("Tsunami portrait pause and dedicated local discovery feed passed")
    wave_nav=wait_label("13g-stop-nav","ЦУНАМИ")
    tap_label(wave_nav,"ЦУНАМИ")
    stop=wait_label("13g-stop-visible","Остановить ЦУНАМИ и очистить очередь")
    tap_label(stop,"Остановить ЦУНАМИ и очистить очередь")
    wait_label("13g-stopped","Запустить волну")
    alive()
    shot("13g-stopped")
    # A cold launch with an already persisted catalog must not re-open the MediaStore cursor.
    adb("shell","am","force-stop",PACKAGE)
    adb("logcat","-c")
    print(adb("shell","am","start","-W","-n",PACKAGE+"/.MainActivity"))
    deadline=time.monotonic()+25
    while True:
        catalog=adb("logcat","-d","-s","TarjaCatalog:I","*:S")
        if "Restored cached catalog without scanning:" in catalog: break
        if time.monotonic()>=deadline: raise AssertionError("Cold start failed to restore saved catalog")
        time.sleep(1)
    time.sleep(5)
    catalog=adb("logcat","-d","-s","TarjaCatalog:I","*:S")
    (OUT/"catalog-restart.txt").write_text(catalog,encoding="utf-8")
    if "Audio cursor " in catalog or "Direct Music count=" in catalog:
        raise AssertionError("Unchanged catalog was scanned on cold launch")
    alive()
    wait_media("14-cached-restart-selection","TarjaSmoke",2)
    print("Cold launch recovered a paused track after stopping wave",flush=True)
    shot("14-cached-restart")
    print("Classic signed APK install, navigation and MediaSession playback checks passed")
    if len(sys.argv)>2 and sys.argv[2]=="--de11":
        # Fresh catalog and real playback above are unchanged; now check every profile and screenshot.
        themes = [family+" "+palette for family in ("DeBoobs","DeTits","DeGlass","DeAnalog","DeCinema","DeMinimal","DeSpectrum") for palette in ("Night","Light")]
        def scroll_label(name,label):
            for attempt in range(7):
                root=dump(name+"-"+str(attempt))
                if has_label(root,label): return root
                adb("shell","input","swipe","360","1190","360","440","450")
                time.sleep(.65)
            raise AssertionError("Profile not found: "+label)
        for i,theme in enumerate(themes):
            tag="15-theme-"+str(i)
            tap_label(wait_label(tag+"-settings","Настройки"),"Настройки")
            tap_label(wait_label(tag+"-quick","Все настройки"),"Все настройки")
            tap_label(wait_label(tag+"-hub","Настройки интерфейса"),"Настройки интерфейса")
            tap_label(scroll_label(tag+"-choose",theme),theme)
            wait_label(tag+"-profile",theme)
            shot(tag+"-profile")
            for _ in range(3):
                adb("shell","input","keyevent","4")
                time.sleep(.75)
            tap_label(wait_label(tag+"-mini","Открыть плеер"),"Открыть плеер")
            wait_label(tag+"-player","Обложка плеера")
            shot(tag+"-player")
            adb("shell","input","keyevent","4")
            time.sleep(.9)
            alive()
        print("All 14 player theme screens opened on emulator")


finally:
    try:
        log=adb("logcat", "-d", "-v", "threadtime")
        (OUT / "logcat.txt").write_text(log, encoding="utf-8")
        if "FATAL EXCEPTION" in log and "Process: "+PACKAGE in log:
            lines = log.splitlines()
            for i, line in enumerate(lines):
                if "FATAL EXCEPTION" in line and any("Process: "+PACKAGE in v for v in lines[i:i+5]):
                    print("\n".join(lines[i:i+45]))
            raise AssertionError("Fatal exception in application")
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
        pass
