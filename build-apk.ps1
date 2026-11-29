param(
    [string]$AndroidSdk = $env:ANDROID_HOME,
    [string]$SigningDirectory = (Join-Path $env:USERPROFILE '.morrow\signing'),
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (-not $AndroidSdk) {
    $AndroidSdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
}
if (-not (Test-Path $AndroidSdk)) { throw 'Android SDK not found. Set ANDROID_HOME.' }
$env:ANDROID_HOME = $AndroidSdk
$tools = Join-Path $AndroidSdk 'build-tools\36.0.0'
if (-not (Test-Path (Join-Path $tools 'apksigner.bat'))) {
    throw 'Android SDK build-tools 36.0.0 are required.'
}

$arguments = @('--no-daemon', '-Djavax.net.ssl.trustStoreType=Windows-ROOT',
    '-Djavax.net.ssl.trustStore=NONE',
    ':app:testDebugUnitTest', ':app:assembleRelease', ':app:lintDebug')
if ($Offline) { $arguments = @('--offline') + $arguments }
& '.\gradlew.bat' @arguments
if ($LASTEXITCODE -ne 0) { throw 'Build or validation failed.' }

$key = Join-Path $SigningDirectory 'morrow-release.jks'
$passwordFile = Join-Path $SigningDirectory 'password.xml'
if ((Test-Path $key) -and -not (Test-Path $passwordFile)) {
    throw 'Signing key exists but its password file is missing. Restore the original password; do not replace the key.'
}
New-Item -ItemType Directory -Path $SigningDirectory -Force | Out-Null
$identity = [System.Security.Principal.WindowsIdentity]::GetCurrent().Name
& icacls.exe $SigningDirectory '/inheritance:r' '/grant:r' "${identity}:(OI)(CI)F" | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Could not restrict signing-directory permissions.' }
if (Test-Path $passwordFile) {
    $securePassword = Import-Clixml $passwordFile
} else {
    $bytes = New-Object byte[] 32
    $random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    $securePassword = ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force
    $securePassword | Export-Clixml $passwordFile
}
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $env:MORROW_SIGNING_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    if (-not (Test-Path $key)) {
        & keytool.exe -genkeypair -keystore $key -storetype JKS -alias morrow `
            -keyalg RSA -keysize 3072 -validity 10000 `
            -dname 'CN=MORROW, OU=Open Source, O=MORROW' `
            -storepass:env MORROW_SIGNING_PASSWORD -keypass:env MORROW_SIGNING_PASSWORD
        if ($LASTEXITCODE -ne 0) { throw 'Signing-key generation failed.' }
    }
    New-Item -ItemType Directory -Path '.\dist' -Force | Out-Null
    $aligned = Join-Path $PSScriptRoot 'app\build\outputs\apk\release\morrow-aligned.apk'
    & (Join-Path $tools 'zipalign.exe') -f -p 4 `
        '.\app\build\outputs\apk\release\app-release-unsigned.apk' $aligned
    if ($LASTEXITCODE -ne 0) { throw 'APK alignment failed.' }
    & (Join-Path $tools 'apksigner.bat') sign --ks $key --ks-key-alias morrow `
        --ks-pass env:MORROW_SIGNING_PASSWORD --key-pass env:MORROW_SIGNING_PASSWORD `
        --out '.\dist\MORROW-1.5.apk' $aligned
    if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }
    & (Join-Path $tools 'apksigner.bat') verify --verbose '.\dist\MORROW-1.5.apk'
    if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed.' }
    Get-FileHash '.\dist\MORROW-1.5.apk' -Algorithm SHA256
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    if (Test-Path Env:\MORROW_SIGNING_PASSWORD) { Remove-Item Env:\MORROW_SIGNING_PASSWORD }
}
Write-Host "Installable APK: $PSScriptRoot\dist\MORROW-1.5.apk"
Write-Host "Keep the signing directory for future updates: $SigningDirectory"
