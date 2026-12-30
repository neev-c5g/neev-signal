#!/usr/bin/env python3
"""Build and verify the NEEV signal apps and the car-only NEMESIS archive."""
import argparse
import configparser
import hashlib
import io
import os
from pathlib import Path
import re
import secrets
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent
TOOLS = ROOT.parent / ".tools"
SDK = Path(os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT") or
           os.getenv("SDK_ROOT") or TOOLS / "android-sdk").expanduser().resolve()
JDK = Path(os.getenv("JAVA_HOME") or TOOLS / "java-build/jdk-17.0.21+9/Contents/Home").expanduser().resolve()
# Both variables accept an installed directory name or an absolute directory path.
BIN = SDK / "build-tools" / (os.getenv("ANDROID_BUILD_TOOLS") or "36.0.0")
PLATFORM = os.getenv("ANDROID_PLATFORM") or (
    "android-37.0" if (SDK / "platforms/android-37.0").is_dir() else "android-37")
ANDROID = SDK / "platforms" / PLATFORM / "android.jar"
DIST = ROOT / "dist"
DEV_DIST = ROOT / "build/dev"
PROBE = ROOT.parent / "research/naver-aa-signal-20261229/phone-probe/NEEV-SignalProbe.apk"
CAR_ID = "kr.neev.signalcar"
ENV = dict(os.environ, JAVA_HOME=str(JDK),
           PATH=os.pathsep.join((str(JDK / "bin"), os.getenv("PATH", os.defpath))))


def executable(path):
    if os.name == "nt":
        return path.with_suffix(".bat" if path.name in ("apksigner", "d8") else ".exe")
    return path


def check_tools():
    for folder, names, setting in (
            (JDK / "bin", ("java", "javac", "keytool"), "JAVA_HOME"),
            (BIN, ("aapt", "aapt2", "d8", "apksigner", "zipalign"), "ANDROID_HOME and ANDROID_BUILD_TOOLS")):
        for name in names:
            path = executable(folder / name)
            if not path.is_file() or not os.access(path, os.X_OK):
                raise SystemExit(f"Missing executable {path}. Check {setting}.")
    if not ANDROID.is_file():
        raise SystemExit(f"Missing {ANDROID}. Check ANDROID_HOME and ANDROID_PLATFORM.")


def run(*args, capture=False):
    return subprocess.run([executable(args[0]), *args[1:]], check=True, env=ENV, text=True,
                          encoding="utf-8",
                          stdout=subprocess.PIPE if capture else None).stdout


def signing_files(target, dev):
    if dev:
        directory = ROOT / "build/keys" / target
        store = directory / "dev.p12"
        existing_apk = DEV_DIST / f"NEEV-Signal-{target.title()}.apk"
        if not directory.exists() and not existing_apk.exists():
            # Only the explicit development mode can create a new signing identity.
            directory.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
            with tempfile.TemporaryDirectory(dir=directory.parent, prefix=".signal-key-") as scratch:
                new = Path(scratch) / "signing"
                new.mkdir(mode=0o700)
                password = new / "password"
                with password.open("x", encoding="ascii") as stream:
                    password.chmod(0o600)
                    stream.write(secrets.token_hex(24) + "\n")
                run(JDK / "bin/keytool", "-genkeypair", "-storetype", "PKCS12",
                    "-keystore", new / store.name, "-storepass:file", password,
                    "-alias", f"dev-{target}", "-keyalg", "RSA", "-keysize", "3072",
                    "-validity", "10000", "-dname", f"CN=NEEV Signal Dev {target.title()}")
                (new / store.name).chmod(0o600)
                new.rename(directory)
    elif target == "phone":
        directory = TOOLS / "neev-signalprobe-1229"
        store = directory / "probe.p12"
    else:
        directory = TOOLS / "neev-signalcar-signing"
        store = directory / "car.p12"
    password = directory / "password"
    if not all(p.is_file() and p.stat().st_size for p in (store, password)):
        hint = "Restore the original development keys." if dev else "Use --dev for an independent build."
        raise SystemExit(f"{target} signing files missing in {directory}. {hint}")
    return store, password


def verify_signature(apk, require_v1=False):
    info = run(BIN / "apksigner", "verify", "--verbose", "--print-certs", apk, capture=True)
    if require_v1 and not re.search(r"Verified using v1 scheme .*: true", info):
        raise SystemExit("Car APK requires an Android 4.4-compatible v1 signature.")
    digest = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]+)", info)
    if len(digest) != 1:
        raise SystemExit("Expected a single signing certificate.")
    return digest[0]


def archive(files):
    data = io.BytesIO()
    with zipfile.ZipFile(data, "w") as z:
        for name, payload in sorted(files.items()):
            member = zipfile.ZipInfo(name, (2026, 12, 29, 0, 0, 0))
            member.external_attr = 0o644 << 16
            z.writestr(member, payload, compress_type=zipfile.ZIP_DEFLATED)
    result = data.getvalue()
    with zipfile.ZipFile(io.BytesIO(result)) as z:
        if {name: z.read(name) for name in z.namelist()} != files:
            raise SystemExit("NEMESIS archive verification failed.")
    return result


