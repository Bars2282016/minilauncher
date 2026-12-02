# Minimal Android launcher build without Gradle:
#   aapt2 compile -> aapt2 link -> javac -> d8 -> zip dex -> zipalign -> apksigner
# Keep this file ASCII-only: PowerShell 5.1 reads .ps1 as ANSI and breaks on Cyrillic.
param(
    [string]$Sdk = "C:\Android\Sdk",
    [string]$BuildTools = "35.0.0",
    [string]$Platform = "android-34",
    [string]$Jdk = "",
    [int]$VersionCode = 1,
    [string]$VersionName = "1.0",
    # Release signing: -Release -Keystore <path.jks> -StorePass <pass>
    # (or set MINILAUNCHER_KEYSTORE_PASS in the environment)
    [switch]$Release,
    [switch]$Minify,
    [string]$Keystore = "",
    [string]$StorePass = $env:MINILAUNCHER_KEYSTORE_PASS,
    [string]$KeyAlias = "minilauncher"
)

$ErrorActionPreference = "Stop"

$root  = $PSScriptRoot
$build = Join-Path $root "build"
$dist  = Join-Path $root "dist"

if (-not $Jdk) {
    $Jdk = (Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -Filter "jdk-17*" -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending | Select-Object -First 1).FullName
}
if (-not $Jdk) { throw "JDK 17 not found. Pass -Jdk <path>." }

$bt         = Join-Path $Sdk "build-tools\$BuildTools"
$javac      = Join-Path $Jdk "bin\javac.exe"
$javaExe    = Join-Path $Jdk "bin\java.exe"
$keytool    = Join-Path $Jdk "bin\keytool.exe"
$aapt2      = Join-Path $bt  "aapt2.exe"
$d8         = Join-Path $bt  "d8.bat"
$zipalign   = Join-Path $bt  "zipalign.exe"
$apksigner  = Join-Path $bt  "apksigner.bat"
$androidJar = Join-Path $Sdk "platforms\$Platform\android.jar"

foreach ($tool in @($javac, $keytool, $aapt2, $d8, $zipalign, $apksigner, $androidJar)) {
    if (-not (Test-Path $tool)) { throw "Not found: $tool" }
}

$env:JAVA_HOME = $Jdk
$env:PATH = "$($Jdk)\bin;$bt;" + $env:PATH

Write-Host "JDK: $Jdk"
Write-Host "SDK: $Sdk ($BuildTools / $Platform)"

Remove-Item $build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Path $build, (Join-Path $build "gen"), (Join-Path $build "classes"), (Join-Path $build "dex") | Out-Null
New-Item -ItemType Directory -Path $dist -Force | Out-Null

Write-Host "1/6 aapt2 compile"
& $aapt2 compile --dir (Join-Path $root "res") -o (Join-Path $build "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed: $LASTEXITCODE" }

