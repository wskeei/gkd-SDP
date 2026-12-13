#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

MODE="fast"
DRY_RUN="false"
OFFLINE="false"
SMOKE="false"
SKIP_DIFF_CHECK="false"
DOCTOR="false"
GRADLEW_PASSTHROUGH="false"
declare -a GRADLEW_ARGS=()

usage() {
  cat <<'EOF'
Usage: bash scripts/verify-local.sh [OPTIONS]

Run local verification and builds without waiting on GitHub Actions during development.
Use fast mode while iterating, then run full mode once before pushing a PR.

Modes:
  --mode fast       (default) git diff --check + unit tests + GKD/Play debug builds with configuration cache
  --mode quality    CI quality parity: Python/shell contract tests, security floor audit, unit tests, lint
  --mode build      Build all 4 APK variants (gkd/play x debug/release)
  --mode full       Full pre-push gate: git diff --check + quality + build

Shorthand flags:
  --fast            Same as --mode fast
  --quality         Same as --mode quality
  --build           Same as --mode build
  --full            Same as --mode full
  --doctor          Print resolved local JDK 21 and Android SDK toolchain status and exit
  --offline         Pass --offline to Gradle invocations
  --smoke           Run API 35 release APK emulator smoke test after build/full mode
  --no-diff-check   Skip git diff --check
  --dry-run         Print resolved commands without executing them
  --gradlew ARGS... Run ./gradlew directly with auto-detected JDK 21 and Android SDK
  -h, --help        Show this help message
EOF
}

while (($# > 0)); do
  case "$1" in
    --mode)
      MODE="${2:?missing value for --mode}"
      shift 2
      ;;
    --fast)
      MODE="fast"
      shift
      ;;
    --quality)
      MODE="quality"
      shift
      ;;
    --build)
      MODE="build"
      shift
      ;;
    --full)
      MODE="full"
      shift
      ;;
    --doctor)
      DOCTOR="true"
      shift
      ;;
    --offline)
      OFFLINE="true"
      shift
      ;;
    --smoke)
      SMOKE="true"
      shift
      ;;
    --no-diff-check)
      SKIP_DIFF_CHECK="true"
      shift
      ;;
    --dry-run)
      DRY_RUN="true"
      shift
      ;;
    --gradlew)
      GRADLEW_PASSTHROUGH="true"
      shift
      GRADLEW_ARGS=("$@")
      break
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown argument: $1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

case "$MODE" in
  fast|quality|build|full) ;;
  *)
    echo "Invalid mode: $MODE (expected: fast, quality, build, full)" >&2
    exit 2
    ;;
esac

