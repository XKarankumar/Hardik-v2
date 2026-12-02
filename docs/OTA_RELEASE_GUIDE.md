# AUDIO OS — Production OTA Release & Signing Guide

This project ships an end-to-end Over-The-Air (OTA) update architecture powered by **GitHub Actions**, **GitHub Releases**, **GitHub Pages**, **Android WorkManager**, **OkHttp**, **SHA-256 + signing certificate pinning**, and **Android `PackageInstaller`**.

---

## 1. One-Time Signing Key & Pinning Setup

Never commit `.jks` / `.keystore` files or passwords to the repository.

### Create a consistent upload/release keystore (keep this forever)
`app/build.gradle.kts` reads `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`, and uses `keyAlias = "upload"`. Create your keystore with alias `upload`:

```bash
keytool -genkeypair -v \
  -keystore audio-os-release.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Extract the 64-character lowercase SHA-256 certificate fingerprint (no colons):

```bash
keytool -list -v -keystore audio-os-release.jks -alias upload \
  | awk -F'SHA256: ' '/SHA256:/{gsub(/:/,"",$2); print tolower($2); exit}'
```

Encode the keystore to Base64 for GitHub Actions:

```bash
base64 -w 0 audio-os-release.jks > keystore.b64.txt
```

### Add Repository Secrets in GitHub (`Settings -> Secrets and variables -> Actions`)
Mandatory signing secrets:
- `ANDROID_KEYSTORE_BASE64`: Base64-encoded contents of your release `.jks` / `.keystore` file (`KEYSTORE_BASE64` and `RELEASE_KEYSTORE_BASE64` also supported as fallbacks).
- `ANDROID_KEYSTORE_PASSWORD`: Release keystore store password (`KEYSTORE_PASSWORD` and `STORE_PASSWORD` also supported as fallbacks).
- `ANDROID_KEY_PASSWORD`: Private key password (`KEY_PASSWORD` also supported as fallback). For PKCS12 keystores, this must match `ANDROID_KEYSTORE_PASSWORD`.

Optional OTA & publishing secrets:
- `ANDROID_KEY_ALIAS`: Key alias inside your keystore (`KEY_ALIAS` fallback; optional, defaults to `upload`; if your existing keystore uses another alias, the workflow preserves your key/certificate while mapping it cleanly to `upload` during CI signing).
- `OTA_MANIFEST_URL`: Optional custom `https://` manifest URL override (defaults to `https://<owner>.github.io/<repo>/update-manifest.json`).

### Configure AI Studio Secrets / Local `.env`
Set these two keys in the **Secrets panel in AI Studio** (or locally in `.env`, never commit `.env`):
- `OTA_MANIFEST_URL=https://<your-github-username>.github.io/<your-repo>/update-manifest.json`
- `OTA_SIGNING_CERT_SHA256=<64-char lowercase sha256 fingerprint>`

Enable **GitHub Pages** in your GitHub repository (`Settings -> Pages -> Deploy from a branch -> gh-pages / (root)`).

---

## 2. How to Update AUDIO OS Directly From Your Phone (Mobile GitHub App / Browser)

You do **not** need a laptop to publish a new AUDIO OS OTA release:

1. Open the **GitHub mobile app** or mobile browser on your repo.
2. Tap `app/build.gradle.kts` -> **Edit** (`pencil` icon):
   - Increment `versionCode` by `+1` (must strictly increase on every release).
   - Update `versionName` (e.g., `"1.1.0"`).
   - Commit directly to `main`.
3. Open **Actions** tab -> select **AUDIO OS Release & OTA Publish** -> tap **Run workflow** (or push a git tag `v1.1.0`):
   - Enter `release_tag` (`v1.1.0`), `release_notes`, `mandatory_update`, and `rollout_percentage`.
4. GitHub Actions automatically runs tests, builds the signed `.apk` & `.aab`, extracts SHA-256, uploads artifacts to **GitHub Releases**, and publishes `update-manifest.json` to **GitHub Pages**.
5. Installed phones check on launch / WorkManager schedule (or tap **Check Again** in **Connect -> Open AUDIO OS Update Manager**), verify SHA-256 + cert pin, and install in-place without losing app data.

---

## 3. Building Directly On vivo X300 Using Termux

You can also inspect, test, and build APKs locally on an Android phone (e.g., **vivo X300**) inside **Termux** (install Termux from F-Droid or GitHub Releases, not the outdated Play Store build):

```bash
# 1. Update Termux & install required toolchain
pkg update && pkg upgrade -y
pkg install -y git openjdk-17 wget unzip aapt2

# 2. Download Android Command-Line Tools (ARM64 Linux compatible)
mkdir -p "$HOME/android-sdk/cmdline-tools"
cd "$HOME/android-sdk/cmdline-tools"
wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O cmdline.zip
unzip -q cmdline.zip && mv cmdline-tools latest && rm cmdline.zip

export ANDROID_HOME="$HOME/android-sdk"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"

# 3. Clone repository and configure local .env
cd "$HOME"
git clone https://github.com/<your-username>/<your-repo>.git
cd <your-repo>

# 4. Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest
```

If Android build-tools `aapt2` requires an ARM64 binary override in Termux, add `android.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2` to your Termux `~/.gradle/gradle.properties` (never commit `~/.gradle` or secrets into the git repo).

---

## 4. Building Signed APK (Direct OTA) & AAB (Google Play)

Export environment variables pointing to your release keystore (outside the repo):

```bash
export KEYSTORE_PATH="$HOME/keys/audio-os-release.jks"
export STORE_PASSWORD="your-keystore-password"
export KEY_PASSWORD="your-key-password"
```

Create `.env` locally (ignored by git) with:

```ini
OTA_MANIFEST_URL=https://<your-username>.github.io/<your-repo>/update-manifest.json
OTA_SIGNING_CERT_SHA256=<64-char-hex-sha256>
```

Run signed builds:

```bash
# Signed Release APK (for GitHub Releases / Direct OTA)
./gradlew :app:assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk

# Signed Release App Bundle (for Google Play Console)
./gradlew :app:bundleRelease
# Output: app/build/outputs/bundle/release/app-release.aab
```

> **Play Store vs Direct OTA Behavior:**
> When installed from Google Play (`com.android.vending`), AUDIO OS automatically delegates updates to **Google Play In-App Updates / Play Store**, keeping the app 100% Google Play compliant. Direct APK OTA download + `PackageInstaller` runs only for direct GitHub-distributed builds signed with the exact same pinned key.
