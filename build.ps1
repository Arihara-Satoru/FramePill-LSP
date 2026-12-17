param([switch]$Unsigned)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot
$b="$env:ANDROID_HOME/build-tools/36.0.0"
$a="$env:ANDROID_HOME/platforms/android-35/android.jar"
New-Item -ItemType Directory -Force build/classes | Out-Null
if (!(Test-Path build/api.jar)) { curl.exe -fLsS https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar -o build/api.jar }
if ((Get-FileHash build/api.jar).Hash -ne 'F48C635F1C7469FDEC0E00AD2EA0B7A6B2F5B55065784A35B7CA3A84615E8E25') {throw 'Unexpected API jar'}
javac -encoding UTF-8 --release 11 -classpath "$a;build/api.jar" -d build/classes Entry.java Replay.java Buffer10.java
java -ea -cp build/classes dev.framepill.lsp.Buffer10
jar cf build/app.jar -C build/classes .
& "$b/d8.bat" --min-api 29 --lib $a --classpath build/api.jar --output build build/app.jar
& "$b/aapt2.exe" link -A assets -I $a --manifest AndroidManifest.xml -o build/base.apk
jar uf build/base.apk -C build classes.dex
& "$b/zipalign.exe" -f 4 build/base.apk build/aligned.apk
if ($Unsigned) { return }
if (!(Test-Path build/test.jks)) { keytool -genkeypair -alias test -keystore build/test.jks -storepass android -keypass android -keyalg RSA -validity 10000 -dname CN=FramePill }
& "$b/apksigner.bat" sign --ks build/test.jks --ks-pass pass:android --out FramePill-LSP.apk build/aligned.apk
& "$b/apksigner.bat" verify --verbose FramePill-LSP.apk
