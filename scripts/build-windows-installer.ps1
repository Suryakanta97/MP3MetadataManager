# Windows EXE & Portable App-Image Packaging Script using JDK 21 jpackage
# Prerequisites: JDK 21 (with jpackage on PATH), Apache Maven 3.9+, and WiX Toolset 3.11+ (for .exe installer)

$ErrorActionPreference = "Stop"

Write-Host "1. Building shaded JAR and copying dependencies via Maven..." -ForegroundColor Cyan
mvn clean package

$AppName = "MP3MetadataManager"
$AppVersion = "2.0.0"
$MainJar = "mp3-metadata-manager-2.0.0-all.jar"
$MainClass = "com.example.mp3manager.Launcher"
$InputDir = "target/jpackage-input"
$OutputDir = "target/installer"

New-Item -ItemType Directory -Force -Path $InputDir | Out-Null
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
Copy-Item "target/$MainJar" "$InputDir/$MainJar" -Force

Write-Host "2. Building standalone Windows EXE installer with jpackage..." -ForegroundColor Cyan
jpackage `
  --type exe `
  --name $AppName `
  --app-version $AppVersion `
  --vendor "MP3 Metadata Manager" `
  --description "Windows Desktop MP3 Metadata, Artwork & File Properties Manager" `
  --input $InputDir `
  --main-jar $MainJar `
  --main-class $MainClass `
  --dest $OutputDir `
  --win-dir-chooser `
  --win-menu `
  --win-shortcut

Write-Host "Done! Installer created in: $OutputDir" -ForegroundColor Green
