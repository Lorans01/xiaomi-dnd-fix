"""Build the Android APK with the official SDK tools, without Gradle or remote plugins."""
import hashlib
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import tempfile
import urllib.request
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent
os.chdir(ROOT)
SDK = Path(os.environ["ANDROID_HOME"]).resolve()
TOOLS = SDK / "build-tools/35.0.0"
ANDROID = SDK / "platforms/android-35"
SRC = ROOT / "app/src/main"
OUT = ROOT / "build"
PRIVATE = ROOT / ".private"
ARTIFACTS = {
    "api": "4def9bde498ef8626614c2fc5db9af4749c86f16f6c33e3f5658d35e70bab59b",
    "provider": "b0f18cd9812464ec171c53cac93a819fe411718a3965c311f01eb4de265381b3",
    "shared": "4659642c9339be0a26e9c65bb8648f7ad6d8f4a465f557993ccbc78802381635",
    "aidl": "33fe7191cdd69fcb66d649264f3b0c47acb2f3d6343afc05b98dbbff6f221963",
}


def run(*cmd):
    subprocess.run([str(x) for x in cmd], check=True)


def tool(name):
    if os.name == "nt":
        name += ".bat" if name in ("apksigner", "d8") else ".exe"
    return TOOLS / name


def dependencies(tmp):
    jars = []
    for name, digest in ARTIFACTS.items():
        aar = OUT / (name + ".aar")
        if not aar.exists():
            url = f"https://repo.maven.apache.org/maven2/dev/rikka/shizuku/{name}/13.1.5/{name}-13.1.5.aar"
            with urllib.request.urlopen(url, timeout=60) as response:
                aar.write_bytes(response.read())
        if hashlib.sha256(aar.read_bytes()).hexdigest() != digest:
            raise RuntimeError(f"Digest mismatch for {aar}")
        jar = tmp / (name + ".jar")
        with ZipFile(aar) as z:
            jar.write_bytes(z.read("classes.jar"))
        jars.append(jar)
    return jars


def annotations(tmp):
    # Compile-time only. The AndroidX annotations are not included in the APK.
    path = OUT / "annotation.jar"
    if not path.exists():
        url = "https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar"
        with urllib.request.urlopen(url, timeout=60) as response:
            path.write_bytes(response.read())
    if hashlib.sha256(path.read_bytes()).hexdigest() != "97dc45afefe3a1e421da42b8b6e9f90491477c45fc6178203e3a5e8a05ee8553":
        raise RuntimeError("Annotation jar digest mismatch")
    return shutil.copyfile(path, tmp / "annotation.jar")


def build(tmp):
    classes = tmp / "classes"
    classes.mkdir()
    api = tmp / "android.jar"
    shutil.copyfile(ANDROID / "android.jar", api)
    jars = dependencies(tmp)
    package = Path("io/github/lorans01/dndfix")
    run("javac", "-encoding", "UTF-8", "-d", tmp, SRC/"java"/package/"Profile.java", "tests/ProfileTest.java")
    run("java", "-cp", tmp, "io.github.lorans01.dndfix.ProfileTest")
    aidl = SRC/"aidl"
    run(tool("aidl"), "-p"+str(ANDROID/"framework.aidl"), "-I"+str(aidl), "-o"+str(tmp),
        aidl/package/"IPolicy.aidl")
    run("javac", "-encoding", "UTF-8", "-source", "8", "-target", "8", "-Xlint:-options", "-cp", os.pathsep.join(map(str,[api,*jars,annotations(tmp)])),
        "-d", classes, *sorted((SRC/"java").rglob("*.java")), tmp/package/"IPolicy.java")
    run(tool("d8"), "--min-api", "33", "--lib", api, "--output", tmp,
        *sorted(classes.rglob("*.class")), *jars)
    run(tool("aapt2"), "compile", "--dir", SRC/"res", "-o", tmp/"res.zip")
    run(tool("aapt2"), "link", "-I", api, "--manifest", SRC/"AndroidManifest.xml",
        "-o", tmp/"base.apk", tmp/"res.zip")
    with ZipFile(tmp/"base.apk", "a") as z:
        z.write(tmp/"classes.dex","classes.dex")
        z.write("THIRD_PARTY_NOTICES.txt","assets/THIRD_PARTY_NOTICES.txt")
        z.write("LICENSE","assets/LICENSE")
    run(tool("zipalign"), "-f", "4", tmp/"base.apk", tmp/"aligned.apk")
    PRIVATE.mkdir(exist_ok=True,mode=0o700)
    key, password = PRIVATE/"signing.p12", PRIVATE/"password"
    if not key.exists() and not password.exists():
        password.write_text(secrets.token_hex(32), encoding="ascii")
        run("keytool", "-genkeypair", "-keystore", key, "-storepass:file", password,
            "-keyalg", "RSA", "-keysize", "3072", "-validity", "10000", "-alias", "release",
            "-dname", "CN=DND Fix")
    apk = OUT/"DND-Fix-1.1.0.apk"
    run(tool("apksigner"), "sign", "--ks", key, "--ks-pass", "file:"+str(password),
        "--out", apk, tmp/"aligned.apk")
    run(tool("apksigner"), "verify", "--print-certs", apk)
    checksum = hashlib.sha256(apk.read_bytes()).hexdigest()
    (OUT/"SHA256SUMS.txt").write_bytes(f"{checksum}  {apk.name}\n".encode("ascii"))
    print(checksum, apk.name)


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as work:
        build(Path(work))
