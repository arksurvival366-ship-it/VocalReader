# VocalReader — état de livraison

Le projet Android natif se trouve dans ce dossier. Il utilise Kotlin, Jetpack Compose, Room, WorkManager, Media3/ExoPlayer et le wrapper C++/JNI `qwen3-tts.cpp`. Le filtre ABI Gradle reste strictement limité à `arm64-v8a`.

La personnalisation VocalReader comprend désormais le package et le nom d’application VocalReader, un écran Bibliothèque avec import PDF/EPUB/TXT via Storage Access Framework, extraction en chapitres/paragraphes, persistance Room, lecture locale Media3, programmation des conversions par WorkManager, un worker de génération segmentée WAV via Qwen3-TTS JNI, une notification persistante de progression et le service foreground déclaré avec les permissions Android 13+/dataSync. Les profils vocaux et l’enregistrement/extraction d’empreinte présents dans la base d’origine ont été conservés.

## Compilation

Commande prévue :

```bash
export ANDROID_SDK_ROOT=/chemin/vers/android-sdk
export ANDROID_NDK_HOME=/chemin/vers/android-sdk/ndk/<version>
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Dans le sandbox courant, Gradle 9.3.1 a démarré correctement, mais le build s’arrête avant la compilation avec `SDK location not found`. Aucun SDK Android, `sdkmanager`, plateforme Android ou NDK n’est installé dans cet environnement ; aucun APK installable n’a donc été généré et aucun fichier APK ne doit être présenté comme disponible.

Le format WAV est généré directement. L’export MP3 nécessite encore l’ajout d’un encodeur licencié/compatible Android ; il n’est pas simulé par un simple changement d’extension.
