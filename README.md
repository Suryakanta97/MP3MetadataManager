# MP3 Metadata Manager — Complete Edition (All Milestones)

A full-featured offline Windows desktop application built with **Java 21**, **JavaFX**, **Maven**, **jaudiotagger**, **Java NIO**, and **SQLite** for scanning folders recursively and managing MP3 ID3 metadata, album artwork, filenames, and Windows file-system timestamps in bulk or individually.

## Complete Feature Matrix

| Category | Capabilities Included |
|---|---|
| **Folder & Scanning** | Folder browser, optional recursive subfolder scan, instant live table filter, corrupted-file skipping without halting batch runs |
| **Basic & Music Info** | Title, Artist, Album, Album Artist, Genre, Year, Track Number, Disc Number |
| **Description, Copyright & Licence** | Comment, Lyrics, Composer, Copyright, Publisher, Record Label, License Information (`CUSTOM1`), License URL |
| **Identification & ID3 Versions** | ISRC, Encoder, Original Artist; read & convert between **ID3v1**, **ID3v2.3**, **ID3v2.4**, or **Both ID3v1 + ID3v2.3** |
| **Album Artwork** | Embedded front/album cover preview, bulk set/replace Front Cover (JPG/PNG), or bulk remove artwork |
| **File Properties (Java NIO)** | Bulk rename via placeholders (`{artist} - {album} - {track} - {title}`), update Windows **Creation Date** & **Modified Date**, or preserve original modified timestamps |
| **Productivity & Safety** | Direct inline table editing, Copy Tags from Selected Row, Parse Tags from Filename, Auto-Title from Filename, Bulk Find & Replace, Remove Empty/Unwanted Fields, Preview Changes dialog before saving, `.mp3.bak` backups, SQLite audit log & reusable presets, full CSV report export |
| **Windows Packaging** | PowerShell `jpackage` scripts for standalone Windows `.exe` installer and portable `.exe` app-image |

## Requirements
- Windows 10 or Windows 11 (64-bit)
- Java JDK 21 (`java -version`)
- Apache Maven 3.9+ (`mvn -version`)
- Optional (for `.exe` installer packaging): WiX Toolset 3.11+ on PATH

## Quick Start (Run from Source)
1. Extract the ZIP archive and open PowerShell inside the `MP3MetadataManager-Complete` folder.
2. Run:
   ```powershell
   mvn clean javafx:run
   ```

## Build Windows Standalone `.exe`
- **Portable Windows EXE (no extra installer tools required):**
  ```powershell
  powershell -ExecutionPolicy Bypass -File scripts/build-portable-exe.ps1
  ```
  Outputs `target/portable/MP3MetadataManager/MP3MetadataManager.exe`.

- **Windows `.exe` Setup Installer (requires WiX Toolset 3.11+):**
  ```powershell
  powershell -ExecutionPolicy Bypass -File scripts/build-windows-installer.ps1
  ```
  Outputs `target/installer/MP3MetadataManager-2.0.0.exe`.
