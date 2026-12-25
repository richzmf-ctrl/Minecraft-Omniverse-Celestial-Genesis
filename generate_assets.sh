#!/bin/sh
# Rebuilds every generated asset. Needs Python 3 with numpy, scipy, Pillow and cairocffi, plus ffmpeg and a JDK.
set -e
cd "$(dirname "$0")/tools/asset-generator"
python3 effects.py lang
python3 vanilla_pack.py
python3 content.py
python3 effects.py
cd ../..
mkdir -p build/preview
javac -d build/preview src/main/java/com/zmftech/realitycraft/core/*.java tools/preview/*.java
java -cp build/preview TreeIcons src/main/resources/assets/realitycraft/textures
python3 tools/coverage_report.py
