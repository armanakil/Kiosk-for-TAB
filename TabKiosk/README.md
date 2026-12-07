# Tab Kiosk

A free, open-source kiosk launcher for Android tablets, similar in purpose to SureLock.
It shows only the apps an admin selects, hides everything else, and keeps the admin
settings behind a PIN.

Requires Android 9 (API 28) or newer. No third-party libraries, no ads, no internet access.

## What it does

| Requirement | How it is done |
|---|---|
| Only specific apps allowed | Admin ticks apps in the admin screen. Only those appear on the home screen, and only those (plus the kiosk) are allowed in lock-task mode. |
| Admin settings locked by PIN | The gear icon (bottom right) asks for the PIN. First run asks you to create one. PIN is stored as a salted PBKDF2 hash. 5 wrong tries = 60 s lockout. |
| User cannot reach admin settings | `AdminActivity` is not exported, is only opened after the PIN, and closes itself when it leaves the screen. |
| Default launcher | Registered as HOME and pinned as the persistent preferred home app (Device Owner). No "choose launcher" popup. |
| Restarts after reboot | The system starts the default launcher at boot; `BootReceiver` also re-applies policies and brings the kiosk to the front. Lock-task mode restarts automatically. |
| No hotspot | `DISALLOW_CONFIG_TETHERING` is set, and the status bar / quick settings are disabled in lock-task mode, so there is no toggle to pull down. Admin can switch this restriction off in admin settings. |

Also enabled: no Recents, no power menu, no safe boot, no factory reset, no extra users, no lock screen.

## Important: Device Owner

Real lock-down needs the app to be the **Device Owner**. Without it the app still works as a
launcher and filters apps, but a user can pull down the status bar, and the hotspot block,
default-launcher pinning and lock-task mode are NOT enforced. A yellow banner is shown in that case.

## Build

1. Install Android Studio and open the `TabKiosk` folder.
2. Let Gradle sync (it downloads Gradle 8.7 and the Android plugin).
3. **Build > Build Bundle(s) / APK(s) > Build APK(s)**. The APK is `app/build/outputs/apk/debug/app-debug.apk`.

Change `applicationId` in `app/build.gradle.kts` (and the package name) if you want your own ID.

## Install as Device Owner (one time per tablet)

The tablet must have **no Google or other accounts** and be freshly set up (or factory reset).

1. On the tablet: skip account sign-in in the setup wizard. Enable Developer options, then USB debugging.
2. From a computer with `adb`:
   ```
   adb install app-debug.apk
   adb shell dpm set-device-owner com.example.tabkiosk/.KioskAdminReceiver
   ```
   You should see "Success: Device owner set".
3. Press Home on the tablet. Tab Kiosk starts. Create the admin PIN.
4. Tap the gear, enter the PIN, tick the allowed apps, **Save**.

If step 2 fails with "already several users / accounts", remove all accounts (or factory reset) and retry.

## Admin screen

- Change admin PIN
- Block hotspot / tethering (on by default)
- Allowed apps list
- Open Android settings: temporarily leaves lock-task mode so you can set up Wi-Fi etc. Press Home to return and the kiosk locks again.
- Remove kiosk mode: removes all restrictions and releases Device Owner.

## Forgot the PIN

With the tablet connected by USB and USB debugging on:
```
adb shell pm clear com.example.tabkiosk
```
This clears the PIN and the app list. Then set a new PIN. (If Device Owner was removed by this, redo step 2 above.)

## Notes and limits

- Apps you allow can still open other apps they link to only if those are also allowed; others are blocked by lock-task mode.
- If a vendor (Samsung, Xiaomi, etc.) adds its own hotspot shortcuts, test on your model. `DISALLOW_CONFIG_TETHERING` is the standard Android block and is honored by most devices.
- Updating the APK keeps Device Owner status as long as the package name and signing key stay the same.
- I could not compile or run this on a device while writing it. Build it once and test on one tablet before rolling out.
