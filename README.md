# YAMT Android

Android port of the write function of [Yet Another Mifare Tool](https://github.com/skylandersNFC/Yet-Another-Mifare-Tool). Uses the phone's own NFC, no USB reader.

1. Install `YAMT-Android.apk` from the **latest** release.
2. Tap **Select dump**, pick a 1024-byte Skylanders dump.
3. Hold a MIFARE S50 1K card to the phone until it says **Done**.

Send from PC instead:
1. Open YAMT on the phone, same Wi-Fi as the PC.
2. In [YAMT for Windows v1.4.0](https://github.com/Jexxad/YAMT-Android/releases/tag/windows-v1.4.0), select a dump, press **SEND TO PHONE**.
3. Hold the card to the phone. Progress shows in the PC log.

Limits:
- Phone needs an NXP NFC chip (MIFARE Classic support). Many Samsung phones lack it.
- Gen1A/Gen1B backdoor commands are impossible from Android, so those cards are treated as normal cards.
- Imaginators need an unused Gen2 CUID card.
- Overwriting works for cards written by YAMT (keys are recalculated from the UID).
