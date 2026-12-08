# Permanent signing — one-time Windows setup

Do not uninstall the current app until the first permanently signed APK is ready. Existing builds used random debug keys; their private keys were not retained, so the first transition may require one final reinstall.

1. Download SETUP_SIGNING.ps1 from this repository. Open PowerShell in the folder containing the script.
2. Run: `powershell -NoProfile -ExecutionPolicy Bypass -File .\SETUP_SIGNING.ps1`
3. If necessary, the script installs GitHub CLI and JDK 17 using WinGet and opens GitHub login. Use the account that can administer ar4kiara/muse_room.
4. The script generates one private key locally, uploads the four signing secrets and the certificate fingerprint via GitHub CLI, then starts the build. Never send the key or password in chat or commit them.
5. Keep the backup at %USERPROFILE%\ARA-Muse-Signing. The password.dpapi is decryptable by the same Windows user. For recovery on another PC, preserve the key and password in a secure encrypted backup; see below.
6. Download ARA-Muse-Studio-signed from the green workflow. Only this artifact is intended for subsequent in-place updates. All future builds use the same signing key and verify the pinned certificate SHA-256. No random-key fallback.
7. If the current APK has a different certificate, Android will reject the first migration. One reinstall may be necessary; there is no supported way to retain the old app's private data without its original signing key. Afterwards, install updates over the app without uninstalling.

## Recovery
On the same Windows user, recover the password only in a private terminal if needed:
`$s = Get-Content "$env:USERPROFILE\ARA-Muse-Signing\password.dpapi" | ConvertTo-SecureString; [Net.NetworkCredential]::new('', $s).Password`
Keep that password securely offline. Do not rotate secrets casually. If setup partially failed, retry with `-ResumeSetup` only with the original backup from this setup. If all secrets are already configured the script only triggers a build.
