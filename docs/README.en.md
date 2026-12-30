# DND Fix for Xiaomi HyperOS

**Minimum for DND Fix 1.1.0 — both HyperOS 1.0 and Android 13 (API 33).** Xiaomi, Redmi and POCO. Android 13–14 supports a partial fix. MIUI writes are unavailable.

**Install and start [Shizuku 13 or later](https://shizuku.rikka.app/download/) separately in ADB mode.** The 1.1.0 APK includes the client library only. Shizuku is required to inspect, fix or restore the policy. Once configured, DND works independently.

[**Download signed APK**](https://github.com/Lorans01/xiaomi-dnd-fix/releases/download/v1.1.0/DND-Fix-1.1.0.apk) · [Checksums and releases](https://github.com/Lorans01/xiaomi-dnd-fix/releases) · [Русский](../README.md)

DND Fix checks the built-in Do Not Disturb policy. HyperOS can allow all conversations even when ordinary messages are blocked. The app can change this exception and restore the measured original profile. It leaves the system tile and schedule in control.

**Tested device** — Xiaomi 13 (fuxi), global OS3.0.307.0.WMCMIXM, Android 16. Version 1.1 allows experimental writes on compatible Xiaomi, Redmi and POCO HyperOS devices running Android 13 or later. Primary user only. [Shizuku](https://shizuku.rikka.app/download/) 13+ as ADB shell is required. No PC or root required.

- HyperOS 1–2 on Android 13–14 supports a **partial** fix. Priority channels may still bypass DND.
- On Android 15 (including HyperOS 2–3), priority channel blocking depends on the system implementation.
- HyperOS 3 on Android 16 and HyperOS 4 on Android 17 are candidates for the full fix. Newer releases have no upper version cutoff. The app checks system APIs, rules and profile before writing.
- Other builds have not been tested on hardware. You may miss calls or alarms, schedules may work differently, and rollback may fail. Note your settings before changing anything. [Compatibility research](COMPATIBILITY.md).

## Setup on the phone

1. Install the release APK and official Shizuku. Use trusted sources. Revoke installation permissions when done.
2. Connect to trusted Wi-Fi. Enable Developer options by tapping the OS version repeatedly in About phone. Enable USB debugging and Wireless debugging.
3. Choose Pairing in Shizuku. Allow its notifications, select pairing with a code under Wireless debugging and enter the code in the Shizuku notification. Start Shizuku. See the [official instructions](https://shizuku.rikka.app/guide/setup/).
4. Open DND Fix and grant Shizuku access. If ADB access is limited, Xiaomi may require the separate USB debugging (Security settings) toggle, even over Wi-Fi. This increases ADB privileges. Use temporarily with trusted devices, restart Shizuku after changing permissions and retry.
5. Turn DND off. Tap **Review fix**, read to the end, answer the question and confirm understanding. Untested builds require separate risk acceptance. Tap **Fix policy** and verify the status. Test messages, calls, an alarm and your schedule before relying on them.
6. You can now stop Shizuku, revoke access and disable debugging and the additional security setting. Restart Shizuku when checking or restoring, including after a reboot.

## Effects and limits

The fix blocks conversations, events, reminders (including calendar alerts) and, where supported, priority channel bypass during DND. Ordinary messages remain blocked. Starred contacts, repeat callers, alarms, media and the notification list stay allowed. Do not apply if you rely on any of the four exceptions. Critical alerts and apps playing audio as media or alarms can still make sound.

Turn DND off, tap **Review restore**, complete the instructions and tap **Restore original settings** to return to the measured Xiaomi 13 profile. This is not a universal factory default. Uninstalling does not undo changes. Restore before uninstalling or updating the OS if required. Updates can reset the policy or prevent further writes.

Writing requires a compatible measured profile or its fixed counterpart. No schedule is required. Independent or conflicting system rules, unrecognized profiles and active DND block writes. Recheck after 10 minutes or if settings change. If a schedule fails to follow the change, the app may attempt to restore the previous policy. Android writes are not transactional.

Both buttons and the active-DND guard were tested with Shizuku 13.6.0 over USB on the device above. The initial investigation also tested five synthetic notification categories, the HyperOS tile and a simulated schedule condition. Actual calls, alarm and media playback, the overnight clock transition, reboot, OTA and wireless setup were not tested. The app checks policy, not physical output.

Shizuku grants broad shell access. Only authorize trusted builds. DND Fix uses internal Android notification policy APIs. It does not collect notifications, contacts or logs. No internet permission, analytics, custom DND rules or persistent service.

[Build instructions](BUILD.md) · [MIT license](../LICENSE) · [Third-party notices](../THIRD_PARTY_NOTICES.txt) · [Technical report in Russian](RESEARCH.ru.md)

Independent project. No affiliation with Xiaomi or Shizuku.
