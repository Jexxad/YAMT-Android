# YAMT Android

Android port of the write function of [Yet Another Mifare Tool](https://github.com/skylandersNFC/Yet-Another-Mifare-Tool). Uses the phone's own NFC, no USB reader.

1. Install the APK from the latest **Build APK** run (Actions → artifact).
2. Tap **Select dump**, pick a 1024-byte Skylanders dump.
3. Hold a MIFARE S50 1K card to the phone until it says **Done**.

Limits:
- Phone needs an NXP NFC chip (MIFARE Classic support). Many Samsung phones lack it.
- Gen1A/Gen1B backdoor commands are impossible from Android, so those cards are treated as normal cards.
- Imaginators need an unused Gen2 CUID card.
- Overwriting works for cards written by YAMT (keys are recalculated from the UID).
