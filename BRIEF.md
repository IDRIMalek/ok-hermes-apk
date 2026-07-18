# Projet : Ok Hermès APK — Brief IA

## Sujet
Application Android qui écoute le micro en permanence, détecte le wake word **« Ok Hermès »** et envoie la commande vocale à un **bot Telegram**.

## Objectif
Remplacer le pipeline AutoVoice + Tasker par une APK maison. L'utilisateur dit « Ok Hermès, éteins la lumière » → la transcription part sur Telegram → le serveur Hermès Gateway exécute.

## Stack actuelle
- Langage : Kotlin
- Build : Gradle 8.10 + Android SDK 34
- STT : Android SpeechRecognizer (hors-ligne, français)
- Réseau : OkHttp 4.12 (appel Telegram API)
- Environnement build : Docker (JDK 17 + SDK 34)
- Signatures : debug (clé Android par défaut)
- Dépôt : https://github.com/IDRIMalek/ok-hermes-apk

## Ce qu'il FAUT améliorer

### 1. Vrai wake word natif (Porcupine SDK)
Actuellement le wake word est détecté *dans le texte* du STT. Conséquence : l'app écoute en continu, Google SpeechRecognizer tourne tout le temps, batterie + vie privée.

**Solution souhaitée** : Intégrer **Porcupine SDK** (ai.picovoice:porcupine-android) pour détecter le wake word au niveau audio brut, AVANT d'activer le STT.

**Contrainte** : Nécessite un access key gratuit sur picovoice.ai + fichier .ppn custom (wake word « Ok Hermès »).
Le .ppn custom se génère sur https://console.picovoice.ai/ (gratuit, 2 wake words max).
L'API Porcupine Android v3 utilise le builder pattern : `Porcupine.Builder().setAccessKey(...).setKeywordPaths(...).build(context)`.

### 2. Interface de configuration dans l'app
Actuellement le token Telegram et le chat ID sont en dur dans les SharedPreferences, pas de UI pour les saisir.

**Souhaité** : Une page de settings avec champs texte :
- Token Telegram
- Chat ID
- Mode wake word (true/false)

### 3. Release APK signé
L'APK actuel est en debug signing. Pour une vraie installation sans popup « source inconnue » :
- Générer un keystore de release
- Signer l'APK avec
- Publier sur GitHub Releases en signed

### 4. Optimisation batterie
Actuellement le service tourne en foreground avec notification. Vérifier :
- Que le service redémarre après un kill (START_STICKY + onTaskRemoved)
- Que la consommation batterie est acceptable (> 5% sur 24h)

### 5. Multi-langue
Le STT est en français fixe. Pouvoir choisir la langue depuis les settings.

## Code existant (structure)
```
ok-hermes-apk/
├── docker/Dockerfile              # Image build (JDK 17 + SDK 34)
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── app/
│   ├── build.gradle.kts           # Dépendances
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/hermes/voice/
│       │   ├── MainActivity.kt          # UI start/stop
│       │   ├── HermesVoiceService.kt    # STT + wake word + Telegram
│       │   └── TelegramSender.kt        # HTTP POST
│       └── res/
│           ├── drawable/                # Icônes
│           ├── layout/activity_main.xml
│           ├── mipmap-anydpi-v26/
│           └── values/                  # strings, colors, themes
```

## Build
```bash
docker build -t hermes-android-builder -f docker/Dockerfile .
docker run --rm -v $(pwd):/workspace -e ANDROID_HOME=/opt/android-sdk \
  hermes-android-builder ./gradlew assembleDebug
# APK → app/build/outputs/apk/debug/app-debug.apk
```

## Résultat attendu
Une app APK qu'on installe sur Android, qui écoute « Ok Hermès », et envoie les commandes à Telegram. Pas de compte cloud, pas d'abonnement. Open source (MIT).

---

Ce brief liste exactement ce qui est fait et ce qui reste à améliorer. L'autre IA peut piocher les points 1 à 5 dans l'ordre qu'elle veut.