def nemesis(apk):
    meta = (ROOT / "car/NEMESIS.data").read_bytes()
    config = configparser.ConfigParser(interpolation=None)
    config.read_string(meta.decode("utf-8"))
    app = {"kind": "apk", "path": "app/" + apk.name, "package": CAR_ID,
           "component": f"{CAR_ID}/{CAR_ID}.MainActivity"}
    if (config.sections() != ["nemesis", "app.0"] or dict(config["app.0"]) != app or
            config["nemesis"]["id"] != CAR_ID or config["nemesis"]["type"] != "application" or
            config["nemesis"]["package-version"] != "0.3.0" or
            any("install" in key for key in config["nemesis"])):
        raise SystemExit("NEMESIS.data must specify only the standalone car application.")
    inner = archive({"NEMESIS.data": meta, app["path"]: apk.read_bytes()})
    path = f"packages/{CAR_ID}.zip"
    outer = f"[nemesis]\nversion=1.0\ntype=install\npath={path}\n".encode("utf-8")
    usb = apk.parent / "NEEV-Signal-NEMESIS-USB.zip"
    usb.write_bytes(archive({"NEMESIS.data": outer, path: inner}))
    return usb


def build(target, signing, dev):
    car = target == "car"
    pkg, minimum, sdk = (CAR_ID, "19", "19") if car else ("kr.neev.signalprobe", "34", "37")
    source = ROOT / target
    output_dir = DEV_DIST if dev else DIST
    output_dir.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output_dir) as tmp:
        work = Path(tmp)
        classes, dex, generated = (work / name for name in ("classes", "dex", "gen"))
        for directory in (classes, dex, generated):
            directory.mkdir()
        resources = work / "resources.zip"
        raw, aligned = work / "raw.apk", work / "aligned.apk"
        apk = work / f"NEEV-Signal-{target.title()}.apk"
        run(BIN / "aapt2", "compile", "--dir", source / "res", "-o", resources)
        run(BIN / "aapt2", "link", "-I", ANDROID, "--manifest", source / "AndroidManifest.xml",
            "-A", ROOT / "shared/assets", "--java", generated, "-o", raw, resources)
        sources = [p for d in (source / "src", ROOT / "shared/src", generated)
                   for p in sorted(d.rglob("*.java"))]
        run(JDK / "bin/javac", "-encoding", "UTF-8", "-Xlint:-options", "--release", "8",
            "-classpath", ANDROID, "-d", classes, *sources)
        run(BIN / "d8", "--release", "--min-api", minimum, "--lib", ANDROID, "--output", dex,
            *sorted(classes.rglob("*.class")))
        if not (classes / pkg.replace(".", "/") / "MainActivity.class").is_file():
            raise SystemExit(f"Missing {pkg}.MainActivity")
        with zipfile.ZipFile(raw, "a") as z:
            z.writestr(zipfile.ZipInfo("classes.dex", (2026, 12, 29, 0, 0, 0)),
                       (dex / "classes.dex").read_bytes(), compress_type=zipfile.ZIP_DEFLATED)
        run(BIN / "zipalign", "-f", "4", raw, aligned)
        store, password = signing
        run(BIN / "apksigner", "sign", "--ks", store, "--ks-pass", f"file:{password}",
            "--v1-signing-enabled", "true", "--v2-signing-enabled", "true",
            "--v4-signing-enabled", "false", "--out", apk, aligned)
        with zipfile.ZipFile(apk) as z:
            if z.read("assets/signal-art.png") != (ROOT / "shared/assets/signal-art.png").read_bytes():
                raise SystemExit("Signal artwork missing or damaged")
        digest = verify_signature(apk, require_v1=car)
        if not dev and not car and PROBE.exists() and verify_signature(PROBE) != digest:
            raise SystemExit("Phone certificate differs from the installed probe build.")
        run(BIN / "zipalign", "-c", "4", apk)
        info = run(BIN / "aapt", "dump", "badging", apk, capture=True)
        expected = [f"package: name='{pkg}'", f"sdkVersion:'{minimum}'",
                    f"targetSdkVersion:'{sdk}'", f"launchable-activity: name='{pkg}.MainActivity'"]
        expected.extend(["versionName='0.3.0'", "versionCode='5'", "application-label:'NEEV 신호등'"])
        if not car and not re.search(r"versionCode='(?:[2-9]|\d{2,})'", info):
            raise SystemExit("Phone versionCode must exceed the original probe's versionCode (1).")
        if any(field not in info for field in expected):
            raise SystemExit("Unexpected APK metadata. Expected " + ", ".join(expected))
        outputs = [apk, nemesis(apk)] if car else [apk]
        for output in outputs:
            sha = hashlib.sha256(output.read_bytes()).hexdigest()
            destination = output_dir / output.name
            output.replace(destination)
            print(f"{sha}  {destination.relative_to(ROOT).as_posix()}")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__,
        epilog="Set JAVA_HOME and ANDROID_HOME (or ANDROID_SDK_ROOT). "
               "Optional SDK overrides: ANDROID_BUILD_TOOLS=36.0.0 and ANDROID_PLATFORM=android-37.0.")
    cli.add_argument("target", nargs="?", choices=("phone", "car"))
    cli.add_argument("--dev", action="store_true",
                     help="Create or reuse private development keys in build/keys and write to build/dev. "
                          "These APKs cannot update an installation signed with a different key.")
    args = cli.parse_args()
    targets = [args.target] if args.target else ["phone", "car"]
    check_tools()
    # Fail before writing any package if a requested signing set is missing.
    keys = {name: signing_files(name, args.dev) for name in targets}
    for name in targets:
        build(name, keys[name], args.dev)
