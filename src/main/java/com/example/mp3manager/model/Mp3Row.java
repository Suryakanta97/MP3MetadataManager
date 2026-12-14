package com.example.mp3manager.model;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public class Mp3Row {
    public static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Path path;
    private final StringProperty fileName = new SimpleStringProperty("");
    private final StringProperty title = new SimpleStringProperty("");
    private final StringProperty artist = new SimpleStringProperty("");
    private final StringProperty album = new SimpleStringProperty("");
    private final StringProperty albumArtist = new SimpleStringProperty("");
    private final StringProperty genre = new SimpleStringProperty("");
    private final StringProperty year = new SimpleStringProperty("");
    private final StringProperty track = new SimpleStringProperty("");
    private final StringProperty disc = new SimpleStringProperty("");
    private final StringProperty composer = new SimpleStringProperty("");
    private final StringProperty comment = new SimpleStringProperty("");
    private final StringProperty lyrics = new SimpleStringProperty("");
    private final StringProperty copyright = new SimpleStringProperty("");
    private final StringProperty publisher = new SimpleStringProperty("");
    private final StringProperty label = new SimpleStringProperty("");
    private final StringProperty licenseName = new SimpleStringProperty("");
    private final StringProperty licenseUrl = new SimpleStringProperty("");
    private final StringProperty isrc = new SimpleStringProperty("");
    private final StringProperty encoder = new SimpleStringProperty("");
    private final StringProperty originalArtist = new SimpleStringProperty("");
    private final StringProperty tagVersion = new SimpleStringProperty("");
    private final StringProperty artworkInfo = new SimpleStringProperty("None");
    private final StringProperty creationDate = new SimpleStringProperty("");
    private final StringProperty modifiedDate = new SimpleStringProperty("");
    private final StringProperty status = new SimpleStringProperty("Ready");

    public Mp3Row(Path path) {
        this.path = path;
        this.fileName.set(path.getFileName().toString());
    }

    public Path getPath() { return path; }
    public void setPath(Path path) {
        this.path = path;
        this.fileName.set(path.getFileName().toString());
    }

    public String getFileName() { return fileName.get(); }
    public void setFileName(String v) { fileName.set(nvl(v)); }
    public StringProperty fileNameProperty() { return fileName; }

    public String getTitle() { return title.get(); }
    public void setTitle(String v) { title.set(nvl(v)); }
    public StringProperty titleProperty() { return title; }

    public String getArtist() { return artist.get(); }
    public void setArtist(String v) { artist.set(nvl(v)); }
    public StringProperty artistProperty() { return artist; }

    public String getAlbum() { return album.get(); }
    public void setAlbum(String v) { album.set(nvl(v)); }
    public StringProperty albumProperty() { return album; }

    public String getAlbumArtist() { return albumArtist.get(); }
    public void setAlbumArtist(String v) { albumArtist.set(nvl(v)); }
    public StringProperty albumArtistProperty() { return albumArtist; }

    public String getGenre() { return genre.get(); }
    public void setGenre(String v) { genre.set(nvl(v)); }
    public StringProperty genreProperty() { return genre; }

    public String getYear() { return year.get(); }
    public void setYear(String v) { year.set(nvl(v)); }
    public StringProperty yearProperty() { return year; }

    public String getTrack() { return track.get(); }
    public void setTrack(String v) { track.set(nvl(v)); }
    public StringProperty trackProperty() { return track; }

    public String getDisc() { return disc.get(); }
    public void setDisc(String v) { disc.set(nvl(v)); }
    public StringProperty discProperty() { return disc; }

    public String getComposer() { return composer.get(); }
    public void setComposer(String v) { composer.set(nvl(v)); }
    public StringProperty composerProperty() { return composer; }

    public String getComment() { return comment.get(); }
    public void setComment(String v) { comment.set(nvl(v)); }
    public StringProperty commentProperty() { return comment; }

    public String getLyrics() { return lyrics.get(); }
    public void setLyrics(String v) { lyrics.set(nvl(v)); }
    public StringProperty lyricsProperty() { return lyrics; }

    public String getCopyright() { return copyright.get(); }
    public void setCopyright(String v) { copyright.set(nvl(v)); }
    public StringProperty copyrightProperty() { return copyright; }

    public String getPublisher() { return publisher.get(); }
    public void setPublisher(String v) { publisher.set(nvl(v)); }
    public StringProperty publisherProperty() { return publisher; }

    public String getLabel() { return label.get(); }
    public void setLabel(String v) { label.set(nvl(v)); }
    public StringProperty labelProperty() { return label; }

    public String getLicenseName() { return licenseName.get(); }
    public void setLicenseName(String v) { licenseName.set(nvl(v)); }
    public StringProperty licenseNameProperty() { return licenseName; }

    public String getLicenseUrl() { return licenseUrl.get(); }
    public void setLicenseUrl(String v) { licenseUrl.set(nvl(v)); }
    public StringProperty licenseUrlProperty() { return licenseUrl; }

    public String getIsrc() { return isrc.get(); }
    public void setIsrc(String v) { isrc.set(nvl(v)); }
    public StringProperty isrcProperty() { return isrc; }

    public String getEncoder() { return encoder.get(); }
    public void setEncoder(String v) { encoder.set(nvl(v)); }
    public StringProperty encoderProperty() { return encoder; }

    public String getOriginalArtist() { return originalArtist.get(); }
    public void setOriginalArtist(String v) { originalArtist.set(nvl(v)); }
    public StringProperty originalArtistProperty() { return originalArtist; }

    public String getTagVersion() { return tagVersion.get(); }
    public void setTagVersion(String v) { tagVersion.set(nvl(v)); }
    public StringProperty tagVersionProperty() { return tagVersion; }

    public String getArtworkInfo() { return artworkInfo.get(); }
    public void setArtworkInfo(String v) { artworkInfo.set(nvl(v)); }
    public StringProperty artworkInfoProperty() { return artworkInfo; }

    public String getCreationDate() { return creationDate.get(); }
    public void setCreationDate(String v) { creationDate.set(nvl(v)); }
    public StringProperty creationDateProperty() { return creationDate; }

    public String getModifiedDate() { return modifiedDate.get(); }
    public void setModifiedDate(String v) { modifiedDate.set(nvl(v)); }
    public StringProperty modifiedDateProperty() { return modifiedDate; }

    public String getStatus() { return status.get(); }
    public void setStatus(String v) { status.set(nvl(v)); }
    public StringProperty statusProperty() { return status; }

    public Mp3Row copySnapshot() {
        Mp3Row c = new Mp3Row(this.path);
        c.setTitle(getTitle());
        c.setArtist(getArtist());
        c.setAlbum(getAlbum());
        c.setAlbumArtist(getAlbumArtist());
        c.setGenre(getGenre());
        c.setYear(getYear());
        c.setTrack(getTrack());
        c.setDisc(getDisc());
        c.setComposer(getComposer());
        c.setComment(getComment());
        c.setLyrics(getLyrics());
        c.setCopyright(getCopyright());
        c.setPublisher(getPublisher());
        c.setLabel(getLabel());
        c.setLicenseName(getLicenseName());
        c.setLicenseUrl(getLicenseUrl());
        c.setIsrc(getIsrc());
        c.setEncoder(getEncoder());
        c.setOriginalArtist(getOriginalArtist());
        c.setTagVersion(getTagVersion());
        c.setArtworkInfo(getArtworkInfo());
        c.setCreationDate(getCreationDate());
        c.setModifiedDate(getModifiedDate());
        c.setStatus(getStatus());
        return c;
    }

    public static String formatTime(LocalDateTime dt) {
        return dt == null ? "" : dt.format(TS_FORMAT);
    }

    private static String nvl(String v) {
        return Objects.toString(v, "");
    }
}
