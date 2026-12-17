#!/usr/bin/env bash
# Uso desde Linux con JDK 25: bash compilar.sh /ruta/al/servidor/libraries
set -euo pipefail
cd "$(dirname "$0")"
libs=${1:?Indicá la carpeta libraries de Paper 26.4}
test -d "$libs" || { echo "No existe la carpeta de dependencias"; exit 1; }
cp_path=""
api=""
while IFS= read -r -d '' jarpath; do
    case "${jarpath##*/}" in
        paper-api-26.4.build.70-alpha.jar) api=$jarpath ;;
        paper-api-*) continue ;;
    esac
    cp_path="${cp_path:+$cp_path:}$jarpath"
done < <(find "$libs" -name '*.jar' -print0)
if [[ -z "$api" ]]; then echo 'Se necesita paper-api-26.4.build.70-alpha.jar en libraries.'; exit 1; fi
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -proc:none -encoding UTF-8 --release 25 -classpath "$api:$cp_path" -d "$tmp" src/main/java/ar/santi/manhunt/*.java
cp src/main/resources/* LICENSE "$tmp/"
jar cf ManhuntGPT-1.0.1.jar -C "$tmp" .
echo "Compilación lista"
