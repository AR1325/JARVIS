# JARVIS debug signing

GitHub Actions runners are disposable. Android's automatically generated debug
keystore is therefore different on different runners unless a persistent key is
provided. Different certificates make Android reject an APK as an in-place
update, even when the package name and version code match.

## Create one persistent debug key

Run this on a computer you control. Keep the resulting file private and backed
up somewhere safe. Do not commit it to Git.

```sh
keytool -genkeypair -v \
  -keystore jarvis-debug.keystore \
  -storetype JKS \
  -storepass android \
  -keypass android \
  -alias androiddebugkey \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=JARVIS Debug,O=AR1325,C=PA" \
  -noprompt
```

Encode the keystore as one Base64 line:

```sh
base64 -w 0 jarvis-debug.keystore
```

In the GitHub repository, open **Settings → Secrets and variables → Actions**
and create a repository secret named:

`JARVIS_DEBUG_KEYSTORE_BASE64`

Paste the Base64 value as its secret value. Never paste the keystore or its
Base64 contents into an issue, chat, source file, or commit.

The Android CI workflow restores this secret to the conventional debug-key
location before Gradle packages the APK. When the secret is absent, the workflow
still builds, but emits a warning because that APK uses a temporary runner key.

## Important migration note

This setting only makes builds signed after the secret is configured use the
same certificate. It cannot retroactively change the signature of an APK that
was already built with a different debug key. Before switching an installed
JARVIS build to a newly signed certificate, preserve any private app data and
model files. Never uninstall the existing app until you have a verified backup.

This is a debug signing arrangement for development and testing, not a release
signing key for distribution.


## Verify the signature of each CI artifact

For every successful build, GitHub Actions now writes an APK verification section
to the workflow run summary. It includes:

- the APK file's SHA-256 checksum;
- the signing mode (stable secret or ephemeral runner key);
- the signing certificate's SHA-256 fingerprint.

After configuring the repository secret, compare the certificate fingerprint
between successful runs. It must stay identical for Android to accept later
builds as updates to an installation signed with that certificate.

The CI workflow does not generate or commit a persistent private signing key.
The repository owner must create the key locally and add its Base64 value as the
Actions secret described above. A fingerprint alone is public certificate
metadata; it does not reveal the private key.
