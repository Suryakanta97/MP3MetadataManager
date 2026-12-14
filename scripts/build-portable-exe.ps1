# Builds a standalone portable Windows folder (no WiX Toolset required)
$ErrorActionPreference = "Stop"

mvn clean package

$InputDir = "target/jpackage-input"
$OutputDir = "target/portable"
New-Item -ItemType Directory -Force -Path $InputDir | Out-Null
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
Copy-Item "target/mp3-metadata-manager-2.0.0-all.jar" "$InputDir/" -Force

jpackage `
  --type app-image `
  --name "MP3MetadataManager" `
  --app-version "2.0.0" `
  --input $InputDir `
  --main-jar "mp3-metadata-manager-2.0.0-all.jar" `
  --main-class "com.example.mp3manager.Launcher" `
  --dest $OutputDir

Write-Host "Portable Windows EXE ready at: $OutputDir/MP3MetadataManager/MP3MetadataManager.exe" -ForegroundColor Green
