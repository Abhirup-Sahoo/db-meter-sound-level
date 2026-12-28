<#
.SYNOPSIS
    Local verification and Uptodown submission packager for dB Meter – Sound Level.

.DESCRIPTION
    Builds (optional) and verifies the signed Release APK, enforces package name,
    non-debuggable flag, monotonic versionCode, and exact signing certificate match,
    generates SHA-256 checksums and release notes from CHANGELOG.md, and prepares a
    gitignored Uptodown manual submission bundle under Ready APK\.

    IMPORTANT:
    - Uptodown does NOT provide a public, documented developer upload API.
    - This script NEVER commits, pushes, tags, uploads, or publishes automatically.
    - This script NEVER prints keystore passwords, local.properties, or AdMob IDs.
#>
[CmdletBinding()]
param(
    [switch]$Build,
    [ValidateSet("Release", "Beta")]
    [string]$ReleaseChannel = "Release",
    [string]$ApkPath = "",
    [string]$ExpectedPackageName = "com.ninemoonsmusic.dbmeter",
    [string]$ExpectedCertSha256 = "052a57e5a3f30b9fb73de8ce7b0bc29522cc8ca7b4eaeb29828648497d5159aa",
    [switch]$AllowSameVersionCode,
    [switch]$SkipGitHubVersionCheck
)

$ErrorActionPreference = "Stop"

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
Set-Location $repoRoot

if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $ApkPath = Join-Path $repoRoot "app\build\outputs\apk\release\app-release.apk"
}

if ($Build) {
    if (-not (Test-Path (Join-Path $repoRoot "keystore.properties"))) {
        throw "keystore.properties not found at repo root. Refusing to build Release APK to prevent debug-signing fallback."
    }
    Write-Host "Running unit tests and assembling signed Release APK (-PreleaseChannel=$ReleaseChannel)..."
    & (Join-Path $repoRoot "gradlew.bat") runUnitTests assembleRelease "-PreleaseChannel=$ReleaseChannel" --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) {
        throw "Gradle build/test failed with exit code $LASTEXITCODE."
    }
}

if (-not (Test-Path $ApkPath)) {
    throw "APK not found: $ApkPath"
}

# Locate newest Android SDK build-tools
$buildToolsRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk\build-tools"
if (-not (Test-Path $buildToolsRoot)) {
    throw "Android SDK build-tools not found under $buildToolsRoot"
}
$buildTools = Get-ChildItem $buildToolsRoot -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
$aapt2 = Join-Path $buildTools "aapt2.exe"
$apksigner = Join-Path $buildTools "apksigner.bat"
if (-not (Test-Path $aapt2) -or -not (Test-Path $apksigner)) {
    throw "Missing aapt2.exe or apksigner.bat in $buildTools"
}

# 1. Inspect APK badging metadata
$badgingLines = & $aapt2 dump badging $ApkPath
if ($LASTEXITCODE -ne 0) {
    throw "aapt2 dump badging failed."
}
$badgingText = $badgingLines -join "`n"

$pkgMatch = [regex]::Match($badgingText, "package:\s+name='([^']+)'\s+versionCode='(\d+)'\s+versionName='([^']+)'")
if (-not $pkgMatch.Success) {
    throw "Could not parse package name, versionCode, and versionName from APK."
}
$pkgName = $pkgMatch.Groups[1].Value
$versionCode = [int]$pkgMatch.Groups[2].Value
$versionName = $pkgMatch.Groups[3].Value

$minSdkMatch = [regex]::Match($badgingText, "minSdkVersion:'(\d+)'")
$targetSdkMatch = [regex]::Match($badgingText, "targetSdkVersion:'(\d+)'")
$minSdk = if ($minSdkMatch.Success) { [int]$minSdkMatch.Groups[1].Value } else { 0 }
$targetSdk = if ($targetSdkMatch.Success) { [int]$targetSdkMatch.Groups[1].Value } else { 0 }

if ($pkgName -ne $ExpectedPackageName) {
    throw "Package mismatch. Expected '$ExpectedPackageName', got '$pkgName'."
}
if ($badgingText -match "application-debuggable") {
    throw "SECURITY BLOCK: APK is debuggable! Refusing to package Debug APK."
}

