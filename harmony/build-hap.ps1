param([string]$DevEco = "C:\Program Files\Huawei\DevEco Studio")
$ErrorActionPreference = "Stop"
$hvigor = "$DevEco\tools\hvigor\bin\hvigorw.bat"
if (-not (Test-Path $hvigor)) { throw "找不到 hvigorw：$hvigor（先装 DevEco Studio，或用 -DevEco 指定路径）" }
$env:JAVA_HOME = "$DevEco\jbr"
$env:DEVECO_SDK_HOME = "$DevEco\sdk"
$env:PATH = "C:\Windows\System32;C:\Windows;$DevEco\jbr\bin;$DevEco\tools\node;$DevEco\tools\ohpm\bin;$DevEco\tools\hvigor\bin;$env:PATH"
Set-Location $PSScriptRoot
& $hvigor --mode module -p product=default -p buildMode=release assembleHap --no-daemon
if ($LASTEXITCODE -ne 0) { throw "hvigor 构建失败，详细日志见 harmony\.hvigor\outputs\build-logs\build.log" }
$hap = Get-ChildItem "$PSScriptRoot\entry\build\default\outputs" -Recurse -Filter *.hap | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $hap) { throw "没找到构建产物 hap" }
$out = "$PSScriptRoot\..\release"
New-Item -ItemType Directory -Force $out | Out-Null
Copy-Item $hap.FullName "$out\WenFanCloud-harmony.hap" -Force
Write-Host "已生成 $out\WenFanCloud-harmony.hap（$([math]::Round($hap.Length/1KB)) KB，签名状态见文件名）"