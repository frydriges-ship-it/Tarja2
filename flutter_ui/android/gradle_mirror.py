"""Prefer a Maven Central mirror before plugin portal redirects, including Flutter's included Gradle build."""
import pathlib
import re
import sys
mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
for arg in sys.argv[1:]:
    root = pathlib.Path(arg)
    if not root.is_dir():
        raise SystemExit(f'Missing Gradle directory: {root}')
    for file in sorted(root.rglob('*')):
        if not file.is_file() or not (file.name.endswith('.gradle') or file.name.endswith('.gradle.kts')):
            continue
        if any(p in ('.gradle', 'build') for p in file.relative_to(root).parts):
            continue
        original = file.read_text()
        # Insert the mirror before the portal as well as replacing Maven Central.
        # Plugin marker artifacts unavailable on Central still resolve via the portal.
        declaration = 'maven { url = uri("' + mirror + '") }'
        updated = re.sub(r'\bmavenCentral\s*\(\s*\)', lambda _: declaration, original)
        updated = re.sub(r'\bgradlePluginPortal\s*\(\s*\)', lambda _: declaration + '; gradlePluginPortal()', updated)
        if updated != original:
            file.write_text(updated)
            print('Maven mirror configured:', file)
