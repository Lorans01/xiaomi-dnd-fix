# DND Fix for Xiaomi HyperOS

[**Download signed APK**](https://github.com/Lorans01/xiaomi-dnd-fix/releases/download/v1.0.0/DND-Fix-1.0.0.apk) · [Checksums and releases](https://github.com/Lorans01/xiaomi-dnd-fix/releases) · [Русский](../README.md)

DND Fix checks the built-in Do Not Disturb policy. HyperOS can allow all conversations even when ordinary messages are blocked. The app can change this exception and restore the measured original profile. It leaves the system tile and schedule in control.

**Write support in 1.0 is limited to Xiaomi 13 (fuxi), global OS3.0.307.0.WMCMIXM, Android 16, primary user.** Other Android 16+ builds are read-only if compatible. The app requires [Shizuku](https://shizuku.rikka.app/download/) 13+ running as ADB shell. No PC or root is required.

## Setup on the phone

1. Install the release APK and official Shizuku. Use trusted sources. Revoke installation permissions when done.
2. Connect to trusted Wi-Fi. Enable Developer options by tapping the OS version repeatedly in About phone. Enable Wireless debugging.
3. Choose Pairing in Shizuku. Allow its notifications, select pairing with a code under Wireless debugging and enter the code in the Shizuku notification. Start Shizuku. See the [official instructions](https://shizuku.rikka.app/guide/setup/).
4. Open DND Fix and grant Shizuku access. If ADB access is limited, Xiaomi may require the separate USB debugging (Security settings) toggle, even over Wi-Fi. This increases ADB privileges. Use temporarily with trusted devices, restart Shizuku after changing permissions and retry.
5. Turn DND off. Review the exceptions and tap **Fix policy**. Wait for **Policy fixed** and a matching schedule. Turn DND on using the system tile to test a message.
6. You can now stop Shizuku, revoke access and disable debugging and the additional security setting. Restart Shizuku when checking or restoring, including after a reboot.

## Effects and limits

The fix blocks conversations, events, reminders (including calendar alerts) and priority channel bypass during DND. Ordinary messages remain blocked. Starred contacts, repeat callers, alarms, media and the notification list stay allowed. Do not apply if you rely on any of the four exceptions. Critical alerts and apps playing audio as media or alarms can still make sound.

Turn DND off and tap **Restore original settings** to return to the measured Xiaomi 13 profile. This is not a universal factory default. Uninstalling does not undo changes. Restore before uninstalling or updating the OS if required. Updates can reset the policy or prevent further writes.

Writing requires the exact tested profile or its fixed counterpart, plus one enabled matching system schedule. Different configurations and active DND are read-only. If verification fails, check again. Android service writes are not transactional.

Both buttons and the active-DND guard were tested with Shizuku 13.6.0 over USB on the device above. The initial investigation also tested five synthetic notification categories, the HyperOS tile and a simulated schedule condition. Actual calls, alarm and media playback, the overnight clock transition, reboot, OTA and wireless setup were not tested. The app checks policy, not physical output.

Shizuku grants broad shell access. Only authorize trusted builds. DND Fix uses internal Android notification policy APIs. It does not collect notifications, contacts or logs. No internet permission, analytics, custom DND rules or persistent service.

[Build instructions](BUILD.md) · [MIT license](../LICENSE) · [Third-party notices](../THIRD_PARTY_NOTICES.txt) · [Technical report in Russian](RESEARCH.ru.md)

Independent project. No affiliation with Xiaomi or Shizuku.
