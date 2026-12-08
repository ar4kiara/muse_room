# ARA Muse Studio: one-time local signing setup for Windows PowerShell 5.1+
# No private key is committed. Existing repository secrets are never silently replaced.
param([switch]$ResumeSetup)
$ErrorActionPreference = 'Stop'
$repo = 'ar4kiara/muse_room'
$backup = Join-Path $env:USERPROFILE 'ARA-Muse-Signing'
$key = Join-Path $backup 'ara-muse.jks'
$passFile = Join-Path $backup 'password.dpapi'
$cert = Join-Path $backup 'certificate.der'
$alias = 'ara-muse'
$names = @('ARA_KEYSTORE_BASE64','ARA_KEYSTORE_PASSWORD','ARA_KEY_ALIAS','ARA_KEY_PASSWORD','ARA_CERT_SHA256')

function Refresh-Path {
    $env:Path = [Environment]::GetEnvironmentVariable('Path','Machine') + ';' + [Environment]::GetEnvironmentVariable('Path','User') + ';' + $env:Path
}
function Find-Gh {
    $cmd = Get-Command gh.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $p = Join-Path $env:ProgramFiles 'GitHub CLI\gh.exe'
    if (Test-Path $p) { return $p }
}
function Find-Keytool {
    $cmd = Get-Command keytool.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    if ($env:JAVA_HOME) {
        $p = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
        if (Test-Path $p) { return $p }
    }
    foreach ($root in @((Join-Path $env:ProgramFiles 'Microsoft'),(Join-Path $env:ProgramFiles 'Java'),(Join-Path $env:ProgramFiles 'Eclipse Adoptium'))) {
        if (Test-Path $root) {
            $p = Get-ChildItem $root -Directory | ForEach-Object { Join-Path $_.FullName 'bin\keytool.exe' } | Where-Object { Test-Path $_ } | Select-Object -First 1
            if ($p) { return $p }
        }
    }
    $p = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\keytool.exe'
    if (Test-Path $p) { return $p }
}
function Install-Dependency($id) {
    if (-not (Get-Command winget.exe -ErrorAction SilentlyContinue)) { throw "WinGet is unavailable. Install $id manually, then run again." }
    Write-Host "Installing $id (one time)..."
    & winget install --id $id --exact --accept-source-agreements --accept-package-agreements
    Refresh-Path
}
$gh = Find-Gh
if (-not $gh) { Install-Dependency 'GitHub.cli'; $gh = Find-Gh }
if (-not $gh) { throw 'GitHub CLI not found. Reopen PowerShell and retry.' }
& $gh auth status --hostname github.com 2>$null
if ($LASTEXITCODE -ne 0) {
    & $gh auth login --hostname github.com --web --git-protocol https
    if ($LASTEXITCODE -ne 0) { throw 'GitHub login failed.' }
}
$login = (& $gh api user --jq .login)
if ($LASTEXITCODE -ne 0) { throw 'Cannot check GitHub identity.' }
Write-Host "GitHub account: $login"
$admin = (& $gh api "repos/$repo" --jq .permissions.admin)
if ($LASTEXITCODE -ne 0 -or "$admin" -ne 'true') { throw "The active GitHub account cannot administer $repo. Switch to ar4kiara using gh auth switch." }
$raw = & $gh secret list --repo $repo --json name
if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect existing secret names.' }
$existing = @($raw | ConvertFrom-Json | ForEach-Object { $_.name })
$present = @($names | Where-Object { $existing -contains $_ })
if ($present.Count -eq $names.Count) {
    Write-Host 'All signing secrets already exist. No key or secret was changed.'
    & $gh workflow run android.yml --repo $repo --ref main
    if ($LASTEXITCODE -ne 0) { throw 'Could not start build.' }
    exit 0
}
if ($present.Count -gt 0 -and (-not $ResumeSetup -or -not (Test-Path $key) -or -not (Test-Path $passFile))) {
    throw 'Some signing secrets already exist. Setup stopped to prevent rotation. Only use -ResumeSetup with the original local key from this setup.'
}
$kt = Find-Keytool
if (-not $kt) { Install-Dependency 'Microsoft.OpenJDK.17'; $kt = Find-Keytool }
if (-not $kt) { throw 'keytool not found. Reopen PowerShell and retry.' }
New-Item -ItemType Directory -Path $backup -Force | Out-Null
if ((Test-Path $key) -xor (Test-Path $passFile)) { throw "Incomplete local signing backup in $backup. Do not delete or regenerate the existing key." }
if (-not (Test-Path $key)) {
    $bytes = New-Object byte[] 24
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    $password = [Convert]::ToBase64String($bytes)
    $password | ConvertTo-SecureString -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -LiteralPath $passFile -Encoding ASCII
    $env:ARA_LOCAL_KEY_PASS = $password
    & $kt -genkeypair -keystore $key -storetype JKS -alias $alias -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=ARA Muse Studio,O=ARA' -storepass:env ARA_LOCAL_KEY_PASS -keypass:env ARA_LOCAL_KEY_PASS -noprompt
    if ($LASTEXITCODE -ne 0) { throw 'Key generation failed. Inspect the local backup before retrying.' }
} else {
    $secure = Get-Content -LiteralPath $passFile | ConvertTo-SecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
try {
    $env:ARA_LOCAL_KEY_PASS = $password
    & $kt -exportcert -keystore $key -alias $alias -storepass:env ARA_LOCAL_KEY_PASS -file $cert
    if ($LASTEXITCODE -ne 0) { throw 'Cannot export the existing key certificate.' }
    $fingerprint = (Get-FileHash -LiteralPath $cert -Algorithm SHA256).Hash.ToLowerInvariant()
    $encoded = [Convert]::ToBase64String([IO.File]::ReadAllBytes($key))
    $values = @{
        ARA_KEYSTORE_BASE64=$encoded
        ARA_KEYSTORE_PASSWORD=$password
        ARA_KEY_ALIAS=$alias
        ARA_KEY_PASSWORD=$password
        ARA_CERT_SHA256=$fingerprint
    }
    foreach ($name in $names) {
        $values[$name] | & $gh secret set $name --repo $repo
        if ($LASTEXITCODE -ne 0) { throw "Secret upload stopped at $name. Keep the local key. Retry with -ResumeSetup only using this same backup." }
        Write-Host "Configured: $name"
    }
    Write-Host "Certificate SHA-256: $fingerprint"
    Write-Host "KEEP THIS BACKUP: $backup"
    Write-Host 'The password file is Windows-DPAPI encrypted for this Windows user. Preserve a separate encrypted recovery backup before changing PC.'
    & $gh workflow run android.yml --repo $repo --ref main
    if ($LASTEXITCODE -ne 0) { throw 'Secrets configured, but build dispatch failed. Run the workflow manually from Actions.' }
    Write-Host "Setup complete: https://github.com/$repo/actions"
} finally {
    Remove-Item Env:ARA_LOCAL_KEY_PASS -ErrorAction SilentlyContinue
    $password = $null
    $encoded = $null
    $values = $null
}
