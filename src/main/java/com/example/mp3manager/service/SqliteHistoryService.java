package com.example.mp3manager.service;

import com.example.mp3manager.model.Mp3Row;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional local SQLite persistence for storing metadata audit history,
 * snapshots before bulk edits, and reusable metadata presets/templates.
 */
public class SqliteHistoryService {
    private final Path dbPath;

    public SqliteHistoryService() {
        Path appDir = Path.of(System.getProperty("user.home"), ".mp3-metadata-manager");
        try {
            Files.createDirectories(appDir);
        } catch (Exception ignored) { }
        this.dbPath = appDir.resolve("history.db");
        initDatabase();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + dbPath.toAbsolutePath());
    }

    private void initDatabase() {
        String createAudit = """
                CREATE TABLE IF NOT EXISTS audit_log (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    timestamp TEXT NOT NULL,
                    file_path TEXT NOT NULL,
                    action TEXT NOT NULL,
                    old_summary TEXT,
                    new_summary TEXT
                );
                """;
        String createPresets = """
                CREATE TABLE IF NOT EXISTS metadata_presets (
                    name TEXT PRIMARY KEY,
                    artist TEXT,
                    album TEXT,
                    album_artist TEXT,
                    genre TEXT,
                    year TEXT,
                    copyright TEXT,
                    publisher TEXT,
                    label TEXT,
                    license_name TEXT,
                    license_url TEXT
                );
                """;
        try (Connection conn = connect(); Statement st = conn.createStatement()) {
            st.execute(createAudit);
            st.execute(createPresets);
        } catch (SQLException ignored) { }
    }

    public void recordChange(String filePath, String action, String oldSummary, String newSummary) {
        String sql = "INSERT INTO audit_log(timestamp, file_path, action, old_summary, new_summary) VALUES(?,?,?,?,?)";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Instant.now().toString());
            ps.setString(2, filePath);
            ps.setString(3, action);
            ps.setString(4, oldSummary);
            ps.setString(5, newSummary);
            ps.executeUpdate();
        } catch (SQLException ignored) { }
    }

    public List<String> getRecentHistory(int limit) {
        List<String> lines = new ArrayList<>();
        String sql = "SELECT timestamp, action, file_path, new_summary FROM audit_log ORDER BY id DESC LIMIT ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lines.add(rs.getString("timestamp") + " | " + rs.getString("action")
                            + " | " + rs.getString("file_path") + " -> " + rs.getString("new_summary"));
                }
            }
        } catch (SQLException ignored) { }
        return lines;
    }

    public void savePreset(String name, Mp3Row values) {
        String sql = """
                INSERT INTO metadata_presets(name, artist, album, album_artist, genre, year, copyright, publisher, label, license_name, license_url)
                VALUES(?,?,?,?,?,?,?,?,?,?,?)
                ON CONFLICT(name) DO UPDATE SET
                    artist=excluded.artist, album=excluded.album, album_artist=excluded.album_artist,
                    genre=excluded.genre, year=excluded.year, copyright=excluded.copyright,
                    publisher=excluded.publisher, label=excluded.label,
                    license_name=excluded.license_name, license_url=excluded.license_url
                """;
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, values.getArtist());
            ps.setString(3, values.getAlbum());
            ps.setString(4, values.getAlbumArtist());
            ps.setString(5, values.getGenre());
            ps.setString(6, values.getYear());
            ps.setString(7, values.getCopyright());
            ps.setString(8, values.getPublisher());
            ps.setString(9, values.getLabel());
            ps.setString(10, values.getLicenseName());
            ps.setString(11, values.getLicenseUrl());
            ps.executeUpdate();
        } catch (SQLException ignored) { }
    }

    public List<String> listPresetNames() {
        List<String> names = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT name FROM metadata_presets ORDER BY name")) {
            while (rs.next()) names.add(rs.getString("name"));
        } catch (SQLException ignored) { }
        return names;
    }

    public Mp3Row loadPreset(String name) {
        String sql = "SELECT * FROM metadata_presets WHERE name = ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Mp3Row r = new Mp3Row(Path.of("preset"));
                    r.setArtist(rs.getString("artist"));
                    r.setAlbum(rs.getString("album"));
                    r.setAlbumArtist(rs.getString("album_artist"));
                    r.setGenre(rs.getString("genre"));
                    r.setYear(rs.getString("year"));
                    r.setCopyright(rs.getString("copyright"));
                    r.setPublisher(rs.getString("publisher"));
                    r.setLabel(rs.getString("label"));
                    r.setLicenseName(rs.getString("license_name"));
                    r.setLicenseUrl(rs.getString("license_url"));
                    return r;
                }
            }
        } catch (SQLException ignored) { }
        return null;
    }
}
