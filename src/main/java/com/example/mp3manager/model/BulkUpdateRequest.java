package com.example.mp3manager.model;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class BulkUpdateRequest {

    public enum Field {
        TITLE("Title"),
        ARTIST("Artist"),
        ALBUM("Album"),
        ALBUM_ARTIST("Album Artist"),
        GENRE("Genre"),
        YEAR("Year"),
        TRACK("Track Number"),
        DISC("Disc Number"),
        COMPOSER("Composer"),
        COMMENT("Comment"),
        LYRICS("Lyrics"),
        COPYRIGHT("Copyright"),
        PUBLISHER("Publisher"),
        LABEL("Label"),
        LICENSE_NAME("License Information"),
        LICENSE_URL("License URL"),
        ISRC("ISRC"),
        ENCODER("Encoder"),
        ORIGINAL_ARTIST("Original Artist");

        private final String displayName;
        Field(String displayName) { this.displayName = displayName; }
        public String displayName() { return displayName; }
    }

    public enum Id3TargetVersion {
        KEEP_EXISTING("Keep Existing Tag Format"),
        ID3V1("ID3v1 Only"),
        ID3V23("ID3v2.3 (Best Windows Compatibility)"),
        ID3V24("ID3v2.4 (UTF-8 Modern)"),
        BOTH_V1_AND_V23("Both ID3v1 + ID3v2.3");

        private final String label;
        Id3TargetVersion(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    public enum ArtworkAction {
        KEEP("Keep Existing Artwork"),
        REPLACE_FRONT_COVER("Set / Replace Front Cover (Type 3)"),
        REPLACE_ALBUM_COVER("Set / Replace Album Cover (Cover Front)"),
        REMOVE_ALL("Remove All Artwork");

        private final String label;
        ArtworkAction(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final Map<Field, String> fieldUpdates = new EnumMap<>(Field.class);
    private final Set<Field> fieldsToClear = EnumSet.noneOf(Field.class);

    private Id3TargetVersion targetVersion = Id3TargetVersion.KEEP_EXISTING;
    private ArtworkAction artworkAction = ArtworkAction.KEEP;
    private Path artworkFile;

    private boolean removeEmptyFields = false;
    private boolean autoTitleFromFilename = false;
    private String filenameParsePattern = "{artist} - {album} - {track} - {title}";
    private boolean parseMetadataFromFilename = false;

    private boolean renameFiles = false;
    private String renameTemplate = "{artist} - {album} - {track} - {title}";

    private boolean updateCreationDate = false;
    private String newCreationDate = "";
    private boolean updateModifiedDate = false;
    private String newModifiedDate = "";
    private boolean preserveOriginalModifiedDate = false;

    private boolean createBackup = true;

    // Find & Replace support
    private Field findReplaceField;
    private String findText = "";
    private String replaceText = "";
    private boolean findReplaceIgnoreCase = true;

    public Map<Field, String> getFieldUpdates() { return fieldUpdates; }
    public Set<Field> getFieldsToClear() { return fieldsToClear; }

    public Id3TargetVersion getTargetVersion() { return targetVersion; }
    public void setTargetVersion(Id3TargetVersion targetVersion) { this.targetVersion = targetVersion; }

    public ArtworkAction getArtworkAction() { return artworkAction; }
    public void setArtworkAction(ArtworkAction artworkAction) { this.artworkAction = artworkAction; }

    public Path getArtworkFile() { return artworkFile; }
    public void setArtworkFile(Path artworkFile) { this.artworkFile = artworkFile; }

    public boolean isRemoveEmptyFields() { return removeEmptyFields; }
    public void setRemoveEmptyFields(boolean removeEmptyFields) { this.removeEmptyFields = removeEmptyFields; }

    public boolean isAutoTitleFromFilename() { return autoTitleFromFilename; }
    public void setAutoTitleFromFilename(boolean autoTitleFromFilename) { this.autoTitleFromFilename = autoTitleFromFilename; }

    public String getFilenameParsePattern() { return filenameParsePattern; }
    public void setFilenameParsePattern(String filenameParsePattern) { this.filenameParsePattern = filenameParsePattern; }

    public boolean isParseMetadataFromFilename() { return parseMetadataFromFilename; }
    public void setParseMetadataFromFilename(boolean parseMetadataFromFilename) { this.parseMetadataFromFilename = parseMetadataFromFilename; }

    public boolean isRenameFiles() { return renameFiles; }
    public void setRenameFiles(boolean renameFiles) { this.renameFiles = renameFiles; }

    public String getRenameTemplate() { return renameTemplate; }
    public void setRenameTemplate(String renameTemplate) { this.renameTemplate = renameTemplate; }

    public boolean isUpdateCreationDate() { return updateCreationDate; }
    public void setUpdateCreationDate(boolean updateCreationDate) { this.updateCreationDate = updateCreationDate; }

    public String getNewCreationDate() { return newCreationDate; }
    public void setNewCreationDate(String newCreationDate) { this.newCreationDate = newCreationDate; }

    public boolean isUpdateModifiedDate() { return updateModifiedDate; }
    public void setUpdateModifiedDate(boolean updateModifiedDate) { this.updateModifiedDate = updateModifiedDate; }

    public String getNewModifiedDate() { return newModifiedDate; }
    public void setNewModifiedDate(String newModifiedDate) { this.newModifiedDate = newModifiedDate; }

    public boolean isPreserveOriginalModifiedDate() { return preserveOriginalModifiedDate; }
    public void setPreserveOriginalModifiedDate(boolean preserveOriginalModifiedDate) { this.preserveOriginalModifiedDate = preserveOriginalModifiedDate; }

    public boolean isCreateBackup() { return createBackup; }
    public void setCreateBackup(boolean createBackup) { this.createBackup = createBackup; }

    public Field getFindReplaceField() { return findReplaceField; }
    public void setFindReplaceField(Field findReplaceField) { this.findReplaceField = findReplaceField; }

    public String getFindText() { return findText; }
    public void setFindText(String findText) { this.findText = findText; }

    public String getReplaceText() { return replaceText; }
    public void setReplaceText(String replaceText) { this.replaceText = replaceText; }

    public boolean isFindReplaceIgnoreCase() { return findReplaceIgnoreCase; }
    public void setFindReplaceIgnoreCase(boolean findReplaceIgnoreCase) { this.findReplaceIgnoreCase = findReplaceIgnoreCase; }

    public boolean hasAnyOperation() {
        return !fieldUpdates.isEmpty()
                || !fieldsToClear.isEmpty()
                || targetVersion != Id3TargetVersion.KEEP_EXISTING
                || artworkAction != ArtworkAction.KEEP
                || removeEmptyFields
                || autoTitleFromFilename
                || parseMetadataFromFilename
                || renameFiles
                || updateCreationDate
                || updateModifiedDate
                || (findReplaceField != null && findText != null && !findText.isEmpty());
    }
}
