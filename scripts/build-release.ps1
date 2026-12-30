# Manual release build (no Gradle downloads): aapt2 + javac + d8 + zipalign + apksigner.
# Requires JDK 17 and Android SDK build-tools 35.0.0 / platform android-35.
# Signing: uses release.keystore in the project root (gitignored). If absent, generates
# one and writes credentials to ..\agents\state\bf-keystore-credentials.txt when present,
# otherwise next to the keystore as release-keystore-credentials.txt (also gitignored).
$ErrorActionPreference = 'Stop'
function Check($name){ if($LASTEXITCODE -ne 0){ throw "$name failed exit=$LASTEXITCODE" } }
$proj = Split-Path $PSScriptRoot -Parent
$sdk = if (Test-Path 'F:\AndroidStack\sdk\build-tools\35.0.0\apksigner.bat') { 'F:\AndroidStack\sdk' } elseif ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { 'F:\AndroidStack\sdk' }
$bt = "$sdk\build-tools\35.0.0"; $jar = "$sdk\platforms\android-35\android.jar"
$jdk = if (Test-Path 'F:\AndroidStack\jdk\bin\javac.exe') { 'F:\AndroidStack\jdk\bin' } elseif ($env:JAVA_HOME) { "$env:JAVA_HOME\bin" } else { 'F:\AndroidStack\jdk\bin' }
$env:JAVA_HOME = Split-Path $jdk -Parent
$work = "$proj\build-manual"
Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force "$work\res","$work\gen","$work\classes","$work\dex" | Out-Null
& "$bt\aapt2.exe" compile --dir "$proj\app\src\main\res" -o "$work\res\res.zip"
Check "build step"
& "$bt\aapt2.exe" link -o "$work\unsigned.apk" -I $jar --manifest "$proj\app\src\main\AndroidManifest.xml" --java "$work\gen" --min-sdk-version 26 --target-sdk-version 35 --version-code 4 --version-name 1.3.0 "$work\res\res.zip"
Check "build step"
$sources = Get-ChildItem -Recurse "$proj\app\src\main\java","$work\gen" -Filter *.java | ForEach-Object { $_.FullName }
& "$jdk\javac.exe" -encoding UTF-8 -source 17 -target 17 -cp $jar -d "$work\classes" $sources
Check "build step"
$classes = Get-ChildItem -Recurse "$work\classes" -Filter *.class | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --release --lib $jar --min-api 26 --output "$work\dex" $classes
Check "build step"
Push-Location "$work\dex"; & "$bt\aapt.exe" add "$work\unsigned.apk" classes.dex; Pop-Location
& "$bt\zipalign.exe" -f -p 4 "$work\unsigned.apk" "$work\aligned.apk"
Check "build step"
$ks = "$proj\release.keystore"
$cred = if (Test-Path "$proj\..\agents\state") { "$proj\..\agents\state\bf-keystore-credentials.txt" } else { "$proj\release-keystore-credentials.txt" }
if (-not (Test-Path $ks)) {
  $pass = -join ((48..57)+(65..90)+(97..122) | Get-Random -Count 32 | ForEach-Object { [char]$_ })
  "keystore=$ks`nalias=batteryforge`npassword=$pass" | Out-File $cred -Encoding ascii
  & "$jdk\keytool.exe" -genkeypair -keystore $ks -alias batteryforge -keyalg RSA -keysize 2048 -validity 10000 -storepass $pass -keypass $pass -dname "CN=Michael Fedorovsky, O=BatteryForge, C=IL"
}
$pass = (Get-Content $cred | Where-Object { $_ -like 'password=*' }).Substring(9)
$out = "$proj\BatteryForge-1.3.0.apk"
& "$bt\apksigner.bat" sign --ks $ks --ks-key-alias batteryforge --ks-pass "pass:$pass" --key-pass "pass:$pass" --out $out "$work\aligned.apk"
Check "build step"
& "$bt\apksigner.bat" verify --verbose --print-certs $out
Check "build step"
Write-Output "APK $out $((Get-Item $out).Length) bytes"
$sha=[System.Security.Cryptography.SHA256]::Create(); $fs=[System.IO.File]::OpenRead($out); $hash=([System.BitConverter]::ToString($sha.ComputeHash($fs))).Replace('-','').ToLower(); $fs.Close(); Write-Output "SHA256 $hash"
