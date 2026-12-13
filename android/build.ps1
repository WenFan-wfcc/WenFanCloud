param([string]$Sdk = "$PSScriptRoot\..\build\android-sdk")
$ErrorActionPreference = "Stop"
$jp = "C:\Users\Administrator\AppData\Local\Programs\Microsoft\jdk-25.0.3.9-hotspot"
$env:JAVA_HOME = $jp
$java = "$jp\bin\java.exe"
$javac = "C:\Program Files\Java\jdk-9.0.4\bin\javac.exe"
if (-not (Test-Path $javac)) { $javac = "$jp\bin\javac.exe" }
$androidJar = (Get-ChildItem "$Sdk\platform" -Recurse -Filter android.jar | Select-Object -First 1).FullName
$bt = (Get-ChildItem "$Sdk\bt" -Directory | Select-Object -First 1).FullName
$app = "$PSScriptRoot\app"
$out = "$PSScriptRoot\..\build\android"
New-Item -ItemType Directory -Force "$out\classes", "$out\dex" | Out-Null
Remove-Item "$out\dex\*" -Force -ErrorAction SilentlyContinue

Write-Host "1/5 javac"
$src = Get-ChildItem "$app\src" -Recurse -Filter *.java | ForEach-Object FullName
& $javac -encoding UTF-8 -nowarn -source 8 -target 8 -bootclasspath $androidJar -d "$out\classes" $src 2>&1 | Where-Object { $_ -notmatch "警告|warning|bootstrap" }
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "2/5 d8"
$classes = (Get-ChildItem "$out\classes" -Recurse -Filter *.class | ForEach-Object FullName)
& $java -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --release --min-api 24 --lib $androidJar --output "$out\dex" $classes
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "3/5 aapt2"
& "$bt\aapt2.exe" compile --dir "$app\res" -o "$out\res.zip"
& "$bt\aapt2.exe" link -o "$out\base.apk" -I $androidJar --manifest "$app\AndroidManifest.xml" -R "$out\res.zip" --min-sdk-version 24 --target-sdk-version 34 --version-code 4 --version-name "1.3.0" --auto-add-overlay
if ($LASTEXITCODE -ne 0) { throw "aapt2 failed" }

Write-Host "4/5 pack dex"
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$out\base.apk", "Update")
$existing = $zip.GetEntry("classes.dex")
if ($existing) { $existing.Delete() }
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$out\dex\classes.dex", "classes.dex") | Out-Null
$zip.Dispose()

Write-Host "5/5 align + sign"
& "$bt\zipalign.exe" -f -p 4 "$out\base.apk" "$out\aligned.apk"
$ks = "$PSScriptRoot\wenfan.jks"
if (-not (Test-Path $ks)) {
  & "$jp\bin\keytool.exe" -genkeypair -keystore $ks -alias wenfan -storepass wenfan123456 -keypass wenfan123456 -keyalg RSA -keysize 2048 -validity 10950 -dname "CN=WenFan Cloud,OU=Home,O=MCWenFan,L=Binzhou,ST=Shandong,C=CN" | Out-Null
}
& $java -jar "$bt\lib\apksigner.jar" sign --ks $ks --ks-pass pass:wenfan123456 --key-pass pass:wenfan123456 --ks-key-alias wenfan --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --min-sdk-version 24 --out "$PSScriptRoot\..\release\WenFanCloud-android.apk" "$out\aligned.apk"
& $java -jar "$bt\lib\apksigner.jar" verify --print-certs "$PSScriptRoot\..\release\WenFanCloud-android.apk"
Get-Item "$PSScriptRoot\..\release\WenFanCloud-android.apk" | Select-Object Name, @{n = "MB"; e = { [math]::Round($_.Length / 1MB, 2) }}