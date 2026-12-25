#!/usr/bin/env bash
# Install host prerequisites for building Hearth Android APKs on Linux:
# JDK 17, Android SDK command-line tools, platform android-37.1, build-tools 36.0.0.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
ANDROID_SDK_ROOT="$ANDROID_HOME"
export ANDROID_HOME ANDROID_SDK_ROOT

log() { printf '==> %s\n' "$*"; }
fail() { printf 'error: %s\n' "$*" >&2; exit 1; }

run_root() {
  if [[ "$EUID" -eq 0 ]]; then
    "$@"
  elif command -v sudo >/dev/null 2>&1; then
    sudo "$@"
  else
    fail "need root privileges to run: $*"
  fi
}

install_packages() {
  if command -v apt-get >/dev/null 2>&1; then
    run_root apt-get update
    run_root apt-get install -y "$@"
  elif command -v dnf >/dev/null 2>&1; then
    run_root dnf install -y "$@"
  elif command -v pacman >/dev/null 2>&1; then
    run_root pacman -Sy --needed --noconfirm "$@"
  else
    fail "unsupported package manager; install manually: $*"
  fi
}

[[ "$(uname -s)" == "Linux" ]] || fail "this script supports Linux only"

# --- JDK 17 ---------------------------------------------------------------
java_major() {
  java -version 2>&1 | awk -F'"' '/version/ {print $2}' | awk -F. '{print ($1 == "1" ? $2 : $1)}'
}

if command -v java >/dev/null 2>&1 && [[ "$(java_major)" == "17" ]]; then
  log "JDK 17 already installed"
else
  log "Installing JDK 17"
  if command -v apt-get >/dev/null 2>&1; then
    install_packages openjdk-17-jdk-headless curl unzip
  elif command -v dnf >/dev/null 2>&1; then
    install_packages java-17-openjdk-devel curl unzip
  elif command -v pacman >/dev/null 2>&1; then
    install_packages jdk17-openjdk curl unzip
  else
    install_packages openjdk-17-jdk-headless curl unzip
  fi
fi

command -v curl >/dev/null 2>&1 || install_packages curl
command -v unzip >/dev/null 2>&1 || install_packages unzip

JAVA_BIN=""
for candidate in \
  "$(command -v java 2>/dev/null || true)" \
  /usr/lib/jvm/java-17-openjdk*/bin/java \
  /usr/lib/jvm/temurin-17*/bin/java; do
  if [[ -n "$candidate" && -x "$candidate" ]] \
    && [[ "$("$candidate" -version 2>&1 | awk -F'"' '/version/ {print $2}' | awk -F. '{print ($1 == "1" ? $2 : $1)}')" == "17" ]]; then
    JAVA_BIN="$candidate"
    break
  fi
done
[[ -n "$JAVA_BIN" ]] || fail "JDK 17 not found after installation"
JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$JAVA_BIN")")")"
export JAVA_HOME
log "Using JAVA_HOME=$JAVA_HOME"

# --- Android SDK command-line tools --------------------------------------
SDKMANAGER=""
for candidate in \
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
  "$(command -v sdkmanager 2>/dev/null || true)"; do
  if [[ -n "$candidate" && -x "$candidate" ]]; then
    SDKMANAGER="$candidate"
    break
  fi
done

if [[ -z "$SDKMANAGER" ]]; then
  log "Downloading Android SDK command-line tools"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  tmp_dir="$(mktemp -d)"
  trap 'rm -rf "$tmp_dir"' EXIT
  tools_url="$(curl -fsSL https://dl.google.com/android/repository/repository2-3.xml \
    | sed -n 's/.*<url>\(commandlinetools-linux-[0-9]*_latest\.zip\)<\/url>.*/\1/p' \
    | head -n 1)"
  [[ -n "$tools_url" ]] || fail "could not determine command-line tools download URL"
  curl -fL "https://dl.google.com/android/repository/$tools_url" -o "$tmp_dir/cmdline-tools.zip"
  unzip -q "$tmp_dir/cmdline-tools.zip" -d "$tmp_dir/unpacked"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmp_dir/unpacked/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
fi

# --- SDK packages and licenses -------------------------------------------
log "Accepting Android SDK licenses"
# Newer sdkmanager no longer needs --licenses; ignore "yes" closing early.
set +o pipefail
yes | "$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses >/dev/null
set -o pipefail

log "Installing Android SDK packages"
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" \
  "platform-tools" \
  "platforms;android-37.1" \
  "build-tools;36.0.0"

# Point Gradle at the SDK without requiring shell configuration.
if [[ ! -f "$ROOT_DIR/local.properties" ]]; then
  log "Writing $ROOT_DIR/local.properties"
  printf 'sdk.dir=%s\n' "$ANDROID_HOME" > "$ROOT_DIR/local.properties"
fi

cat <<EOF

Done. Before building (if not already in your shell profile):
  export JAVA_HOME="$JAVA_HOME"
  export ANDROID_HOME="$ANDROID_HOME"
  export PATH="\$JAVA_HOME/bin:\$ANDROID_HOME/platform-tools:\$PATH"

Build the APKs:
  cd "$ROOT_DIR" && ./gradlew assembleDebug
EOF
