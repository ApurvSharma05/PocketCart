$ErrorActionPreference = 'Stop'
$tools = Join-Path $env:LOCALAPPDATA 'PocketCartTools'
if (!$env:JAVA_HOME -and (Test-Path "$tools\jdk-21.0.13.1+2")) {
    $env:JAVA_HOME = "$tools\jdk-21.0.13.1+2"
}
if (!$env:ANDROID_HOME -and (Test-Path "$tools\platforms\android-35")) {
    $env:ANDROID_HOME = $tools
}
Push-Location $PSScriptRoot
try {
    & .\gradlew.bat --no-daemon testDebugUnitTest assembleDebug
    if ($LASTEXITCODE) { throw 'Gradle failed' }
    Get-Item app\build\outputs\apk\debug\app-debug.apk
} finally { Pop-Location }
