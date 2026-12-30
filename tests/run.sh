#!/bin/sh
set -eu

root=$(CDPATH= cd "$(dirname "$0")/.." && pwd)
if [ -n "${JAVA_HOME:-}" ]; then
    PATH="$JAVA_HOME/bin:$PATH"
fi
out=$(mktemp -d "${TMPDIR:-/tmp}/neev-wire.XXXXXXXX")
trap 'rm -rf "$out"' EXIT
case "$(javac -version 2>&1)" in
    "javac 1.8."*) set -- -source 8 -target 8 ;;
    *) set -- --release 8 ;;
esac
javac "$@" -encoding UTF-8 -d "$out" \
    "$root/shared/src/kr/neev/link/Peer.java" "$root/tests/PeerTest.java" \
    "$root/shared/src/kr/neev/link/Styles.java" "$root/tests/StylesTest.java" \
    "$root/shared/src/kr/neev/link/Wire.java" "$root/tests/WireTest.java" \
    "$root/phone/src/kr/neev/signalprobe/Panel.java" "$root/tests/PanelTest.java"
# Optionally replay the original local CSV pair in place of the public fixtures.
java -cp "$out" WireTest "${NEEV_SIGNAL_REPLAY_DIR:-$root/tests/fixtures}"
java -Djava.awt.headless=true -cp "$out" kr.neev.signalprobe.PanelTest "$root/docs"
java -cp "$out" PeerTest
java -Djava.awt.headless=true -cp "$out" StylesTest "$root/shared/assets/signal-art.png"
