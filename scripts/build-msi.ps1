# Baut den Windows-Installer (MSI) aus dem jpackage-App-Ordner mit WiX 3 – ohne Custom-Action-DLLs.
# Voraussetzung: ./gradlew :app-desktop:createDistributable. Ausgabe: app-desktop/build/compose/binaries/main/msi/C0rePlayer-<version>.msi
# WiX-Binärdateien sind per SHA-256 festgeschrieben.
param(
    # Nur fuer den Updater-Test: abweichende Version/Ausgabe (z. B. -Version 99.0.0 -OutDir build/update-release).
    [string]$Version = "",
    [string]$OutDir = ""
)
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

$wixUrl = "https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip"
$wixSha = "6ac824e1642d6f7277d0ed7ea09411a508f6116ba6fae0aa5f2c7daa2ff43d31"
$work = Join-Path ($env:RUNNER_TEMP ?? "build") "c0re-msi"
$appDir = (Resolve-Path "app-desktop/build/compose/binaries/main/app/C0rePlayer").Path
# Achtung: PowerShell-Variablen sind nicht case-sensitiv ($Version == $version) – Parameter nur bei Bedarf ersetzen.
if (-not $Version) {
    $Version = [regex]::Match((Get-Content app-mobile/build.gradle.kts -Raw), 'versionName\s*=\s*"([0-9]+\.[0-9]+\.[0-9]+)"').Groups[1].Value
}
if (-not $version) { throw "versionName nicht gefunden" }

Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force "$work/wix", "$work/obj" | Out-Null
Invoke-WebRequest -Uri $wixUrl -OutFile "$work/wix.zip"
$actual = (Get-FileHash "$work/wix.zip" -Algorithm SHA256).Hash.ToLower()
if ($actual -ne $wixSha) { throw "WiX-Prüfsumme falsch: $actual" }
Expand-Archive "$work/wix.zip" -DestinationPath "$work/wix"
$wix = "$work/wix"

& "$wix/heat.exe" dir $appDir -nologo -cg AppFiles -dr INSTALLDIR -srd -sreg -scom -gg -var var.AppDir -out "$work/files.wxs"
if ($LASTEXITCODE -ne 0) { throw "heat fehlgeschlagen" }
& "$wix/candle.exe" -nologo -arch x64 "-dVersion=$version" "-dAppDir=$appDir" "-dIconFile=$((Resolve-Path app-desktop/icons/c0replayer.ico).Path)" `
    -out "$work/obj/" app-desktop/installer/C0rePlayer.wxs "$work/files.wxs"
if ($LASTEXITCODE -ne 0) { throw "candle fehlgeschlagen" }
$outDir = if ($OutDir) { $OutDir } else { "app-desktop/build/compose/binaries/main/msi" }
Remove-Item -Recurse -Force $outDir -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $outDir | Out-Null
# -sval: Per-User-Installationen lösen bekannte ICE-Warnungen (ICE38/64/91) aus, die zur Laufzeit keine Rolle spielen.
& "$wix/light.exe" -nologo -sval -spdb -out "$outDir/C0rePlayer-$version.msi" "$work/obj/C0rePlayer.wixobj" "$work/obj/files.wixobj"
if ($LASTEXITCODE -ne 0) { throw "light fehlgeschlagen" }
Get-ChildItem $outDir | Format-Table Name, Length