# 2. Enforce monotonically increasing versionCode against published GitHub Releases
$highestPublishedCode = 0
if (-not $SkipGitHubVersionCheck) {
    $ghCmd = Get-Command gh -ErrorAction SilentlyContinue
    if ($ghCmd) {
        $releasesJson = & gh release list --limit 100 --json name,tagName,isDraft
        if ($LASTEXITCODE -eq 0 -and $releasesJson) {
            $releases = $releasesJson | ConvertFrom-Json
            foreach ($r in $releases) {
                if ($r.isDraft) { continue }
                $m = [regex]::Match([string]$r.name, "Build\s+(\d+)")
                if ($m.Success) {
                    $c = [int]$m.Groups[1].Value
                    if ($c -gt $highestPublishedCode) { $highestPublishedCode = $c }
                }
            }
        }
        Write-Host "Highest published GitHub Release versionCode detected: $highestPublishedCode"
        if (-not $AllowSameVersionCode -and $versionCode -le $highestPublishedCode) {
            throw "Version gate failed: versionCode ($versionCode) must be strictly greater than highest published versionCode ($highestPublishedCode). Pass -AllowSameVersionCode for dry-run packaging only."
        }
    } else {
        Write-Warning "gh CLI not found; skipped remote GitHub release versionCode check."
    }
}

# 3. Verify APK signature & exact signing certificate match
$signLines = & $apksigner verify --verbose --print-certs $ApkPath
if ($LASTEXITCODE -ne 0) {
    throw "apksigner verification failed."
}
$signText = $signLines -join "`n"
$certMatch = [regex]::Match($signText, "Signer #1 certificate SHA-256 digest:\s*([0-9a-fA-F]{64})")
if (-not $certMatch.Success) {
    throw "Could not extract Signer #1 SHA-256 certificate digest."
}
$actualCertSha256 = $certMatch.Groups[1].Value.ToLowerInvariant()
$expectedCertLower = $ExpectedCertSha256.ToLowerInvariant()
if ($actualCertSha256 -ne $expectedCertLower) {
    throw "SIGNING CERT MISMATCH! Expected $expectedCertLower, got $actualCertSha256."
}
$dnMatch = [regex]::Match($signText, "Signer #1 certificate DN:\s*(.+)")
$signerDn = if ($dnMatch.Success) { $dnMatch.Groups[1].Value.Trim() } else { "Unknown" }

# 4. Compute SHA-256 and prepare Uptodown submission bundle (gitignored under Ready APK/)
$apkSha256 = (Get-FileHash $ApkPath -Algorithm SHA256).Hash.ToLowerInvariant()
$apkSizeBytes = (Get-Item $ApkPath).Length

if ($ReleaseChannel -eq "Beta") {
    $tagName = "v$versionName-beta.$versionCode"
    $outApkName = "dB-Meter-Sound-Level-v$versionName-Build$versionCode-Beta.apk"
} else {
    $tagName = "v$versionName"
    $outApkName = "dB-Meter-Sound-Level-v$versionName-Build$versionCode-Release.apk"
}

$bundleDir = Join-Path $repoRoot "Ready APK\uptodown-submission-v$versionName-build$versionCode"
if (Test-Path $bundleDir) {
    Remove-Item $bundleDir -Recurse -Force
}
New-Item -ItemType Directory -Path $bundleDir -Force | Out-Null

$bundledApk = Join-Path $bundleDir $outApkName
Copy-Item $ApkPath $bundledApk -Force
"$apkSha256  $outApkName" | Set-Content (Join-Path $bundleDir "SHA256SUMS.txt") -Encoding ascii

# Extract matching release notes from CHANGELOG.md
$changelogPath = Join-Path $repoRoot "CHANGELOG.md"
$changelogSection = ""
if (Test-Path $changelogPath) {
    $lines = Get-Content $changelogPath
    $capturing = $false
    $captured = New-Object System.Collections.Generic.List[string]
    foreach ($line in $lines) {
        if ($line.StartsWith("## [$versionName]")) {
            $capturing = $true
            continue
        }
        if ($capturing -and $line.StartsWith("## [")) {
            break
        }
        if ($capturing) {
            $captured.Add($line)
        }
    }
    $changelogSection = ($captured -join "`n").Trim()
}
if ([string]::IsNullOrWhiteSpace($changelogSection)) {
    $changelogSection = "Verified $ReleaseChannel build for version $versionName (Build $versionCode)."
}

