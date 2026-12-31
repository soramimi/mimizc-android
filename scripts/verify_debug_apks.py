"""Audit the debug APK set from make check. Run from the repository root."""
import hashlib
import json
from pathlib import Path
import struct
import subprocess
import tempfile
import zipfile

OUT = Path("app/build/outputs/apk/debug")
APP = "io.github.soramimi.mimizc.debug"
MACHINES = {"arm64-v8a": 183, "armeabi-v7a": 40, "x86": 3, "x86_64": 62}
LAYOUTS = Path("app/src/main/assets/layouts")


def audit(apk, abis):
    subprocess.run(["apksigner", "verify", apk], check=True)
    subprocess.run(["zipalign", "-c", "-P", "16", "4", apk], check=True)

    def dump(*args):
        return subprocess.check_output(["aapt2", "dump", *args], text=True)

    permissions = dump("permissions", apk)
    requested = [s for s in permissions.splitlines() if s.startswith("uses-permission")]
    assert requested == [f"uses-permission: name='{APP}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'"], requested
    manifest = dump("xmltree", apk, "--file", "AndroidManifest.xml")
    assert "android.permission.INTERNET" not in manifest
    service = next(block for block in manifest.split("E: service ")[1:] if "ZinnaImeService" in block)
    for token in ("android.permission.BIND_INPUT_METHOD", "android.view.InputMethod", "android.view.im"):
        assert token in service, token
    method = dump("xmltree", apk, "--file", "res/xml/method.xml")
    assert '"ja_JP"' in method and '"keyboard"' in method
    badging = dump("badging", apk)
    assert f"package: name='{APP}'" in badging
    assert "minSdkVersion:'24'" in badging and "targetSdkVersion:'35'" in badging
    with zipfile.ZipFile(apk) as z:
        assert z.testzip() is None
        names = z.namelist()
        bundled = {n for n in names if n.startswith("assets/layouts/")}
        assert bundled == {"assets/layouts/" + p.name for p in LAYOUTS.glob("*.json")}
        for name in bundled:
            assert z.read(name) == (Path("app/src/main") / name).read_bytes()
        data = z.read("assets/mozc.data")
        assert data and data == Path("mozc/src/main/assets/mozc.data").read_bytes()
        libs = [n for n in names if n.endswith(".so")]
        assert {n.split("/")[1] for n in libs if n.endswith("/libmozc.so")} == abis
        for name in libs:
            _, abi, lib = name.split("/")
            binary = z.read(name)
            assert abi in abis and binary.startswith(b"\x7fELF")
            assert struct.unpack_from("<H", binary, 18)[0] == MACHINES[abi]
            with tempfile.NamedTemporaryFile() as f:
                f.write(binary)
                f.flush()
                headers = subprocess.check_output(["readelf", "-lW", f.name], text=True)
                loads = [line.split() for line in headers.splitlines() if line.strip().startswith("LOAD ")]
                assert loads and all(int(row[-1], 16) >= 16384 for row in loads), name
            if lib == "libmozc.so":
                assert binary == (Path("mozc/src/main/jniLibs") / abi / lib).read_bytes()
                assert b"Java_com_google_android_apps_inputmethod_libs_mozc_session_MozcJNI_initialize" in binary
        if len(abis) > 1:
            print("Native libraries:", libs)
            print("mozc.data:", len(data), hashlib.sha256(data).hexdigest())
            print("Notice files:", [n for n in names if any(
                token in n.lower() for token in ("license", "notice", "copying", "copyright")
            )])
    print(apk.name, apk.stat().st_size, hashlib.sha256(apk.read_bytes()).hexdigest())


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Run Python without -O to enable checks")
    metadata = json.loads((OUT / "output-metadata.json").read_text())
    assert metadata["applicationId"] == APP
    seen = set()
    for item in metadata["elements"]:
        abi = None if item["type"] == "UNIVERSAL" else item["filters"][0]["value"]
        assert abi not in seen
        seen.add(abi)
        audit(OUT / item["outputFile"], {abi} if abi else set(MACHINES))
    assert seen == set(MACHINES) | {None}
