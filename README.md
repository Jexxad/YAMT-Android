# YAMT Android

Write Skylanders dumps to **MIFARE S50 1K** cards with your **Android phone's NFC**. No ACR122U or PN532 USB reader needed.

Based on [Yet Another Mifare Tool (YAMT)](https://github.com/skylandersNFC/Yet-Another-Mifare-Tool). Same key calculation and card handling, ported to Android.

## Downloads

| App | Download | Needs |
|-----|----------|-------|
| Android app | [YAMT-Android.apk](https://github.com/Jexxad/YAMT-Android/releases/tag/latest) | Android 5.0+ with NFC (NXP chip) |
| Windows app (Fluent UI, Send to phone) | [Yet-Another-Mifare-Tool-1.5.0-win-x86.zip](https://github.com/Jexxad/YAMT-Android/releases/tag/windows-v1.5.0) | [.NET 10 Desktop Runtime (x86)](https://dotnet.microsoft.com/download/dotnet/10.0) |
| Windows app (classic UI) | [Yet-Another-Mifare-Tool-1.4.0-win-x86.zip](https://github.com/Jexxad/YAMT-Android/releases/tag/windows-v1.4.0) | [.NET 8 Desktop Runtime (x86)](https://dotnet.microsoft.com/download/dotnet/8.0) |

## Write with the phone only

1. Install the APK (allow "install unknown apps" when Android asks).
2. Open **YAMT**, tap **Select dump**, pick a 1024-byte Skylanders dump.
3. Hold a card to the back of the phone until it says **Done**.

## Send a dump from your PC

1. Open **YAMT** on the phone. Keep the screen on, same Wi-Fi as the PC.
2. Extract the Windows zip and run **YetAnotherMifareTool.exe**.
3. **Write** tab → **Select dump** → **Send to phone**.
4. Hold the card to the phone. Progress shows on the phone and in the PC log as `[Phone] ...`.

The Windows app also still writes with an ACR122U / PN532 using **Write dump**, like the original YAMT.

## Supported cards

| Card | Normal Skylanders | Imaginators |
|------|-------------------|-------------|
| Gen2 CUID (unused) | Yes | Yes |
| Gen2 CUID (already written) | Yes, overwrite | No |
| Gen1 UID locked | Yes | No |
| Gen1A / Gen1B UID rewritable | Yes, as a normal card | No (backdoor commands are impossible from a phone) |

Overwriting works for cards written by YAMT, because the keys are recalculated from the card's UID.

## Troubleshooting

- **"Not a MIFARE Classic card"**: the phone's NFC chip can't read MIFARE Classic. Many Samsung phones lack NXP support. Use another phone or a USB reader.
- **"Phone not found"** on the PC: open YAMT on the phone with the screen on, allow the Windows app through Windows Firewall, turn off any VPN, and avoid guest Wi-Fi (it blocks devices from seeing each other).
- **Write failed / card moved**: hold the card still, flat against the NFC spot, until **Done**.

## How the PC link works

The phone listens on port **8732** only while YAMT is open on screen. The PC finds it with a UDP broadcast, sends the dump over TCP, and the phone sends progress back. Anyone on the same Wi-Fi could send a dump while the app is open, but nothing is written until a card is held to the phone.

## Build from source

Every push builds the APK with GitHub Actions and publishes it to the [`latest`](https://github.com/Jexxad/YAMT-Android/releases/tag/latest) release. Locally: `gradle test assembleDebug` (JDK 17, Android SDK 35).

For Skylanders games only. Use dumps of figures you own.