$githubAssetUrl = "https://github.com/Abhirup-Sahoo/db-meter-sound-level/releases/download/$tagName/$outApkName"

$releaseNotes = @"
$changelogSection

### Verification & Checksum

- Package: ``$pkgName``
- Channel: ``$ReleaseChannel``
- Version: ``$versionName`` (``versionCode: $versionCode``)
- Android SDK: ``minSdk $minSdk`` / ``targetSdk $targetSdk``
- Release Asset: ``$outApkName``
- Size: ``$apkSizeBytes`` bytes
- Signing Cert SHA-256: ``$actualCertSha256``
- SHA256: ``$apkSha256``
"@
$releaseNotes | Set-Content (Join-Path $bundleDir "RELEASE_NOTES.md") -Encoding utf8

$metadata = [ordered]@{
    packageName                        = $pkgName
    appName                            = "dB Meter – Sound Level"
    versionName                        = $versionName
    versionCode                        = $versionCode
    highestPublishedVersionCode        = $highestPublishedCode
    releaseChannel                     = $ReleaseChannel
    debuggable                         = $false
    minSdk                             = $minSdk
    targetSdk                          = $targetSdk
    apkFilename                        = $outApkName
    apkSizeBytes                       = $apkSizeBytes
    apkSha256                          = $apkSha256
    signingCertDn                      = $signerDn
    signingCertSha256                  = $actualCertSha256
    githubTag                          = $tagName
    githubReleaseAssetUrl              = $githubAssetUrl
    uptodownOfficialUploadApiAvailable = $false
    submissionMode                     = "manual-console-upload"
    generatedAtUtc                     = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
}
$metadata | ConvertTo-Json -Depth 4 | Set-Content (Join-Path $bundleDir "uptodown-metadata.json") -Encoding utf8

$checklist = @"
# Uptodown Developer Console Submission Checklist

> **Important:** Uptodown does not provide a public, documented developer upload API or CI/CD integration. Submission must be completed manually in the official **Uptodown Developers Console**.

## Verified Release Package
- **APK File:** ``$outApkName``
- **Package Name:** ``$pkgName``
- **Version:** ``$versionName`` (``versionCode: $versionCode``)
- **Channel:** ``$ReleaseChannel``
- **Min / Target SDK:** ``API $minSdk`` / ``API $targetSdk``
- **Size:** ``$apkSizeBytes`` bytes
- **SHA-256:** ``$apkSha256``
- **Signing Cert SHA-256:** ``$actualCertSha256`` (``$signerDn``)
- **Direct GitHub Release Asset URL:** ``$githubAssetUrl``

## Manual Submission Steps
1. Sign in to the official **Uptodown Developers Console** (https://developers.uptodown.com/).
2. Open **Apps** -> locate **dB Meter – Sound Level** (``$pkgName``) -> click **Edit**.
3. Open the **Files** tab -> click **+ Add new version**.
4. Upload ``$outApkName`` from this bundle folder (do **not** upload a Debug APK).
   - Alternatively, for large files or hosted mirrors, Uptodown allows providing a direct file URL once the GitHub Release asset URL above is public and verified.
5. Copy the verified notes from ``RELEASE_NOTES.md``.
6. Verify ``versionCode $versionCode`` is higher than the currently live Uptodown version.
7. Optionally enable **Disable uploads by Uptodown editors** if you want strictly manual release control.
8. Submit for review (Uptodown updates typically go live within ~24 hours).
"@
$checklist | Set-Content (Join-Path $bundleDir "UPTODOWN_SUBMISSION_CHECKLIST.md") -Encoding utf8

Write-Host ""
Write-Host "=== VERIFIED RELEASE PACKAGE READY ==="
Write-Host "Package       : $pkgName"
Write-Host "Version       : $versionName (versionCode: $versionCode)"
Write-Host "Channel       : $ReleaseChannel"
Write-Host "Debuggable    : False"
Write-Host "Cert SHA-256  : $actualCertSha256 (MATCH)"
Write-Host "APK SHA-256   : $apkSha256"
Write-Host "Size (bytes)  : $apkSizeBytes"
Write-Host "Bundle Folder : $bundleDir"
Write-Host "Uptodown API  : NOT AVAILABLE (manual Developers Console submission required)"
Write-Host "Published     : NO (no commit, push, upload, or submission performed)"
