# Build and test

Use Python 3.10+, JDK 17 (java, javac and keytool on PATH), Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME to the SDK root. The build uses platform tools directly. It does not require Gradle or Android Studio. The manifest requires Android 13 (API 33) and targets 36. Public method references compile against API 35. D8 uses API 33 as its minimum.

Run `python build.py` from the repository root. The script downloads the four Shizuku API 13.1.5 AARs from Maven Central and compile-only AndroidX annotations from Google Maven. It verifies pinned SHA-256 digests, runs the profile tests, builds the APK and verifies its signature. Output is in `build/`.

A local signing key and a random password file are created in `.private/` on the first build. Keep both private, restrict access to this directory and back them up securely for updates. Never commit or distribute them. Your local build has its own signing identity and cannot update an official release in place.

## Independent tests

Run from the root with a JDK on PATH.

```sh
javac -d build/tests app/src/main/java/io/github/lorans01/dndfix/Profile.java tests/ProfileTest.java
java -cp build/tests io.github.lorans01.dndfix.ProfileTest
```

ProfileTest checks both directions, the instruction and risk gates, compatibility, and mismatched profiles. Run `python tests/compatibility.py` to compile the actual PolicyService against JVM fixtures for the 2- and 3-argument setters. This tests old and new channel behavior, expiry and mismatch guards, schedule rollback and writes without a schedule. These tests do not execute Android Binder calls.

## Device checks

1. Confirm the firmware, owner user, policy and schedule match. Start Shizuku as shell. Confirm no write happens on app launch.
2. With DND off, check both buttons and independently verify the manual and scheduled policies. End in the intended state.
3. With DND active, refresh and check that write actions are unavailable. Test notification delivery using synthetic data.
4. Test refusal on incompatible configurations before expanding the write allowlist. Do not publish raw diagnostic dumps or signing secrets.

## Release verification

Compare the SHA-256 digest of the APK with SHA256SUMS.txt on the release. The v1.0.0 and v1.1.0 APK signing certificate SHA-256 is `e5e5c928d0646c1b42450a90ad8a517c82b422bbec237fc2138f0c3a8e10bb65`. Use `apksigner verify --print-certs` with the APK path to inspect the signer.