if [[ "$GRADLEW_PASSTHROUGH" == "true" && ${#GRADLEW_ARGS[@]} -eq 0 ]]; then
  echo "--gradlew requires at least one Gradle task or argument" >&2
  exit 2
fi

java_major_version() {
  local java_bin="$1"
  local version_line=""
  version_line="$("$java_bin" -version 2>&1 | head -n 1 || true)"
  if [[ "$version_line" =~ \"([0-9]+)(\.[0-9]+)? ]]; then
    local major="${BASH_REMATCH[1]}"
    if [[ "$major" == "1" && "$version_line" =~ \"1\.([0-9]+) ]]; then
      echo "${BASH_REMATCH[1]}"
    else
      echo "$major"
    fi
    return 0
  fi
  return 1
}

resolve_java_home() {
  local candidate=""
  local major=""

  if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    major="$(java_major_version "${JAVA_HOME}/bin/java" || true)"
    if [[ "$major" == "21" ]]; then
      echo "$JAVA_HOME"
      return 0
    fi
  fi

  if [[ -x /usr/libexec/java_home ]]; then
    candidate="$(/usr/libexec/java_home -v 21 2>/dev/null || true)"
    if [[ -n "$candidate" && -x "$candidate/bin/java" ]]; then
      echo "$candidate"
      return 0
    fi
  fi

  local -a candidates=(
    "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
    "/opt/homebrew/opt/openjdk@21"
    "/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
    "/usr/local/opt/openjdk@21"
    "/Library/Java/JavaVirtualMachines/zulu-21.jdk/Contents/Home"
    "/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home"
    "/usr/lib/jvm/java-21-openjdk-amd64"
    "/usr/lib/jvm/java-21-openjdk-arm64"
    "/usr/lib/jvm/temurin-21-jdk-amd64"
    "/usr/lib/jvm/zulu-21"
  )
  for candidate in "${candidates[@]}"; do
    if [[ -x "$candidate/bin/java" ]]; then
      echo "$candidate"
      return 0
    fi
  done

  if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    echo "$JAVA_HOME"
    return 0
  fi

  return 1
}

read_sdk_dir_from_local_properties() {
  local prop_file="$REPO_ROOT/local.properties"
  [[ -f "$prop_file" ]] || return 1
  local line=""
  line="$(grep -E '^[[:space:]]*sdk\.dir[[:space:]]*=' "$prop_file" | tail -n 1 || true)"
  [[ -n "$line" ]] || return 1
  local value="${line#*=}"
  value="${value#"${value%%[![:space:]]*}"}"
  value="${value%"${value##*[![:space:]]}"}"
  value="${value//\\:/:}"
  value="${value//\\\\/\\}"
  [[ -n "$value" ]] || return 1
  echo "$value"
}

resolve_android_sdk() {
  local candidate=""
  for candidate in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}"; do
    if [[ -n "$candidate" && -d "$candidate" ]]; then
      echo "$candidate"
      return 0
    fi
  done

  candidate="$(read_sdk_dir_from_local_properties || true)"
  if [[ -n "$candidate" && -d "$candidate" ]]; then
    echo "$candidate"
    return 0
  fi

  local -a candidates=(
    "${HOME}/Library/Android/sdk"
    "/opt/homebrew/share/android-commandlinetools"
    "/usr/local/share/android-commandlinetools"
    "${HOME}/Android/Sdk"
  )
  for candidate in "${candidates[@]}"; do
    if [[ -d "$candidate" ]]; then
      echo "$candidate"
      return 0
    fi
  done

  return 1
}

# A command preview needs neither the JVM nor an installed SDK. Doctor still probes both.
RESOLVED_JAVA_HOME=""
RESOLVED_ANDROID_SDK=""
if [[ "$DRY_RUN" != "true" || "$DOCTOR" == "true" ]]; then
  RESOLVED_JAVA_HOME="$(resolve_java_home || true)"
  RESOLVED_ANDROID_SDK="$(resolve_android_sdk || true)"
fi

if [[ -n "$RESOLVED_JAVA_HOME" ]]; then
  export JAVA_HOME="$RESOLVED_JAVA_HOME"
  export PATH="$JAVA_HOME/bin:$PATH"
fi

if [[ -n "$RESOLVED_ANDROID_SDK" ]]; then
  export ANDROID_HOME="$RESOLVED_ANDROID_SDK"
  export ANDROID_SDK_ROOT="$RESOLVED_ANDROID_SDK"
  if [[ -d "$ANDROID_HOME/platform-tools" ]]; then
    export PATH="$ANDROID_HOME/platform-tools:$PATH"
  fi
fi

print_doctor() {
  echo "REPO_ROOT=$REPO_ROOT"
  if [[ -n "$RESOLVED_JAVA_HOME" && -x "$RESOLVED_JAVA_HOME/bin/java" ]]; then
    local jver=""
    jver="$("$RESOLVED_JAVA_HOME/bin/java" -version 2>&1 | head -n 1 || true)"
    local jmajor=""
    jmajor="$(java_major_version "$RESOLVED_JAVA_HOME/bin/java" || echo unknown)"
    echo "JAVA_HOME=$RESOLVED_JAVA_HOME"
    echo "JAVA_MAJOR=$jmajor"
    echo "JAVA_VERSION=$jver"
  else
    echo "JAVA_HOME=MISSING"
  fi

  if [[ -n "$RESOLVED_ANDROID_SDK" ]]; then
    echo "ANDROID_HOME=$RESOLVED_ANDROID_SDK"
    if [[ -d "$RESOLVED_ANDROID_SDK/platforms/android-37.0" || -d "$RESOLVED_ANDROID_SDK/platforms/android-37" ]]; then
      echo "ANDROID_PLATFORM_37=PRESENT"
    else
      echo "ANDROID_PLATFORM_37=MISSING"
    fi
    if [[ -x "$RESOLVED_ANDROID_SDK/platform-tools/adb" ]]; then
      echo "ANDROID_ADB=PRESENT"
    else
      echo "ANDROID_ADB=MISSING"
    fi
    if [[ -x "$RESOLVED_ANDROID_SDK/cmdline-tools/latest/bin/avdmanager" && -x "$RESOLVED_ANDROID_SDK/emulator/emulator" ]]; then
      echo "ANDROID_EMULATOR_SMOKE=READY"
    else
      echo "ANDROID_EMULATOR_SMOKE=INCOMPLETE"
    fi
  else
    echo "ANDROID_HOME=MISSING"
  fi
}

if [[ "$DOCTOR" == "true" ]]; then
  print_doctor
  if [[ -z "$RESOLVED_JAVA_HOME" || -z "$RESOLVED_ANDROID_SDK" ]]; then
    exit 1
  fi
  exit 0
fi

require_local_toolchain() {
  if [[ "$DRY_RUN" == "true" ]]; then
    return 0
  fi
  if [[ -z "$RESOLVED_JAVA_HOME" || ! -x "$RESOLVED_JAVA_HOME/bin/java" ]]; then
    echo "Error: JDK 21 was not found. Set JAVA_HOME or install OpenJDK 21 (e.g. brew install openjdk@21)." >&2
    exit 1
  fi
  local jmajor=""
  jmajor="$(java_major_version "$RESOLVED_JAVA_HOME/bin/java" || echo unknown)"
  if [[ "$jmajor" != "21" ]]; then
    echo "Warning: Gradle in this repo expects JDK 21, but detected Java major version '$jmajor' at $RESOLVED_JAVA_HOME" >&2
  fi
  if [[ -z "$RESOLVED_ANDROID_SDK" ]]; then
    echo "Error: Android SDK was not found. Set ANDROID_HOME or configure sdk.dir in local.properties." >&2
    exit 1
  fi
}

run_cmd() {
  if [[ "$DRY_RUN" == "true" ]]; then
    printf '[dry-run]'
    printf ' %q' "$@"
    printf '\n'
    return 0
  fi
  printf '==> %s\n' "$*"
  "$@"
}

run_gradlew() {
  local -a cmd=(./gradlew)
  if [[ "$OFFLINE" == "true" ]]; then
    cmd+=(--offline)
  fi
  cmd+=("$@")
  run_cmd "${cmd[@]}"
}

run_diff_check() {
  if [[ "$SKIP_DIFF_CHECK" == "true" ]]; then
    return 0
  fi
  run_cmd git diff --check
}

run_fast() {
  run_diff_check
  run_gradlew --configuration-cache \
    :selector:jvmTest \
    :app:testGkdDebugUnitTest \
    :app:assembleGkdDebug \
    :app:assemblePlayDebug
}

run_quality() {
  run_cmd python3 -m unittest discover -s scripts/tests -p 'test_*.py' -v
  run_cmd bash scripts/test-verify-release-metadata.sh
  run_cmd bash scripts/test-generate-update-manifest.sh
  if [[ "$OFFLINE" == "true" ]]; then
    echo "Note: scripts/generate-security-dependency-report.sh runs Gradle without --offline."
  fi
  run_cmd bash scripts/generate-security-dependency-report.sh
  run_gradlew \
    :selector:jvmTest \
    :app:testGkdDebugUnitTest \
    :app:lintGkdDebug \
    :app:lintPlayDebug
  run_cmd python3 scripts/verify-security-dependency-report.py \
    --report build/reports/security-dependencies.txt
}

run_build() {
  run_gradlew \
    :app:assembleGkdDebug \
    :app:assemblePlayDebug \
    :app:assembleGkdRelease \
    :app:assemblePlayRelease
}

run_smoke() {
  if [[ "$SMOKE" != "true" ]]; then
    return 0
  fi
  run_cmd bash scripts/run-release-apk-smoke-emulator.sh \
    --api 35 \
    --apk app/build/outputs/apk/gkd/release/app-gkd-release.apk \
    --apk app/build/outputs/apk/play/release/app-play-release.apk
}

cd "$REPO_ROOT"

if [[ ! -x ./gradlew && "$DRY_RUN" != "true" ]]; then
  chmod +x ./gradlew
fi

require_local_toolchain

if [[ "$GRADLEW_PASSTHROUGH" == "true" ]]; then
  run_gradlew "${GRADLEW_ARGS[@]}"
  exit 0
fi

case "$MODE" in
  fast)
    run_fast
    ;;
  quality)
    run_quality
    ;;
  build)
    run_build
    run_smoke
    ;;
  full)
    run_diff_check
    run_quality
    run_build
    run_smoke
    ;;
esac
