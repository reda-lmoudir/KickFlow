# Android release signing

Android requires a signed APK or App Bundle for release distribution. The private keystore must stay outside GitHub. If it is lost, future updates cannot be signed with the same identity, so keep an encrypted backup in a secure password manager or offline storage.

## 1. Create a keystore

Run this command on your own computer. Choose a strong password and keep it private:

```bash
keytool -genkeypair -v \\
  -keystore kickflow-release.jks \\
  -alias kickflow \\
  -keyalg RSA \\
  -keysize 4096 \\
  -validity 10000
```

Move the keystore to a protected location. Do not place it in the repository.

## 2. Configure the local build

```bash
cp keystore.properties.example keystore.properties
```

Then edit it with paths and passwords valid only on your computer:

```properties
storeFile=/absolute/path/to/kickflow-release.jks
storePassword=REPLACE_WITH_YOUR_KEYSTORE_PASSWORD
keyAlias=kickflow
keyPassword=REPLACE_WITH_YOUR_KEY_PASSWORD
```

`keystore.properties` and `*.jks` are ignored by Git. The Gradle script only applies the release signing configuration when this file exists.

Build a signed APK:

```bash
./gradlew :app:assembleRelease
```

The signed APK will be written to `app/build/outputs/apk/release/kickflow.apk`.

For Google Play, prefer an Android App Bundle:

```bash
./gradlew :app:bundleRelease
```

## 3. Verify the signature

```bash
apksigner verify --verbose app/build/outputs/apk/release/kickflow.apk
keytool -list -v -keystore kickflow-release.jks -alias kickflow
```

## GitHub Actions

For CI, do not commit the keystore or `keystore.properties`. Store the keystore as a GitHub Actions secret (Base64-encoded) and store the passwords as separate secrets. The workflow should reconstruct the temporary keystore during the job, build the release, and delete the temporary files afterward.

A typical setup uses these secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Only add these secrets after verifying the repository visibility and access permissions.

## Important

- Never paste a keystore or signing password into a public issue, commit, README, or chat.
- Never reuse a debug keystore for a public release.
- Keep an encrypted backup of the release keystore.
- If the key is compromised, rotate it according to the distribution platform's key-management process.
