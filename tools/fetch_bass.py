import pathlib, zipfile, urllib.request, shutil, tempfile, time
root=pathlib.Path("app/src/main")
sdk=root/"java/com/un4seen/bass"; sdk.mkdir(parents=True,exist_ok=True)
native=root/"jniLibs"; native.mkdir(parents=True,exist_ok=True)
packages={"bass":"bass24-android.zip","bassmix":"bassmix24-android.zip","bassflac":"bassflac24-android.zip"}
for name,archive in packages.items():
    try:
        path=pathlib.Path(tempfile.gettempdir())/archive
        for attempt in range(3):
            try:
                req=urllib.request.Request("https://www.un4seen.com/files/"+archive,headers={"User-Agent":"TarjaMP Android build"})
                with urllib.request.urlopen(req,timeout=30) as resp,open(path,"wb") as out: shutil.copyfileobj(resp,out)
                break
            except Exception:
                if attempt==2: raise
                time.sleep(2)
        with zipfile.ZipFile(path) as z:
            for info in z.infolist():
                p=pathlib.PurePosixPath(info.filename)
                if p.name in ("BASS.java","BASSmix.java") and not info.is_dir(): (sdk/p.name).write_bytes(z.read(info))
                if p.name==("lib"+name+".so"):
                    abi=next((x for x in p.parts if x in ("arm64-v8a","armeabi-v7a","x86","x86_64")),None)
                    if abi:
                        folder=native/abi; folder.mkdir(exist_ok=True)
                        (folder/p.name).write_bytes(z.read(info))
        print("Installed",name)
    except Exception as e: print("::warning::Cannot download "+name+": "+str(e))
if not ((sdk/"BASS.java").is_file() and (sdk/"BASSmix.java").is_file() and all((native/"arm64-v8a"/("lib"+x+".so")).is_file() for x in ("bass","bassmix"))):
    print("::warning::BASS SDK incomplete: build will use MediaPlayer fallback.")
else:
    print("BASS SDK ready for arm64")
