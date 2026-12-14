package com.example.mp3manager.service;

import com.example.mp3manager.model.BulkUpdateRequest;
import com.example.mp3manager.model.BulkUpdateRequest.ArtworkAction;
import com.example.mp3manager.model.BulkUpdateRequest.Field;
import com.example.mp3manager.model.BulkUpdateRequest.Id3TargetVersion;
import com.example.mp3manager.model.Mp3Row;
import com.example.mp3manager.model.PreviewChangeItem;
import javafx.scene.image.Image;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.audio.mp3.MP3File;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.TagField;
import org.jaudiotagger.tag.id3.*;
import org.jaudiotagger.tag.images.Artwork;
import org.jaudiotagger.tag.images.ArtworkFactory;
import org.jaudiotagger.tag.reference.PictureTypes;

import java.io.ByteArrayInputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class Mp3MetadataService {

    static {
        // Silence noisy jaudiotagger internal loggers
        Logger.getLogger("org.jaudiotagger").setLevel(Level.OFF);
    }

    private final TemplateService templateService = new TemplateService();

    public Mp3Row readMetadata(Path path) throws Exception {
        Mp3Row row = new Mp3Row(path);
        readFileTimestamps(path, row);

        AudioFile audio = AudioFileIO.read(path.toFile());
        Tag tag = audio.getTag();

        if (audio instanceof MP3File mp3) {
            row.setTagVersion(detectVersionLabel(mp3));
        } else {
            row.setTagVersion(tag == null ? "None" : "ID3");
        }

        if (tag != null) {
            row.setTitle(getFirst(tag, FieldKey.TITLE));
            row.setArtist(getFirst(tag, FieldKey.ARTIST));
            row.setAlbum(getFirst(tag, FieldKey.ALBUM));
            row.setAlbumArtist(getFirst(tag, FieldKey.ALBUM_ARTIST));
            row.setGenre(getFirst(tag, FieldKey.GENRE));
            row.setYear(getFirst(tag, FieldKey.YEAR));
            row.setTrack(getFirst(tag, FieldKey.TRACK));
            row.setDisc(getFirst(tag, FieldKey.DISC_NO));
            row.setComposer(getFirst(tag, FieldKey.COMPOSER));
            row.setComment(getFirst(tag, FieldKey.COMMENT));
            row.setLyrics(getFirst(tag, FieldKey.LYRICS));
            row.setCopyright(getFirst(tag, FieldKey.COPYRIGHT));
            row.setPublisher(getFirst(tag, FieldKey.PUBLISHER));
            row.setLabel(getFirst(tag, FieldKey.RECORD_LABEL));
            row.setLicenseName(getFirst(tag, FieldKey.CUSTOM1));
            row.setLicenseUrl(getFirst(tag, FieldKey.URL_OFFICIAL_RELEASE_SITE));
            if (row.getLicenseUrl().isBlank()) {
                row.setLicenseUrl(getFirst(tag, FieldKey.URL));
            }
            row.setIsrc(getFirst(tag, FieldKey.ISRC));
            row.setEncoder(getFirst(tag, FieldKey.ENCODER));
            row.setOriginalArtist(getFirst(tag, FieldKey.ORIGINAL_ARTIST));

            List<Artwork> artList = tag.getArtworkList();
            if (artList != null && !artList.isEmpty()) {
                Artwork first = artList.get(0);
                String mime = Objects.toString(first.getMimeType(), "image");
                int kb = first.getBinaryData() == null ? 0 : Math.max(1, first.getBinaryData().length / 1024);
                row.setArtworkInfo(artList.size() + " image(s) (" + mime + ", " + kb + " KB)");
            } else {
                row.setArtworkInfo("None");
            }
        }
        row.setStatus("Ready");
        return row;
    }

    public Image readFrontCoverImage(Path path) {
        try {
            AudioFile audio = AudioFileIO.read(path.toFile());
            Tag tag = audio.getTag();
            if (tag != null && tag.getFirstArtwork() != null && tag.getFirstArtwork().getBinaryData() != null) {
                return new Image(new ByteArrayInputStream(tag.getFirstArtwork().getBinaryData()));
            }
        } catch (Exception ignored) { }
        return null;
    }

    /**
     * Generates a non-destructive preview of every field & file property change
     * that would be applied to the target files.
     */
    public List<PreviewChangeItem> previewChanges(List<Mp3Row> targets, BulkUpdateRequest req) {
        List<PreviewChangeItem> previews = new ArrayList<>();
        for (Mp3Row row : targets) {
            Mp3Row simulated = row.copySnapshot();
            Map<Field, String> effectiveUpdates = computeEffectiveFieldUpdates(row, req);

            for (Field f : Field.values()) {
                String oldVal = getFieldValue(row, f);
                String newVal = oldVal;

                if (req.getFieldsToClear().contains(f)) {
                    newVal = "";
                } else if (effectiveUpdates.containsKey(f)) {
                    newVal = effectiveUpdates.get(f);
                }

                if (req.getFindReplaceField() == f && req.getFindText() != null && !req.getFindText().isEmpty()) {
                    newVal = applyFindReplace(newVal, req.getFindText(), req.getReplaceText(), req.isFindReplaceIgnoreCase());
                }

                if (req.isRemoveEmptyFields() && newVal.isBlank() && !oldVal.isEmpty()) {
                    newVal = "[Removed Empty Frame]";
                }

                setFieldValue(simulated, f, newVal);
                if (!Objects.equals(oldVal, newVal)) {
                    previews.add(new PreviewChangeItem(row.getFileName(), f.displayName(), oldVal, newVal));
                }
            }

            if (req.getTargetVersion() != Id3TargetVersion.KEEP_EXISTING) {
                previews.add(new PreviewChangeItem(row.getFileName(), "ID3 Tag Version",
                        row.getTagVersion(), req.getTargetVersion().toString()));
            }

            if (req.getArtworkAction() != ArtworkAction.KEEP) {
                String artDesc = req.getArtworkAction() == ArtworkAction.REMOVE_ALL
                        ? "None (Removed)"
                        : (req.getArtworkFile() != null ? req.getArtworkFile().getFileName().toString() : "Selected Artwork");
                previews.add(new PreviewChangeItem(row.getFileName(), "Artwork", row.getArtworkInfo(), artDesc));
            }

            if (req.isRenameFiles()) {
                String newName = templateService.formatFilename(simulated, req.getRenameTemplate());
                if (!Objects.equals(row.getFileName(), newName)) {
                    previews.add(new PreviewChangeItem(row.getFileName(), "Filename", row.getFileName(), newName));
                }
            }

            if (req.isUpdateCreationDate() && !req.getNewCreationDate().isBlank()) {
                previews.add(new PreviewChangeItem(row.getFileName(), "Creation Date",
                        row.getCreationDate(), req.getNewCreationDate().trim()));
            }
            if (req.isUpdateModifiedDate() && !req.getNewModifiedDate().isBlank()) {
                previews.add(new PreviewChangeItem(row.getFileName(), "Modified Date",
                        row.getModifiedDate(), req.getNewModifiedDate().trim()));
            }
        }
        return previews;
    }

    /**
     * Applies metadata, ID3 version conversion, artwork, filename renaming,
     * and Windows NIO file creation/modified timestamps to a single file.
     */
    public void applyToFile(Mp3Row row, BulkUpdateRequest req) throws Exception {
        Path file = row.getPath();
        BasicFileAttributes origAttrs = Files.readAttributes(file, BasicFileAttributes.class);
        FileTime origModified = origAttrs.lastModifiedTime();

        if (req.isCreateBackup()) {
            Path bak = file.resolveSibling(file.getFileName().toString() + ".bak");
            Files.copy(file, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        }

        AudioFile audio = AudioFileIO.read(file.toFile());
        MP3File mp3File = (audio instanceof MP3File m) ? m : null;

        Tag workingTag = prepareTargetTag(audio, mp3File, req.getTargetVersion());
        Map<Field, String> effectiveUpdates = computeEffectiveFieldUpdates(row, req);

        for (Field f : Field.values()) {
            if (req.getFieldsToClear().contains(f)) {
                deleteField(workingTag, f);
                continue;
            }

            String currentVal = getFieldValueFromTag(workingTag, f);
            String updatedVal = currentVal;
            boolean changed = false;

            if (effectiveUpdates.containsKey(f)) {
                updatedVal = effectiveUpdates.get(f);
                changed = true;
            }

            if (req.getFindReplaceField() == f && req.getFindText() != null && !req.getFindText().isEmpty()) {
                String replaced = applyFindReplace(updatedVal, req.getFindText(), req.getReplaceText(), req.isFindReplaceIgnoreCase());
                if (!Objects.equals(replaced, updatedVal)) {
                    updatedVal = replaced;
                    changed = true;
                }
            }

            if (changed) {
                if (updatedVal.isBlank()) {
                    deleteField(workingTag, f);
                } else {
                    writeField(workingTag, f, updatedVal);
                }
            } else if (req.isRemoveEmptyFields() && currentVal.isBlank()) {
                deleteField(workingTag, f);
            }
        }

        if (req.isRemoveEmptyFields()) {
            pruneBlankFrames(workingTag);
        }

        // Artwork handling
        if (req.getArtworkAction() != ArtworkAction.KEEP) {
            workingTag.deleteArtworkField();
            if ((req.getArtworkAction() == ArtworkAction.REPLACE_FRONT_COVER
                    || req.getArtworkAction() == ArtworkAction.REPLACE_ALBUM_COVER)
                    && req.getArtworkFile() != null && Files.isRegularFile(req.getArtworkFile())) {
                Artwork artwork = ArtworkFactory.createArtworkFromFile(req.getArtworkFile().toFile());
                artwork.setPictureType(PictureTypes.DEFAULT_ID); // Front Cover (3)
                workingTag.setField(artwork);
            }
        }

        // Handle ID3v1 / ID3v2 synchronization if requested
        if (mp3File != null && req.getTargetVersion() == Id3TargetVersion.BOTH_V1_AND_V23) {
            ID3v1Tag v1 = new ID3v1Tag();
            copyBasicFieldsToV1(workingTag, v1);
            mp3File.setID3v1Tag(v1);
        } else if (mp3File != null && req.getTargetVersion() == Id3TargetVersion.ID3V1) {
            mp3File.setID3v2Tag(null);
        }

        audio.commit();

        // Reload row metadata so filename templates use up-to-date tags
        Mp3Row refreshed = readMetadata(file);
        copyRowData(refreshed, row);

        // Rename file if requested
        if (req.isRenameFiles()) {
            String targetFileName = templateService.formatFilename(row, req.getRenameTemplate());
            if (!Objects.equals(file.getFileName().toString(), targetFileName)) {
                Path targetPath = resolveUniqueTargetPath(file.getParent(), targetFileName);
                Files.move(file, targetPath);
                file = targetPath;
                row.setPath(file);
            }
        }

        // Update or preserve Windows NIO file creation & modified dates
        BasicFileAttributeView attrView = Files.getFileAttributeView(file, BasicFileAttributeView.class);
        if (attrView != null) {
            FileTime newCreateTime = null;
            FileTime newModTime = null;

            if (req.isUpdateCreationDate() && !req.getNewCreationDate().isBlank()) {
                LocalDateTime dt = LocalDateTime.parse(req.getNewCreationDate().trim(), Mp3Row.TS_FORMAT);
                newCreateTime = FileTime.from(dt.atZone(ZoneId.systemDefault()).toInstant());
            }
            if (req.isUpdateModifiedDate() && !req.getNewModifiedDate().isBlank()) {
                LocalDateTime dt = LocalDateTime.parse(req.getNewModifiedDate().trim(), Mp3Row.TS_FORMAT);
                newModTime = FileTime.from(dt.atZone(ZoneId.systemDefault()).toInstant());
            } else if (req.isPreserveOriginalModifiedDate()) {
                newModTime = origModified;
            }

            if (newCreateTime != null || newModTime != null) {
                attrView.setTimes(newModTime, null, newCreateTime);
            }
        }

        // Final refresh including timestamps & status
        Mp3Row finalState = readMetadata(file);
        copyRowData(finalState, row);
        row.setStatus("Updated");
    }

    private Tag prepareTargetTag(AudioFile audio, MP3File mp3File, Id3TargetVersion targetVersion) {
        if (mp3File == null || targetVersion == Id3TargetVersion.KEEP_EXISTING) {
            return audio.getTagOrCreateAndSetDefault();
        }
        Tag existing = mp3File.getTag();
        AbstractID3v2Tag existingV2 = mp3File.getID3v2Tag();

        return switch (targetVersion) {
            case ID3V1 -> {
                ID3v1Tag v1 = mp3File.hasID3v1Tag() ? mp3File.getID3v1Tag() : new ID3v1Tag();
                if (existing != null) copyBasicFieldsToV1(existing, v1);
                mp3File.setID3v1Tag(v1);
                yield v1;
            }
            case ID3V23, BOTH_V1_AND_V23 -> {
                ID3v23Tag v23 = (existingV2 instanceof ID3v23Tag t) ? t
                        : (existingV2 != null ? new ID3v23Tag(existingV2) : new ID3v23Tag());
                mp3File.setID3v2Tag(v23);
                yield v23;
            }
            case ID3V24 -> {
                ID3v24Tag v24 = (existingV2 instanceof ID3v24Tag t) ? t
                        : (existingV2 != null ? new ID3v24Tag(existingV2) : new ID3v24Tag());
                mp3File.setID3v2Tag(v24);
                yield v24;
            }
            default -> audio.getTagOrCreateAndSetDefault();
        };
    }

    private void copyBasicFieldsToV1(Tag source, ID3v1Tag v1) {
        try {
            v1.setTitle(getFirst(source, FieldKey.TITLE));
            v1.setArtist(getFirst(source, FieldKey.ARTIST));
            v1.setAlbum(getFirst(source, FieldKey.ALBUM));
            v1.setGenre(getFirst(source, FieldKey.GENRE));
            v1.setYear(getFirst(source, FieldKey.YEAR));
            v1.setComment(getFirst(source, FieldKey.COMMENT));
        } catch (Exception ignored) { }
    }

    private Map<Field, String> computeEffectiveFieldUpdates(Mp3Row row, BulkUpdateRequest req) {
        Map<Field, String> updates = new EnumMap<>(Field.class);
        if (req.isParseMetadataFromFilename()) {
            updates.putAll(templateService.parseFromFilename(row.getFileName(), req.getFilenameParsePattern()));
        }
        if (req.isAutoTitleFromFilename()) {
            updates.put(Field.TITLE, templateService.titleFromFilename(row.getFileName()));
        }
        updates.putAll(req.getFieldUpdates());
        return updates;
    }

    private void writeField(Tag tag, Field field, String value) throws Exception {
        deleteField(tag, field);
        FieldKey key = toFieldKey(field);
        tag.addField(key, value);
        if (field == Field.LICENSE_URL && !(tag instanceof ID3v1Tag)) {
            try {
                tag.deleteField(FieldKey.URL);
                tag.addField(FieldKey.URL, value);
            } catch (Exception ignored) { }
        }
    }

    private void deleteField(Tag tag, Field field) {
        try {
            tag.deleteField(toFieldKey(field));
            if (field == Field.LICENSE_URL) {
                tag.deleteField(FieldKey.URL);
            }
        } catch (Exception ignored) { }
    }

    private void pruneBlankFrames(Tag tag) {
        try {
            Iterator<TagField> it = tag.getFields();
            List<String> emptyIds = new ArrayList<>();
            while (it.hasNext()) {
                TagField tf = it.next();
                if (!tf.isBinary() && tf.toString().trim().isEmpty()) {
                    emptyIds.add(tf.getId());
                }
            }
            for (String id : emptyIds) {
                tag.deleteField(id);
            }
        } catch (Exception ignored) { }
    }

    private FieldKey toFieldKey(Field f) {
        return switch (f) {
            case TITLE -> FieldKey.TITLE;
            case ARTIST -> FieldKey.ARTIST;
            case ALBUM -> FieldKey.ALBUM;
            case ALBUM_ARTIST -> FieldKey.ALBUM_ARTIST;
            case GENRE -> FieldKey.GENRE;
            case YEAR -> FieldKey.YEAR;
            case TRACK -> FieldKey.TRACK;
            case DISC -> FieldKey.DISC_NO;
            case COMPOSER -> FieldKey.COMPOSER;
            case COMMENT -> FieldKey.COMMENT;
            case LYRICS -> FieldKey.LYRICS;
            case COPYRIGHT -> FieldKey.COPYRIGHT;
            case PUBLISHER -> FieldKey.PUBLISHER;
            case LABEL -> FieldKey.RECORD_LABEL;
            case LICENSE_NAME -> FieldKey.CUSTOM1;
            case LICENSE_URL -> FieldKey.URL_OFFICIAL_RELEASE_SITE;
            case ISRC -> FieldKey.ISRC;
            case ENCODER -> FieldKey.ENCODER;
            case ORIGINAL_ARTIST -> FieldKey.ORIGINAL_ARTIST;
        };
    }

    public String getFieldValue(Mp3Row row, Field f) {
        return switch (f) {
            case TITLE -> row.getTitle();
            case ARTIST -> row.getArtist();
            case ALBUM -> row.getAlbum();
            case ALBUM_ARTIST -> row.getAlbumArtist();
            case GENRE -> row.getGenre();
            case YEAR -> row.getYear();
            case TRACK -> row.getTrack();
            case DISC -> row.getDisc();
            case COMPOSER -> row.getComposer();
            case COMMENT -> row.getComment();
            case LYRICS -> row.getLyrics();
            case COPYRIGHT -> row.getCopyright();
            case PUBLISHER -> row.getPublisher();
            case LABEL -> row.getLabel();
            case LICENSE_NAME -> row.getLicenseName();
            case LICENSE_URL -> row.getLicenseUrl();
            case ISRC -> row.getIsrc();
            case ENCODER -> row.getEncoder();
            case ORIGINAL_ARTIST -> row.getOriginalArtist();
        };
    }

    public void setFieldValue(Mp3Row row, Field f, String val) {
        switch (f) {
            case TITLE -> row.setTitle(val);
            case ARTIST -> row.setArtist(val);
            case ALBUM -> row.setAlbum(val);
            case ALBUM_ARTIST -> row.setAlbumArtist(val);
            case GENRE -> row.setGenre(val);
            case YEAR -> row.setYear(val);
            case TRACK -> row.setTrack(val);
            case DISC -> row.setDisc(val);
            case COMPOSER -> row.setComposer(val);
            case COMMENT -> row.setComment(val);
            case LYRICS -> row.setLyrics(val);
            case COPYRIGHT -> row.setCopyright(val);
            case PUBLISHER -> row.setPublisher(val);
            case LABEL -> row.setLabel(val);
            case LICENSE_NAME -> row.setLicenseName(val);
            case LICENSE_URL -> row.setLicenseUrl(val);
            case ISRC -> row.setIsrc(val);
            case ENCODER -> row.setEncoder(val);
            case ORIGINAL_ARTIST -> row.setOriginalArtist(val);
        }
    }

    private String getFieldValueFromTag(Tag tag, Field f) {
        String val = getFirst(tag, toFieldKey(f));
        if (val.isBlank() && f == Field.LICENSE_URL) {
            val = getFirst(tag, FieldKey.URL);
        }
        return val;
    }

    private String getFirst(Tag tag, FieldKey key) {
        try {
            return tag == null ? "" : Objects.toString(tag.getFirst(key), "");
        } catch (Exception e) {
            return "";
        }
    }

    private String detectVersionLabel(MP3File mp3) {
        List<String> versions = new ArrayList<>();
        if (mp3.hasID3v2Tag()) {
            AbstractID3v2Tag v2 = mp3.getID3v2Tag();
            if (v2 instanceof ID3v24Tag) versions.add("ID3v2.4");
            else if (v2 instanceof ID3v23Tag) versions.add("ID3v2.3");
            else if (v2 instanceof ID3v22Tag) versions.add("ID3v2.2");
            else versions.add("ID3v2");
        }
        if (mp3.hasID3v1Tag()) {
            versions.add("ID3v1");
        }
        return versions.isEmpty() ? "None" : String.join(" + ", versions);
    }

    private void readFileTimestamps(Path path, Mp3Row row) {
        try {
            BasicFileAttributes attrs = Files.readAttributes(path, BasicFileAttributes.class);
            LocalDateTime cTime = LocalDateTime.ofInstant(attrs.creationTime().toInstant(), ZoneId.systemDefault());
            LocalDateTime mTime = LocalDateTime.ofInstant(attrs.lastModifiedTime().toInstant(), ZoneId.systemDefault());
            row.setCreationDate(Mp3Row.formatTime(cTime));
            row.setModifiedDate(Mp3Row.formatTime(mTime));
        } catch (Exception ignored) { }
    }

    private String applyFindReplace(String input, String find, String replace, boolean ignoreCase) {
        if (input == null || input.isEmpty()) return input;
        int flags = Pattern.LITERAL | (ignoreCase ? Pattern.CASE_INSENSITIVE : 0);
        return Pattern.compile(find, flags).matcher(input).replaceAll(java.util.regex.Matcher.quoteReplacement(replace));
    }

    private Path resolveUniqueTargetPath(Path dir, String desiredName) {
        Path candidate = dir.resolve(desiredName);
        if (!Files.exists(candidate)) return candidate;
        String base = TemplateService.stripExtension(desiredName);
        int counter = 1;
        while (true) {
            Path next = dir.resolve(base + " (" + counter + ").mp3");
            if (!Files.exists(next)) return next;
            counter++;
        }
    }

    private void copyRowData(Mp3Row src, Mp3Row dst) {
        dst.setFileName(src.getFileName());
        dst.setTitle(src.getTitle());
        dst.setArtist(src.getArtist());
        dst.setAlbum(src.getAlbum());
        dst.setAlbumArtist(src.getAlbumArtist());
        dst.setGenre(src.getGenre());
        dst.setYear(src.getYear());
        dst.setTrack(src.getTrack());
        dst.setDisc(src.getDisc());
        dst.setComposer(src.getComposer());
        dst.setComment(src.getComment());
        dst.setLyrics(src.getLyrics());
        dst.setCopyright(src.getCopyright());
        dst.setPublisher(src.getPublisher());
        dst.setLabel(src.getLabel());
        dst.setLicenseName(src.getLicenseName());
        dst.setLicenseUrl(src.getLicenseUrl());
        dst.setIsrc(src.getIsrc());
        dst.setEncoder(src.getEncoder());
        dst.setOriginalArtist(src.getOriginalArtist());
        dst.setTagVersion(src.getTagVersion());
        dst.setArtworkInfo(src.getArtworkInfo());
        dst.setCreationDate(src.getCreationDate());
        dst.setModifiedDate(src.getModifiedDate());
    }
}
