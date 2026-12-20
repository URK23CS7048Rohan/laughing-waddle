# Builds MangalsControl.apk using only the Android SDK command-line tools (no Gradle / Android Studio).
# Run from PowerShell:  .\build.ps1

$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$bt  = "$sdk\build-tools\36.0.0"
$jar = "$sdk\platforms\android-35\android.jar"

function Check($step) {
    if ($LASTEXITCODE -ne 0) { Write-Host "FAILED: $step" -ForegroundColor Red; exit 1 }
}

Set-Location $PSScriptRoot
if (Test-Path build) { Remove-Item build -Recurse -Force }
New-Item -ItemType Directory build\gen, build\classes, build\dex | Out-Null

Write-Host "1/6 Resources"
& "$bt\aapt2.exe" compile --dir res -o build\res.zip; Check "aapt2 compile"
& "$bt\aapt2.exe" link -I $jar --manifest AndroidManifest.xml --java build\gen `
    --min-sdk-version 21 --target-sdk-version 35 --version-code 3 --version-name 1.2 `
    -o build\unsigned.apk build\res.zip; Check "aapt2 link"

Write-Host "2/6 Compile Java"
$src = Get-ChildItem src, build\gen -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac --release 11 -encoding UTF-8 -nowarn -cp $jar -d build\classes $src; Check "javac"

Write-Host "3/6 Convert to Android bytecode"
$classes = Get-ChildItem build\classes -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --release --min-api 21 --lib $jar --output build\dex $classes; Check "d8"

Write-Host "4/6 Package"
Push-Location build\dex
& "$bt\aapt.exe" add ..\unsigned.apk classes.dex | Out-Null; $code = $LASTEXITCODE
Pop-Location
$LASTEXITCODE = $code; Check "aapt add"
& "$bt\zipalign.exe" -f -p 4 build\unsigned.apk build\aligned.apk; Check "zipalign"

Write-Host "5/6 Signing key"
# Keep dadu.keystore safe: future versions must be signed with the same key to install as updates.
if (-not (Test-Path dadu.keystore)) {
    keytool -genkeypair -keystore dadu.keystore -alias dadu -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass dadu1234 -keypass dadu1234 -dname "CN=Dadu DVD Remote" 2>$null; Check "keytool"
}

Write-Host "6/6 Sign"
& "$bt\apksigner.bat" sign --ks dadu.keystore --ks-pass pass:dadu1234 --out MangalsControl.apk build\aligned.apk; Check "apksigner"

Write-Host "Done: $PSScriptRoot\MangalsControl.apk" -ForegroundColor Green
