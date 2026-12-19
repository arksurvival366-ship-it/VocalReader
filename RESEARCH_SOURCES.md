# Sources externes — VocalReader Native

- https://github.com/predict-woo/qwen3-tts.cpp
  - Dépôt MIT, runtime C++17 basé GGML.
  - Pipeline complet : tokenizer, ECAPA-TDNN speaker encoder / x-vector, transformer TTS, vocoder.
  - Support voice cloning, speaker embedding, streaming, GGUF.
  - Build CMake avec sous-module ggml.
  - CLI de clonage : `-r reference.wav`, extraction embedding dans le pipeline.
- https://github.com/Danmoreng/qwen3-tts-android
  - Base Android MIT déjà fonctionnelle en Kotlin/Jetpack Compose/JNI.
  - Modèle Q4_K_M téléchargé dans le stockage privé.
  - Profils vocaux, enregistrement micro et extraction d’embedding déjà présents.
  - Cible native `arm64-v8a`, Android 12/API 31+, JDK 17.
  - Sous-module `external/qwen3-tts.cpp` intégré.
- https://huggingface.co/Qwen/Qwen3-TTS-12Hz-0.6B-Base
  - Licence Apache-2.0.
  - Modèle Base capable de clonage vocal rapide à partir d’un audio de référence.
  - 10 langues, dont le français.
  - La fiche officielle documente `generate_voice_clone` avec audio de référence et transcription.

# Contraintes observées dans le sandbox

- Java 21 est présent.
- Aucun SDK Android, NDK ou Gradle global n’est présent dans le sandbox au moment de la vérification.
- Le clone inclut `gradlew`, mais une compilation exige le SDK/NDK Android installé et les composants API/NDK correspondant au projet.
