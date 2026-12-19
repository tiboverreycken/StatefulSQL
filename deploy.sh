#!/usr/bin/env bash
# Test, build, sign and publish the version in pom.xml to Maven Central.
# Usage: ./deploy.sh [--dry-run]     (--dry-run: do everything except publishing)
set -euo pipefail
cd "$(dirname "$0")"

fail() { echo "ERROR: $1" >&2; exit 1; }

DRY_RUN=false
case "${1:-}" in
    "") ;;
    --dry-run) DRY_RUN=true ;;
    *) fail "unknown option '$1', usage: ./deploy.sh [--dry-run]" ;;
esac

docker info >/dev/null 2>&1 || fail "Docker is not running, the tests need it"

read -r GROUP ARTIFACT VERSION < <(python3 - <<'PY'
import xml.etree.ElementTree as ET
root = ET.parse("pom.xml").getroot()
print(*(root.findtext("{http://maven.apache.org/POM/4.0.0}" + tag) for tag in ("groupId", "artifactId", "version")))
PY
)

if [ "$DRY_RUN" = false ]; then
    # A published version is permanent, so it must match what is on GitHub
    [ -z "$(git status --porcelain)" ] || fail "there are uncommitted changes, commit them first"
    git fetch --quiet
    [ "$(git rev-parse HEAD)" = "$(git rev-parse '@{upstream}')" ] || fail "this branch is not in sync with GitHub, push or pull first"

    URL="https://repo1.maven.org/maven2/${GROUP//.//}/$ARTIFACT/$VERSION/$ARTIFACT-$VERSION.pom"
    STATUS=$(curl -s -o /dev/null -w '%{http_code}' "$URL") || fail "can't reach Maven Central"
    case "$STATUS" in
        404) ;;
        200) fail "version $VERSION is already published, raise <version> in pom.xml" ;;
        *) fail "Maven Central answered with status $STATUS, try again later" ;;
    esac
fi

# Lets gpg ask for the passphrase in this terminal
GPG_TTY=$(tty) || true
export GPG_TTY

echo "Building $GROUP:$ARTIFACT:$VERSION"
mvn --no-transfer-progress -Prelease -DskipPublishing="$DRY_RUN" clean deploy

if [ "$DRY_RUN" = true ]; then
    echo "Dry run finished, nothing was published. The signed files are in target/"
else
    echo "Published $GROUP:$ARTIFACT:$VERSION"
fi
