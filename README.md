# MiTV SPDIF Test v0.3 SMB compatibility

For Windows Server 2008 SMB1/SMB2 and newer SMB3 shares. Uses jcifs-ng, with SMB1 fallback permitted. Enter IP, username, password. Share and Domain are optional. If Share is blank, browse the server root and select a share. Domain blank is passed as blank; Windows local accounts may require the server's computer name as domain if authentication fails.

The password is passed through NtlmPasswordAuthenticator, not inserted into the URL. This is a diagnostic prototype; do not expose SMB1 to the internet. Android 6.0.1 target. USB browser scans mounted storage. SMB playback is proxied to localhost HTTP with byte ranges; the native MediaPlayer does not guarantee passthrough. Build through GitHub Actions. Report the exact error shown, but never share your password.