Write-Host "2/6 aapt2 link"
& $aapt2 link -o (Join-Path $build "base.apk") -I $androidJar --manifest (Join-Path $root "AndroidManifest.xml") `
    -R (Join-Path $build "res.zip") --java (Join-Path $build "gen") `
    --min-sdk-version 23 --target-sdk-version 34 `
    --version-code $VersionCode --version-name $VersionName --auto-add-overlay
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed: $LASTEXITCODE" }

Write-Host "3/6 javac"
$sources  = @(Get-ChildItem (Join-Path $root "src") -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$sources += @(Get-ChildItem (Join-Path $build "gen") -Recurse -Filter *.java | ForEach-Object { $_.FullName })
# javac writes notes to stderr; with ErrorActionPreference=Stop PowerShell 5.1
# turns them into a terminating error, so run javac with Continue and check the exit code.
$eap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
& $javac -encoding UTF-8 --release 8 -classpath $androidJar -d (Join-Path $build "classes") $sources
$javacExit = $LASTEXITCODE
$ErrorActionPreference = $eap
if ($javacExit -ne 0) { throw "javac failed: $javacExit" }

Write-Host "4/6 dex"
# d8/r8 take jars/zips or .class files, not a bare directory.
$classesZip = Join-Path $build "classes.zip"
Compress-Archive -Path (Join-Path $build "classes\*") -DestinationPath $classesZip -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem

if ($Minify) {
    Write-Host "      R8: shrink, keep names"
    $r8Jar = Join-Path $bt "lib\d8.jar"
    if (-not (Test-Path $r8Jar)) { throw "Not found: $r8Jar" }
    $rules = Join-Path $build "r8-rules.pro"

    # Activities are instantiated by the framework, so R8 must keep them as roots.
    # -dontobfuscate: shrinking saves the same 4 KB of APK, but stack traces stay readable.
    $ruleLines = @(
        "-dontobfuscate",
        "-keep class io.github.bars2282016.minilauncher.MainActivity { *; }",
        "-keep class io.github.bars2282016.minilauncher.SettingsActivity { *; }"
    )
    Set-Content -Path $rules -Value $ruleLines -Encoding ASCII

    $r8Zip = Join-Path $build "r8.zip"
    & $javaExe -cp $r8Jar com.android.tools.r8.R8 --release --min-api 23 `
        --lib $androidJar --pg-conf $rules --output $r8Zip $classesZip
    if ($LASTEXITCODE -ne 0) { throw "R8 failed: $LASTEXITCODE" }

    $r8In = [System.IO.Compression.ZipFile]::OpenRead($r8Zip)
    try {
        $dexEntry = $r8In.GetEntry("classes.dex")
        if (-not $dexEntry) { throw "R8 output has no classes.dex" }
        [System.IO.Compression.ZipFileExtensions]::ExtractToFile(
            $dexEntry, (Join-Path $build "dex\classes.dex"), $true)
    } finally {
        $r8In.Dispose()
    }
} else {
    & $d8 --lib $androidJar --min-api 23 --output (Join-Path $build "dex") $classesZip
    if ($LASTEXITCODE -ne 0) { throw "d8 failed: $LASTEXITCODE" }
}

Write-Host "5/6 pack dex + zipalign"
Add-Type -AssemblyName System.IO.Compression.FileSystem
$baseApk = Join-Path $build "base.apk"
$dexFile = Join-Path $build "dex\classes.dex"
$zip = [System.IO.Compression.ZipFile]::Open($baseApk, "Update")
try {
    $null = [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
        $zip, $dexFile, "classes.dex", [System.IO.Compression.CompressionLevel]::Optimal)
} finally {
    $zip.Dispose()
}

& $zipalign -f 4 $baseApk (Join-Path $build "aligned.apk")
if ($LASTEXITCODE -ne 0) { throw "zipalign failed: $LASTEXITCODE" }

Write-Host "6/6 sign"
if ($Release) {
    if (-not $Keystore) { throw "Release build: pass -Keystore <path to .jks>." }
    if (-not $StorePass) { throw "Release build: pass -StorePass <password> or set MINILAUNCHER_KEYSTORE_PASS." }
    if (-not (Test-Path $Keystore)) { throw "Keystore not found: $Keystore" }

    $apk = Join-Path $dist "minilauncher-release.apk"
    & $apksigner sign --ks $Keystore --ks-pass "pass:$StorePass" --key-pass "pass:$StorePass" `
        --ks-key-alias $KeyAlias --v4-signing-enabled false --out $apk (Join-Path $build "aligned.apk")
    if ($LASTEXITCODE -ne 0) { throw "apksigner failed: $LASTEXITCODE" }
} else {
    $ks = Join-Path $root "debug.keystore"
    if (-not (Test-Path $ks)) {
        & $keytool -genkeypair -keystore $ks -storepass android -keypass android `
            -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 `
            -dname "CN=Android Debug,O=Android,C=US"
        if ($LASTEXITCODE -ne 0) { throw "keytool failed: $LASTEXITCODE" }
    }

    $apk = Join-Path $dist "minilauncher-debug.apk"
    & $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android `
        --ks-key-alias androiddebugkey --v4-signing-enabled false --out $apk (Join-Path $build "aligned.apk")
    if ($LASTEXITCODE -ne 0) { throw "apksigner failed: $LASTEXITCODE" }
}

& $apksigner verify --print-certs $apk | Select-Object -First 3

$size = (Get-Item $apk).Length
Write-Host ("DONE: {0} ({1:N0} bytes, {2:N1} KB)" -f $apk, $size, ($size / 1KB))
