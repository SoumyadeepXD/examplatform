param(
    [string]$ServerUrl = "http://localhost:8080",
    [string]$AppVersion = "1.0.0"
)

$ErrorActionPreference = "Stop"

Write-Host "Configuring server.url = $ServerUrl"
$propsPath = "client\src\main\resources\client.properties"
(Get-Content $propsPath) -replace '^server\.url=.*', "server.url=$ServerUrl" | Set-Content $propsPath

Write-Host "Building Maven modules..."
.\mvnw.cmd clean package -DskipTests
.\mvnw.cmd -pl client dependency:copy-dependencies -DoutputDirectory=target\jpackage-input

New-Item -ItemType Directory -Force -Path "client\target\jpackage-input" | Out-Null
Copy-Item "client\target\client-0.1.0-SNAPSHOT.jar" "client\target\jpackage-input\" -Force
Copy-Item "common\target\common-0.1.0-SNAPSHOT.jar" "client\target\jpackage-input\" -Force

if (Test-Path "dist") {
    Remove-Item -Recurse -Force "dist"
}

Write-Host "Packaging Windows .exe installer with jpackage..."
jpackage `
  --type exe `
  --name "AegisShield" `
  --app-version $AppVersion `
  --vendor "Aegis Exam Platform" `
  --description "Aegis Shield Secure Exam Client" `
  --input "client\target\jpackage-input" `
  --main-jar "client-0.1.0-SNAPSHOT.jar" `
  --main-class "com.clgexam.client.Launcher" `
  --win-dir-chooser `
  --win-shortcut `
  --win-menu `
  --dest "dist"

Write-Host "Done! Installer created in dist\AegisShield-$AppVersion.exe"
