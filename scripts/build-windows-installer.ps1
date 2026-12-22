param(
    [string]$ServerUrl = "http://localhost:8080",
    [string]$AppVersion = "1.0.0"
)

$ErrorActionPreference = "Stop"

Write-Host "Configuring server.url = $ServerUrl"
$propsPath = "client\src\main\resources\client.properties"
(Get-Content $propsPath) -replace '^server\.url=.*', "server.url=$ServerUrl" | Set-Content $propsPath

$inputDir = Join-Path (Get-Location).Path "jpackage-input"
if (Test-Path $inputDir) {
    Remove-Item -Recurse -Force $inputDir
}
New-Item -ItemType Directory -Force -Path $inputDir | Out-Null

Write-Host "Building Maven modules..."
.\mvnw.cmd clean install -DskipTests
.\mvnw.cmd -pl client dependency:copy-dependencies -DoutputDirectory="$inputDir"

Copy-Item "client\target\client-0.1.0-SNAPSHOT.jar" "$inputDir\" -Force
Copy-Item "common\target\common-0.1.0-SNAPSHOT.jar" "$inputDir\" -Force

$jarCount = (Get-ChildItem $inputDir -Filter *.jar).Count
Write-Host "Total JARs in jpackage input: $jarCount"
if ($jarCount -lt 10) {
    throw "Expected dependency JARs in $inputDir, but found only $jarCount."
}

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
  --input "$inputDir" `
  --main-jar "client-0.1.0-SNAPSHOT.jar" `
  --main-class "com.clgexam.client.Launcher" `
  --win-dir-chooser `
  --win-shortcut `
  --win-menu `
  --dest "dist"

Write-Host "Done! Installer created in dist\AegisShield-$AppVersion.exe"
