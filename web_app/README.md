# DineFinder Web

A Flutter Web companion to the native Android app. It uses DineFinder's public
Supabase restaurant endpoints and FOSSGIS walking routes. Live search and the
optional camera need browser permission. The web build uses browser GPS and
compass features and does not run Android-native ARCore.

## Deploy on Vercel

1. Import `rayimrahman-coder/DineFinder-App` as a Vercel Git project.
2. Set **Root Directory** to `web_app` and choose the **Other** framework preset.
3. Deploy. The checked-in `vercel.json` selects the build script and publishes
   `build/web`. The script installs the pinned Flutter SDK if needed.

The repository supplies the public Supabase project configuration in
`lib/config.dart`. A service-role key is unnecessary for browser access.

## Run locally

Use Flutter 3.44.0 and run these from `web_app`:

```sh
flutter pub get
flutter run -d chrome
```

Use **Try demo** to browse live restaurant profiles near UMSKAL without sharing
the device's location. Demo navigation simulates walking.
