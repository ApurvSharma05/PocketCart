param([string]$Serial, [string]$Adb)
$ErrorActionPreference = 'Stop'
if (!$Adb) {
    $Adb = @($env:ADB_PATH, "$env:ANDROID_HOME\platform-tools\adb.exe", "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe") |
        Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
    if (!$Adb) { $Adb = (Get-Command adb.exe).Source }
}
$apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (!(Test-Path $apk)) { throw 'Run build.ps1 first' }
$target = @()
if ($Serial) { $target = @('-s', $Serial) }
& $Adb @target install -r $apk
if ($LASTEXITCODE) { throw 'Install failed. Check adb devices -l and USB approval.' }
& $Adb @target shell am start -W -n local.pocketcart/.MainActivity
if ($LASTEXITCODE) { throw 'Launch failed' }
