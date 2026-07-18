# Ok Hermès APK

Application Android maison qui écoute la voix, détecte **« Ok Hermès »** et envoie la commande à votre bot Telegram.

## Architecture

```
[Microphone] → SpeechRecognizer (STT Android) → détection wake word → Telegram Bot
```

- **Zéro SDK externe** — le wake word est détecté dans le texte reconnu (pas de Porcupine/Snowboy)
- **Zéro abonnement** — pas de clé API, pas de compte cloud
- **STT hors-ligne** — Android SpeechRecognizer fonctionne sans Internet
- **Telegram** — envoi via HTTP POST à votre bot

## Stack

| Composant | Technologie |
|-----------|-------------|
| Langage | Kotlin |
| Build | Gradle 8.10 + Android SDK 34 |
| Reconnaissance vocale | Android SpeechRecognizer (hors-ligne) |
| Réseau | OkHttp 4.12 |
| CI | Docker (JDK 17 + Android SDK) |

## Build

```bash
# Avec Docker
docker build -t hermes-android-builder -f docker/Dockerfile .
docker run --rm -v $(pwd):/workspace -e ANDROID_HOME=/opt/android-sdk \
  hermes-android-builder ./gradlew assembleDebug

# APK dans app/build/outputs/apk/debug/app-debug.apk
```

## Configuration

Le token Telegram et le chat ID sont stockés dans les SharedPreferences :

1. Ouvrir l'app
2. Configurer dans les paramètres (à implémenter) :
   - `TELEGRAM_BOT_TOKEN`
   - `TELEGRAM_CHAT_ID`
   - `WAKE_WORD_MODE` (true/false)

## Installation

1. Copier l'APK sur le téléphone
2. Activer « Installer depuis des sources inconnues »
3. Installer l'APK
4. Donner les permissions : Microphone, Notifications
5. Ouvrir l'app → Démarrer le service

## Licence

MIT