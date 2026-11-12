# OCR Reader

Offline text recognition for Android. Point the camera at a page, label, or form, or open a photo you already have. The text stays on the device.

The app is Apache 2.0. On the home screen you can switch recognition engine without rebuilding:

- **ML Kit** is the default. Its Latin model is bundled, so it works offline and without Google Play services.
- **Tesseract 5** (Tesseract4Android, Apache 2.0) uses the English traineddata shipped in the app. That covers English and Filipino seed tags.
- **PaddleOCR** uses the official PP-OCRv6 Android SDK (ONNX Runtime) with the tiny detection and recognition models shipped in the app.
- **RapidOCR** uses the RapidOCR ONNX pipeline with the English mobile models shipped in the app: detection, angle classification, recognition, and the English character dictionary. That covers English and Filipino.

Latin script covers English, Filipino, and other Latin alphabets. Form photos are lightened and long underlines are removed before recognition, then lines are put back in reading order so a value stays next to its label.

## What you can do

- Scan with the back camera, or the front camera if that is all the device has
- Pinch to zoom and tap to focus
- Turn the light on when the device has one
- Read a JPEG or PNG from the gallery without storage permission
- Edit the result, then copy or share it
- Keep recent scans on the device

Tablets and other devices without a camera can still install the app and read photos.

## Compatibility

- Android 7.0 (API 24) and newer
- Phones, tablets, and split screen
- Portrait and landscape
- Camera is optional
- No network permission

Photos are scaled down before recognition so low-memory devices are less likely to run out of memory. The camera preview uses CameraX’s texture view, which avoids a blank preview on some devices. If the tuned camera setup fails, the app retries with default settings.

Scans are stored in the app’s private files and are excluded from cloud backup. A device-to-device transfer can still carry them over.

The history keeps the 40 newest scans.

## Build

Open the project in Android Studio, or from this folder:

```bat
gradlew.bat :app:assembleDebug
```

On macOS or Linux, use `./gradlew :app:assembleDebug`.

The debug APK is written to `app/build/outputs/apk/debug/`.

## License

App source code is under the [Apache License 2.0](LICENSE). ML Kit’s recognition library and model are Google software distributed with the app; see Google’s ML Kit terms for that component. The PaddleOCR Android SDK and PP-OCRv6 models are PaddlePaddle software under the Apache License 2.0. The RapidOCR engine is RapidAI software under the Apache License 2.0; its recognition models are PaddleOCR models.
