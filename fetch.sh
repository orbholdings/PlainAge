#!/bin/bash
set -euo pipefail
mkdir -p .deps
cd .deps
get(){
 if [ ! -f "$1" ]; then curl -fsSL "$2" -o "$1.partial"; mv "$1.partial" "$1"; fi
 echo "$3  $1" | sha256sum -c -
}
get tess.aar https://repo.maven.apache.org/maven2/com/rmtheis/tess-two/9.1.0/tess-two-9.1.0.aar 99f307367539699e3fddd09e0f27f24af14655c545b7b8ccea29277266c10ad8
get eng.traineddata https://raw.githubusercontent.com/tesseract-ocr/tessdata/3.04.00/eng.traineddata c0515c9f1e0c79e1069fcc05c2b2f6a6841fb5e1082d695db160333c1154f06d
