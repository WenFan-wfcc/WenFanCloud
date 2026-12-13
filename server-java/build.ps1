param(
  [string]$Jdk = "C:\Users\Administrator\AppData\Local\Programs\Microsoft\jdk-25.0.3.9-hotspot",
  [string]$Wix = "",
  [string]$Nsis = ""
)
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$out = "$root\build"
$env:JAVA_HOME = $Jdk
New-Item -ItemType Directory -Force "$out\classes", "$out\dist", "$root\release" | Out-Null

Write-Host "[1/4] javac"
$src = (Get-ChildItem "$PSScriptRoot\src\wfcloud\*.java").FullName
& "$Jdk\bin\javac.exe" -encoding UTF-8 -d "$out\classes" $src
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[2/4] jar"
"Main-Class: wfcloud.Main`r`n" | Set-Content -LiteralPath "$out\manifest.txt" -Encoding ASCII -NoNewline
& "$Jdk\bin\jar.exe" --create --file "$out\dist\wenfancloud.jar" --manifest "$out\manifest.txt" -C "$out\classes" .
Copy-Item "$out\dist\wenfancloud.jar" "$root\release\wenfancloud.jar" -Force

Write-Host "[3/4] jpackage app-image"
if (Test-Path "$out\appimage") { Remove-Item "$out\appimage" -Recurse -Force }
& "$Jdk\bin\jpackage.exe" --type app-image --name WenFanCloud --app-version 1.3.0 `
  --input "$out\dist" --main-jar wenfancloud.jar --main-class wfcloud.Main `
  --icon "$out\app.ico" --dest "$out\appimage" --vendor "MCWenFan" `
  --description "文凡云 · 家庭云局域网同步" `
  --add-modules java.base,java.desktop,jdk.httpserver,java.logging,jdk.unsupported `
  --java-options "-Xmx256m" --java-options "-Dfile.encoding=UTF-8"
if ($LASTEXITCODE -ne 0) { throw "jpackage app-image failed" }
if (Get-Command Compress-Archive -ErrorAction SilentlyContinue) {
  Compress-Archive -Path "$out\appimage\WenFanCloud\*" -DestinationPath "$root\release\WenFanCloud-Portable-1.3.0.zip" -Force
}

if ($Nsis -and (Test-Path $Nsis)) {
  Write-Host "[4/4] NSIS installer"
  & $Nsis "$PSScriptRoot\..\installer\installer.nsi"
} elseif ($Wix) {
  Write-Host "[4/4] MSI via WiX"
  $env:PATH = "$env:PATH;$Wix"
  & "$Jdk\bin\jpackage.exe" --type msi --name WenFanCloud --app-version 1.3.0 `
    --app-image "$out\appimage\WenFanCloud" --icon "$out\app.ico" --dest "$root\release" `
    --vendor "MCWenFan" --win-dir-chooser --win-menu --win-shortcut --win-per-machine
} else {
  Write-Host "[4/4] 跳过安装包（未提供 NSIS 或 WiX 路径）"
}
Write-Host "完成，产物在 $root\release"