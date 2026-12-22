# MiTV SPDIF Test v0.2

Android 6.0.1 / API 23 test app for Xiaomi L65M5-AD. Sources: locally mounted USB (including NTFS when the TV firmware mounts it) and SMB2/SMB3 using SMBJ. Plays through native Android MediaPlayer. SMB is proxied to localhost HTTP with Range support. This is a diagnostic prototype, not a hardened network server. The proxy binds to loopback only.

## Build
Upload all files preserving `.github/workflows/build-apk.yml`. GitHub Actions builds `app-debug.apk`.

## Test
1. On Android 6, allow storage permission when requested. Choose USB and browse the `/storage` mounts.
2. For SMB, enter host/IP, share name, domain (optional), username and password. The share is the name only, not a `smb://` URL.
3. Open an AC3 5.1 movie that is known to passthrough in Dangbei or MX Player.
4. Observe video, sound, receiver's actual Dolby Digital/DTS/PCM indicator. Android MediaPlayer may decode to PCM; this build does NOT force passthrough.
5. Do not expose SMB passwords on screenshots. Credentials are held only in app memory and not persisted.

SMB network playback is read in blocks using an in-process loopback HTTP Range proxy. One video stream at a time. Requires the SMB server to support SMB2 or SMB3. SMB1-only servers are not supported.
