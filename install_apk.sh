#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APK_PATH="$SCRIPT_DIR/dist/antigravity-mobile-pro.apk"
TUNE_DEVICE=false
DEVICE="${ANDROID_SERIAL:-}"

while [ $# -gt 0 ]; do
    case "$1" in
        -s)
            DEVICE="${2:-}"
            shift 2
            ;;
        --tune-device)
            TUNE_DEVICE=true
            shift
            ;;
        *)
            echo "Uso: $0 [-s <adb-serial>] [--tune-device]" >&2
            exit 1
            ;;
    esac
done

if [ ! -f "$APK_PATH" ]; then
    echo "APK não encontrado em $APK_PATH. Execute ./build_apk.sh primeiro." >&2
    exit 1
fi

if [ -z "$DEVICE" ]; then
    DEVICE_COUNT=$(adb devices | awk 'NR>1 && $2=="device" {c++} END {print c+0}')
    if [ "$DEVICE_COUNT" -eq 0 ]; then
        echo "Nenhum dispositivo conectado via ADB." >&2
        exit 1
    elif [ "$DEVICE_COUNT" -gt 1 ]; then
        echo "Múltiplos dispositivos conectados. Informe -s <serial> ou ANDROID_SERIAL:" >&2
        adb devices -l >&2
        exit 1
    fi
    DEVICE=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
fi

echo "Dispositivo alvo: $DEVICE"
adb -s "$DEVICE" install -r "$APK_PATH"
adb -s "$DEVICE" shell dumpsys deviceidle whitelist +com.mateuscelestino.antigravitymobile
adb -s "$DEVICE" shell cmd appops set com.mateuscelestino.antigravitymobile RUN_IN_BACKGROUND allow
adb -s "$DEVICE" shell cmd appops set com.mateuscelestino.antigravitymobile RUN_ANY_IN_BACKGROUND allow
adb -s "$DEVICE" shell cmd appops set com.mateuscelestino.antigravitymobile POST_NOTIFICATION allow

if [ "$TUNE_DEVICE" = true ]; then
    adb -s "$DEVICE" shell settings put global wifi_power_save 0
    adb -s "$DEVICE" shell settings put global mobile_data_always_on 1
fi

adb -s "$DEVICE" shell am start -n com.mateuscelestino.antigravitymobile/.MainActivity
echo "Instalação concluída."
