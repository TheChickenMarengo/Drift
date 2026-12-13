# Play Console checklist for Drift

The app is built and signed by `android/release.sh <version>`. Upload `android/dist/Drift-<version>.aab` to Play. These are the forms Play will ask you to fill in, with Drift's answers.

## Before you start
- Create a Google Play developer account (one-off US$25). Choose a personal account unless you have a business.
- New personal accounts must run a closed test with a group of testers for a set number of days before the app can go to everyone. Check the current numbers in the Play Console when you sign up.
- Turn on Play App Signing (the default). Google keeps the key that signs what people download; your upload key (`drift-upload.jks`) only proves uploads come from you. If you lose the upload key, Google can reset it.

## App content forms
- **Privacy policy:** https://thechickenmarengo.github.io/drift/privacy.html
- **Ads:** No ads.
- **App access:** All functionality is available without special access (no login).
- **Content rating:** Category "Game" or "All other app types"; answer No to violence, sexuality, language, controlled substances, gambling, user-generated content, sharing location, and digital purchases. Expected rating: Everyone / PEGI 3.
- **Target audience:** 13 and over is simplest (choosing under-13 brings Families policy requirements). Drift has nothing unsuitable for children either way.
- **Data safety:** "Does your app collect or share any of the required user data types?" → No. Encryption in transit: not applicable (no network). Account deletion: not applicable (no accounts).
- **Government app / financial features / health:** No.

## Foreground service declaration (required: Drift uses a media playback service)
- Type: Media playback.
- Description to paste: "Drift plays the user's generative music while the app is in the background or the screen is off. Playback starts only when the user starts it, shows a media notification with play/pause and next/previous controls, and stops when the user pauses or quits."
- Video: record a short screen recording on the phone: start Drift, press WAKE UP, go to the home screen, show the notification controls and lock-screen player while music plays, then pause from the notification. Upload it (e.g. as an unlisted YouTube link) where Play asks.

## Store listing
- Copy the text from `store/listing.md`.
- Graphics from `store/`: icon 512×512, feature graphic 1024×500, phone screenshots in `store/screens/`.
- Add a contact email (Play requires one).

## Each new release
1. Bump the game version (the audio log line in `game/index.html`), run the tests.
2. `android/release.sh <version>` (needs `android/keystore.properties` and the upload key).
3. Upload the AAB to the testing track, then promote to production.
