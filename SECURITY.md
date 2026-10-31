# Security policy

## Supported versions

Only the latest published release is supported. The app requires Android 8.0 or newer. Older releases may contain fixed bugs and do not receive patches.

## Reporting a vulnerability

Do not publish exploit details in a public issue. Use the repository's private vulnerability reporting:

https://github.com/Pausiar/realtime-translate/security/advisories

If private reporting is unavailable, open an issue without sensitive details and ask for a private channel. This is a personal project with no bug bounty. Reports are reviewed as time allows and credit is given if requested.

## Verifying a release

Download APKs only from GitHub Releases:

https://github.com/Pausiar/realtime-translate/releases/latest

Every release publishes the APK, a `.sha256` checksum and a stable `realtime-translate-latest.apk`. Check the checksum and the signing certificate before installing:

https://pausiar.github.io/realtime-translate/seguridad.html

Signing certificate fingerprints:

- SHA-256: `60:19:03:07:30:42:FA:7A:3E:CB:D2:D2:A7:DB:24:3D:87:93:05:97:20:9A:E5:49:08:C6:C6:35:FB:16:2D:E0`
- SHA-1: `B6:3E:41:48:6B:42:30:7D:47:C7:6A:26:0A:92:2F:76:39:14:83:CB`

The APK checksum changes with every release. Never use a checksum from a different version.

## Scope

In scope: the Android app source, the static site in `docs/`, the release workflow, and the signing and distribution process.

Out of scope: Google speech recognition, ML Kit, Google Play services, GitHub infrastructure, a compromised device or operating system, and issues caused by installing a modified APK from a third party.

## Secrets

The release keystore and its passwords must never be committed. They are stored offline and as encrypted GitHub Actions secrets. If the key is lost or compromised, the app identity changes: future APKs cannot update installations signed with the old key, and a security notice will be published in the repository.
