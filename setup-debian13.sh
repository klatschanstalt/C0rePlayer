#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/Projects/C0rePlayer"
SDK_DIR="/opt/android-sdk"
CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

echo "=== [1/6] Pruefe Arbeitsverzeichnis ($PROJECT_DIR) ==="
if [ "$(pwd)" != "$PROJECT_DIR" ]; then
    echo "FEHLER: Bitte fuehre dieses Skript direkt in $PROJECT_DIR aus!"
    exit 1
fi

echo "=== [2/6] Pruefe OpenJDK 21 & Basis-Tools (ohne bestehende Dienste anzutasten) ==="
if ! command -v java >/dev/null 2>&1 || ! java -version 2>&1 | grep -q 'version "21'; then
    sudo apt-get update -qq
    sudo apt-get install -y --no-install-recommends openjdk-21-jdk-headless unzip curl git
else
    echo "OpenJDK 21 bereits installiert."
fi

echo "=== [3/6] Richte isoliertes Android SDK 35 unter $SDK_DIR ein ==="
if [ ! -d "$SDK_DIR/cmdline-tools/latest" ]; then
    sudo mkdir -p "$SDK_DIR/cmdline-tools"
    TMP_ZIP="/tmp/android-cmdline-tools-$$.zip"
    curl -fsSL "$CMDLINE_URL" -o "$TMP_ZIP"
    sudo unzip -q "$TMP_ZIP" -d "$SDK_DIR/cmdline-tools"
    sudo mv "$SDK_DIR/cmdline-tools/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
    rm -f "$TMP_ZIP"
    sudo chown -R "$(id -u):$(id -g)" "$SDK_DIR"
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
export ANDROID_USER_HOME="$PROJECT_DIR/.android-home"
export GRADLE_USER_HOME="$PROJECT_DIR/.gradle-local"
mkdir -p "$ANDROID_USER_HOME" "$GRADLE_USER_HOME"

yes | "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK_DIR" --licenses >/dev/null 2>&1 || true
"$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK_DIR"     "platform-tools"     "platforms;android-35"     "build-tools;35.0.0"

echo "sdk.dir=$SDK_DIR" > "$PROJECT_DIR/local.properties"

echo "=== [4/6] Generiere Gradle Wrapper (8.11.1) ==="
if [ ! -f "$PROJECT_DIR/gradlew" ]; then
    TMP_GRADLE="/tmp/gradle-bin-$$"
    mkdir -p "$TMP_GRADLE"
    curl -fsSL "https://services.gradle.org/distributions/gradle-8.11.1-bin.zip" -o "$TMP_GRADLE/gradle.zip"
    unzip -q "$TMP_GRADLE/gradle.zip" -d "$TMP_GRADLE"
    "$TMP_GRADLE/gradle-8.11.1/bin/gradle" wrapper --gradle-version 8.11.1 --no-daemon
    rm -rf "$TMP_GRADLE"
fi
chmod +x "$PROJECT_DIR/gradlew"

echo "=== [5/6] Initialisiere Git-Repository (Remote: klatschanstalt/C0rePlayer) ==="
if [ ! -d "$PROJECT_DIR/.git" ]; then
    git init -b main
    git remote add origin "https://github.com/klatschanstalt/C0rePlayer.git" || true
fi

echo "=== [6/6] Test-Build des isolierten Skeletons (:app-mobile:assembleDebug) ==="
./gradlew :app-mobile:assembleDebug --no-daemon

git add .
git commit -m "chore: initial isolated C0rePlayer mobile & tablet skeleton" || true

echo ""
echo "================================================================="
echo "FERTIG! Das Projekt in $PROJECT_DIR ist isoliert eingerichtet."
echo "Starte nun im Ordner $PROJECT_DIR eine frische Claude-Code-Session:"
echo "  cd $PROJECT_DIR && claude"
echo "================================================================="
