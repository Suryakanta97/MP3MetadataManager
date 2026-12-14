package com.example.mp3manager;

import com.example.mp3manager.model.BulkUpdateRequest;
import com.example.mp3manager.model.BulkUpdateRequest.ArtworkAction;
import com.example.mp3manager.model.BulkUpdateRequest.Field;
import com.example.mp3manager.model.BulkUpdateRequest.Id3TargetVersion;
import com.example.mp3manager.model.Mp3Row;
import com.example.mp3manager.model.PreviewChangeItem;
import com.example.mp3manager.service.Mp3MetadataService;
import com.example.mp3manager.service.SqliteHistoryService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Stream;

public class Mp3MetadataManagerApp extends Application {

    private final ObservableList<Mp3Row> allRows = FXCollections.observableArrayList();
    private final FilteredList<Mp3Row> filteredRows = new FilteredList<>(allRows, r -> true);
    private final TableView<Mp3Row> table = new TableView<>();

    private final Mp3MetadataService metadataService = new Mp3MetadataService();
    private final SqliteHistoryService historyService = new SqliteHistoryService();

    // Screen 1 controls
    private final TextField folderField = new TextField();
    private final CheckBox recursiveCheck = new CheckBox("Include subfolders");
    private final TextField filterField = new TextField();
    private final ProgressBar progressBar = new ProgressBar(0);
    private final Label statusLabel = new Label("Screen 1: Select a music folder and click Scan MP3s.");
    private final TextArea logArea = new TextArea();

    // Screen 3 Editor fields (all 19 metadata fields + clear checkboxes)
    private final Map<Field, TextField> editorFields = new EnumMap<>(Field.class);
    private final Map<Field, CheckBox> clearFieldChecks = new EnumMap<>(Field.class);
    private TextArea lyricsArea;
    private CheckBox clearLyricsCheck;

    // ID3, Artwork, Tools, File Properties controls
    private ComboBox<Id3TargetVersion> id3VersionCombo;
    private ComboBox<ArtworkAction> artworkActionCombo;
    private TextField artworkPathField;
    private ImageView artworkPreviewView;

    private CheckBox removeEmptyCheck;
    private CheckBox autoTitleCheck;
    private CheckBox parseFilenameCheck;
    private TextField parsePatternField;
    private CheckBox renameFilesCheck;
    private TextField renameTemplateField;

    private ComboBox<Field> findReplaceFieldCombo;
    private TextField findTextField;
    private TextField replaceTextField;
    private CheckBox findIgnoreCaseCheck;

    private CheckBox updateCreatedCheck;
    private TextField createdDateField;
    private CheckBox updateModifiedCheck;
    private TextField modifiedDateField;
    private CheckBox preserveModifiedCheck;

    private CheckBox backupCheck;
    private ComboBox<String> presetCombo;

    @Override
    public void start(Stage stage) {
        stage.setTitle("MP3 Metadata Manager — Complete Edition (Java 21 + JavaFX)");
        stage.setMinWidth(1280);
        stage.setMinHeight(860);

        // Top Bar: Screen 1 - Folder Selection & Scanning
        folderField.setEditable(false);
        folderField.setPromptText("Choose root folder containing MP3 files...");
        recursiveCheck.setSelected(true);

        Button browseBtn = new Button("Browse Folder…");
        Button scanBtn = new Button("Scan MP3s");
        scanBtn.setStyle("-fx-font-weight: bold;");

        filterField.setPromptText("Quick filter table (title, artist, album, filename)...");
        filterField.setPrefWidth(260);
        filterField.textProperty().addListener((obs, oldV, newV) -> applyTableFilter(newV));

        HBox folderBar = new HBox(8,
                new Label("Folder:"), folderField, browseBtn, scanBtn, recursiveCheck,
                new Separator(javafx.geometry.Orientation.VERTICAL), filterField);
        folderBar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(folderField, Priority.ALWAYS);

        // Center: Screen 2 - MP3 File Listing with Inline Direct Table Editing
        configureTable();

        // Bottom: Screen 3 - Tabbed Bulk Metadata, Artwork, Tools & File Properties Editor
        TabPane editorTabs = buildEditorTabs(stage);

        // Action Toolbar
        Button copyFromSelectedBtn = new Button("Copy Tags from Selected Row");
        Button previewBtn = new Button("Preview Changes…");
        Button applySelectedBtn = new Button("Apply to Selected");
        applySelectedBtn.setStyle("-fx-font-weight: bold;");
        Button applyAllBtn = new Button("Apply to All");
        Button clearEditorBtn = new Button("Clear Editor");
        Button exportCsvBtn = new Button("Export CSV Report");
        Button viewHistoryBtn = new Button("Audit Log (SQLite)");

        backupCheck = new CheckBox("Backup (.mp3.bak)");
        backupCheck.setSelected(true);

        HBox actionBar = new HBox(8,
                copyFromSelectedBtn, previewBtn, applySelectedBtn, applyAllBtn,
                clearEditorBtn, new Separator(javafx.geometry.Orientation.VERTICAL),
                backupCheck, exportCsvBtn, viewHistoryBtn);
        actionBar.setAlignment(Pos.CENTER_LEFT);

        // Status & Log
        progressBar.setPrefWidth(180);
        progressBar.setVisible(false);
        HBox statusBar = new HBox(10, progressBar, statusLabel);
        statusBar.setAlignment(Pos.CENTER_LEFT);

        logArea.setEditable(false);
        logArea.setPrefRowCount(4);
        logArea.setPromptText("Activity and error log...");

        // Wire events
        browseBtn.setOnAction(e -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Select MP3 Music Folder");
            File chosen = chooser.showDialog(stage);
            if (chosen != null) {
                folderField.setText(chosen.getAbsolutePath());
            }
        });
        scanBtn.setOnAction(e -> scanFolder());
        copyFromSelectedBtn.setOnAction(e -> copyMetadataFromSelectedRow());
        previewBtn.setOnAction(e -> showPreviewDialog(stage, false));
        applySelectedBtn.setOnAction(e -> applyChanges(false));
        applyAllBtn.setOnAction(e -> applyChanges(true));
        clearEditorBtn.setOnAction(e -> clearEditor());
        exportCsvBtn.setOnAction(e -> exportCsv(stage));
        viewHistoryBtn.setOnAction(e -> showSqliteHistoryDialog(stage));

        SplitPane splitPane = new SplitPane();
        splitPane.setOrientation(javafx.geometry.Orientation.VERTICAL);
        VBox topPane = new VBox(6, table);
        VBox bottomPane = new VBox(8, editorTabs, actionBar, statusBar, logArea);
        bottomPane.setPadding(new Insets(6, 0, 0, 0));
        splitPane.getItems().addAll(topPane, bottomPane);
        splitPane.setDividerPositions(0.46);

        VBox root = new VBox(8, folderBar, splitPane);
        root.setPadding(new Insets(12));
        VBox.setVgrow(splitPane, Priority.ALWAYS);

        stage.setScene(new Scene(root, 1380, 920));
        stage.show();
    }

    private void configureTable() {
        table.setItems(filteredRows);
        table.setEditable(true);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setPlaceholder(new Label("No MP3 files loaded. Select a folder above and click 'Scan MP3s'."));

        // Selection listener updates artwork preview for first selected row
        table.getSelectionModel().selectedItemProperty().addListener((obs, oldRow, newRow) -> {
            if (newRow != null && artworkPreviewView != null) {
                Image img = metadataService.readFrontCoverImage(newRow.getPath());
                artworkPreviewView.setImage(img);
            }
        });

        // Context menu for quick row actions
        ContextMenu ctx = new ContextMenu();
        MenuItem copyItem = new MenuItem("Copy Metadata from This File into Editor");
        copyItem.setOnAction(e -> copyMetadataFromSelectedRow());
        MenuItem applySelItem = new MenuItem("Apply Editor Changes to Selected");
        applySelItem.setOnAction(e -> applyChanges(false));
        ctx.getItems().addAll(copyItem, applySelItem);
        table.setContextMenu(ctx);

        addReadOnlyCol("File", Mp3Row::getFileName, 210);
        addEditableCol("Title", Mp3Row::titleProperty, Field.TITLE, 165);
        addEditableCol("Artist", Mp3Row::artistProperty, Field.ARTIST, 145);
        addEditableCol("Album", Mp3Row::albumProperty, Field.ALBUM, 145);
        addEditableCol("Album Artist", Mp3Row::albumArtistProperty, Field.ALBUM_ARTIST, 120);
        addEditableCol("Genre", Mp3Row::genreProperty, Field.GENRE, 95);
        addEditableCol("Year", Mp3Row::yearProperty, Field.YEAR, 60);
        addEditableCol("Track", Mp3Row::trackProperty, Field.TRACK, 55);
        addEditableCol("Disc", Mp3Row::discProperty, Field.DISC, 50);
        addEditableCol("Copyright", Mp3Row::copyrightProperty, Field.COPYRIGHT, 120);
        addEditableCol("Publisher", Mp3Row::publisherProperty, Field.PUBLISHER, 110);
        addEditableCol("License", Mp3Row::licenseNameProperty, Field.LICENSE_NAME, 110);
        addReadOnlyCol("ID3", Mp3Row::getTagVersion, 95);
        addReadOnlyCol("Artwork", Mp3Row::getArtworkInfo, 125);
        addReadOnlyCol("Created", Mp3Row::getCreationDate, 130);
        addReadOnlyCol("Modified", Mp3Row::getModifiedDate, 130);
        addReadOnlyCol("Status", Mp3Row::getStatus, 95);
    }

    private void addReadOnlyCol(String title, Function<Mp3Row, String> getter, int width) {
        TableColumn<Mp3Row, String> col = new TableColumn<>(title);
        col.setCellValueFactory(d -> new SimpleStringProperty(getter.apply(d.getValue())));
        col.setPrefWidth(width);
        table.getColumns().add(col);
    }

    private void addEditableCol(String title, Function<Mp3Row, javafx.beans.property.StringProperty> prop,
                                Field field, int width) {
        TableColumn<Mp3Row, String> col = new TableColumn<>(title);
        col.setCellValueFactory(d -> prop.apply(d.getValue()));
        col.setCellFactory(TextFieldTableCell.forTableColumn());
        col.setPrefWidth(width);
        col.setOnEditCommit(event -> {
            Mp3Row row = event.getRowValue();
            String newVal = event.getNewValue() == null ? "" : event.getNewValue().trim();
            String oldVal = event.getOldValue() == null ? "" : event.getOldValue();
            if (Objects.equals(newVal, oldVal)) return;

            BulkUpdateRequest singleReq = new BulkUpdateRequest();
            singleReq.setCreateBackup(backupCheck.isSelected());
            if (newVal.isEmpty()) {
                singleReq.getFieldsToClear().add(field);
            } else {
                singleReq.getFieldUpdates().put(field, newVal);
            }

            try {
                metadataService.applyToFile(row, singleReq);
                historyService.recordChange(row.getPath().toString(), "INLINE_EDIT:" + field.name(), oldVal, newVal);
                table.refresh();
                statusLabel.setText("Saved inline edit (" + field.displayName() + ") to " + row.getFileName());
            } catch (Exception ex) {
                row.setStatus("Edit error");
                appendLog("Inline edit failed for " + row.getFileName() + ": " + ex.getMessage());
                alert("Failed to save inline edit: " + ex.getMessage());
            }
        });
        table.getColumns().add(col);
    }

    private TabPane buildEditorTabs(Stage stage) {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        tabs.getTabs().add(new Tab("1. Basic & Music Details", buildBasicTab()));
        tabs.getTabs().add(new Tab("2. Description, Copyright & Licence", buildDescriptionCopyrightTab()));
        tabs.getTabs().add(new Tab("3. IDs, Artwork & ID3 Version", buildArtworkAndIdTab(stage)));
        tabs.getTabs().add(new Tab("4. Bulk Tools, Rename & Timestamps", buildToolsAndPropertiesTab()));

        return tabs;
    }

    private VBox buildBasicTab() {
        GridPane grid = createFormGrid();
        addEditorField(grid, 0, 0, Field.TITLE);
        addEditorField(grid, 2, 0, Field.ARTIST);
        addEditorField(grid, 0, 1, Field.ALBUM);
        addEditorField(grid, 2, 1, Field.ALBUM_ARTIST);
        addEditorField(grid, 0, 2, Field.GENRE);
        addEditorField(grid, 2, 2, Field.YEAR);
        addEditorField(grid, 0, 3, Field.TRACK);
        addEditorField(grid, 2, 3, Field.DISC);

        // Preset bar
        presetCombo = new ComboBox<>();
        presetCombo.setPromptText("Load saved metadata template...");
        presetCombo.getItems().setAll(historyService.listPresetNames());
        Button loadPresetBtn = new Button("Load Preset");
        Button savePresetBtn = new Button("Save Current as Preset…");

        loadPresetBtn.setOnAction(e -> loadSelectedPreset());
        savePresetBtn.setOnAction(e -> saveCurrentAsPreset());

        HBox presetBar = new HBox(8, new Label("Templates:"), presetCombo, loadPresetBtn, savePresetBtn);
        presetBar.setAlignment(Pos.CENTER_LEFT);

        Label note = new Label("Tip: Leave fields blank to keep existing values, or tick 'Clear' next to a field to erase it in bulk. Double-click any cell in the table above for direct inline editing.");
        note.setStyle("-fx-text-fill: #555; -fx-font-size: 11px;");

        VBox box = new VBox(8, grid, presetBar, note);
        box.setPadding(new Insets(10));
        return box;
    }

    private VBox buildDescriptionCopyrightTab() {
        GridPane grid = createFormGrid();
        addEditorField(grid, 0, 0, Field.COMPOSER);
        addEditorField(grid, 2, 0, Field.COMMENT);
        addEditorField(grid, 0, 1, Field.COPYRIGHT);
        addEditorField(grid, 2, 1, Field.PUBLISHER);
        addEditorField(grid, 0, 2, Field.LABEL);
        addEditorField(grid, 2, 2, Field.LICENSE_NAME);
        addEditorField(grid, 0, 3, Field.LICENSE_URL);

        lyricsArea = new TextArea();
        lyricsArea.setPrefRowCount(2);
        lyricsArea.setPromptText("Enter lyrics (leave empty to keep existing)...");
        clearLyricsCheck = new CheckBox("Clear");

        HBox lyricsBox = new HBox(8, new Label("Lyrics:"), lyricsArea, clearLyricsCheck);
        lyricsBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(lyricsArea, Priority.ALWAYS);

        Label hint = new Label("Licence mapping: Copyright -> TCOP, Publisher -> TPUB, Label -> Record Label, License Information -> CUSTOM1, License URL -> Official Release/URL frame.");
        hint.setStyle("-fx-text-fill: #555; -fx-font-size: 11px;");

        VBox box = new VBox(8, grid, lyricsBox, hint);
        box.setPadding(new Insets(10));
        return box;
    }

    private HBox buildArtworkAndIdTab(Stage stage) {
        GridPane idGrid = createFormGrid();
        addEditorField(idGrid, 0, 0, Field.ISRC);
        addEditorField(idGrid, 0, 1, Field.ENCODER);
        addEditorField(idGrid, 0, 2, Field.ORIGINAL_ARTIST);

        id3VersionCombo = new ComboBox<>(FXCollections.observableArrayList(Id3TargetVersion.values()));
        id3VersionCombo.setValue(Id3TargetVersion.KEEP_EXISTING);
        idGrid.add(new Label("ID3 Format:"), 0, 3);
        idGrid.add(id3VersionCombo, 1, 3);

        // Artwork controls
        artworkActionCombo = new ComboBox<>(FXCollections.observableArrayList(ArtworkAction.values()));
        artworkActionCombo.setValue(ArtworkAction.KEEP);

        artworkPathField = new TextField();
        artworkPathField.setEditable(false);
        artworkPathField.setPromptText("Select JPG/PNG cover image...");

        Button browseArtBtn = new Button("Choose Image…");
        browseArtBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Select Album / Front Cover Image");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Image Files", "*.jpg", "*.jpeg", "*.png"));
            File f = fc.showOpenDialog(stage);
            if (f != null) {
                artworkPathField.setText(f.getAbsolutePath());
                artworkActionCombo.setValue(ArtworkAction.REPLACE_FRONT_COVER);
                artworkPreviewView.setImage(new Image(f.toURI().toString()));
            }
        });

        HBox artFileRow = new HBox(6, artworkPathField, browseArtBtn);
        HBox.setHgrow(artworkPathField, Priority.ALWAYS);

        VBox artControls = new VBox(8,
                new Label("Album Cover / Front Cover Bulk Action:"),
                artworkActionCombo,
                artFileRow,
                new Label("Select a row in the table to inspect its embedded cover art."));
        artControls.setPrefWidth(360);

        artworkPreviewView = new ImageView();
        artworkPreviewView.setFitWidth(130);
        artworkPreviewView.setFitHeight(130);
        artworkPreviewView.setPreserveRatio(true);

        StackPane previewFrame = new StackPane(artworkPreviewView);
        previewFrame.setPrefSize(140, 140);
        previewFrame.setStyle("-fx-border-color: #bbb; -fx-background-color: #f4f4f4;");

        HBox container = new HBox(18, idGrid, new Separator(javafx.geometry.Orientation.VERTICAL), artControls, previewFrame);
        container.setPadding(new Insets(10));
        HBox.setHgrow(idGrid, Priority.ALWAYS);
        return container;
    }

    private VBox buildToolsAndPropertiesTab() {
        // Row 1: Smart filename & cleanup tools
        autoTitleCheck = new CheckBox("Auto-generate Title from Filename");
        removeEmptyCheck = new CheckBox("Remove Unwanted / Empty Metadata Fields");

        parseFilenameCheck = new CheckBox("Parse Tags from Filename:");
        parsePatternField = new TextField("{artist} - {album} - {track} - {title}");
        parsePatternField.setPrefWidth(260);

        renameFilesCheck = new CheckBox("Bulk Rename Files:");
        renameTemplateField = new TextField("{artist} - {album} - {track} - {title}");
        renameTemplateField.setPrefWidth(260);

        HBox row1 = new HBox(12, autoTitleCheck, removeEmptyCheck, parseFilenameCheck, parsePatternField);
        row1.setAlignment(Pos.CENTER_LEFT);

        HBox row2 = new HBox(12, renameFilesCheck, renameTemplateField,
                new Label("Placeholders: {artist}, {albumartist}, {album}, {track}, {disc}, {title}, {genre}, {year}"));
        row2.setAlignment(Pos.CENTER_LEFT);

        // Row 3: Bulk Find & Replace
        findReplaceFieldCombo = new ComboBox<>(FXCollections.observableArrayList(Field.values()));
        findReplaceFieldCombo.setPromptText("Field to Find/Replace...");
        findTextField = new TextField();
        findTextField.setPromptText("Find text...");
        replaceTextField = new TextField();
        replaceTextField.setPromptText("Replace with...");
        findIgnoreCaseCheck = new CheckBox("Ignore case");
        findIgnoreCaseCheck.setSelected(true);

        HBox row3 = new HBox(8, new Label("Bulk Replace:"), findReplaceFieldCombo, findTextField, replaceTextField, findIgnoreCaseCheck);
        row3.setAlignment(Pos.CENTER_LEFT);

        // Row 4: Windows File System Creation & Modified Dates
        updateCreatedCheck = new CheckBox("Set Creation Date:");
        createdDateField = new TextField();
        createdDateField.setPromptText("yyyy-MM-dd HH:mm:ss");
        createdDateField.setPrefWidth(155);

        updateModifiedCheck = new CheckBox("Set Modified Date:");
        modifiedDateField = new TextField();
        modifiedDateField.setPromptText("yyyy-MM-dd HH:mm:ss");
        modifiedDateField.setPrefWidth(155);

        Button nowBtn = new Button("Fill Now");
        nowBtn.setOnAction(e -> {
            String nowStr = Mp3Row.formatTime(LocalDateTime.now());
            createdDateField.setText(nowStr);
            modifiedDateField.setText(nowStr);
        });

        preserveModifiedCheck = new CheckBox("Preserve Original Modified Date When Saving Tags");

        HBox row4 = new HBox(8, updateCreatedCheck, createdDateField, updateModifiedCheck, modifiedDateField, nowBtn, preserveModifiedCheck);
        row4.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(9, row1, row2, row3, row4);
        box.setPadding(new Insets(10));
        return box;
    }

    private GridPane createFormGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        ColumnConstraints c0 = new ColumnConstraints(115);
        ColumnConstraints c1 = new ColumnConstraints(260, 320, Double.MAX_VALUE);
        c1.setHgrow(Priority.ALWAYS);
        ColumnConstraints c2 = new ColumnConstraints(58);
        ColumnConstraints c3 = new ColumnConstraints(115);
        ColumnConstraints c4 = new ColumnConstraints(260, 320, Double.MAX_VALUE);
        c4.setHgrow(Priority.ALWAYS);
        ColumnConstraints c5 = new ColumnConstraints(58);
        grid.getColumnConstraints().addAll(c0, c1, c2, c3, c4, c5);
        return grid;
    }

    private void addEditorField(GridPane grid, int startCol, int row, Field field) {
        int colOffset = (startCol == 0) ? 0 : 3;
        TextField tf = new TextField();
        CheckBox clearCb = new CheckBox("Clear");
        clearCb.selectedProperty().addListener((obs, o, sel) -> tf.setDisable(sel));

        editorFields.put(field, tf);
        clearFieldChecks.put(field, clearCb);

        grid.add(new Label(field.displayName() + ":"), colOffset, row);
        grid.add(tf, colOffset + 1, row);
        grid.add(clearCb, colOffset + 2, row);
    }

    private BulkUpdateRequest buildRequestFromUi() {
        BulkUpdateRequest req = new BulkUpdateRequest();

        for (Map.Entry<Field, TextField> entry : editorFields.entrySet()) {
            Field f = entry.getKey();
            CheckBox clearCb = clearFieldChecks.get(f);
            if (clearCb != null && clearCb.isSelected()) {
                req.getFieldsToClear().add(f);
            } else {
                String txt = entry.getValue().getText();
                if (txt != null && !txt.isBlank()) {
                    req.getFieldUpdates().put(f, txt.trim());
                }
            }
        }

        if (clearLyricsCheck.isSelected()) {
            req.getFieldsToClear().add(Field.LYRICS);
        } else if (!lyricsArea.getText().isBlank()) {
            req.getFieldUpdates().put(Field.LYRICS, lyricsArea.getText().trim());
        }

        req.setTargetVersion(id3VersionCombo.getValue());
        req.setArtworkAction(artworkActionCombo.getValue());
        if (!artworkPathField.getText().isBlank()) {
            req.setArtworkFile(Path.of(artworkPathField.getText()));
        }

        req.setAutoTitleFromFilename(autoTitleCheck.isSelected());
        req.setRemoveEmptyFields(removeEmptyCheck.isSelected());
        req.setParseMetadataFromFilename(parseFilenameCheck.isSelected());
        req.setFilenameParsePattern(parsePatternField.getText());
        req.setRenameFiles(renameFilesCheck.isSelected());
        req.setRenameTemplate(renameTemplateField.getText());

        req.setFindReplaceField(findReplaceFieldCombo.getValue());
        req.setFindText(findTextField.getText());
        req.setReplaceText(replaceTextField.getText());
        req.setFindReplaceIgnoreCase(findIgnoreCaseCheck.isSelected());

        req.setUpdateCreationDate(updateCreatedCheck.isSelected());
        req.setNewCreationDate(createdDateField.getText());
        req.setUpdateModifiedDate(updateModifiedCheck.isSelected());
        req.setNewModifiedDate(modifiedDateField.getText());
        req.setPreserveOriginalModifiedDate(preserveModifiedCheck.isSelected());

        req.setCreateBackup(backupCheck.isSelected());
        return req;
    }

    private void scanFolder() {
        if (folderField.getText().isBlank()) {
            alert("Please select a folder first using Browse Folder…");
            return;
        }
        Path root = Path.of(folderField.getText());
        if (!Files.isDirectory(root)) {
            alert("The selected directory does not exist.");
            return;
        }

        allRows.clear();
        logArea.clear();
        progressBar.setVisible(true);
        progressBar.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
        statusLabel.setText("Scanning folder for MP3 files…");

        boolean isRecursive = recursiveCheck.isSelected();

        Task<List<Mp3Row>> task = new Task<>() {
            @Override
            protected List<Mp3Row> call() throws Exception {
                List<Mp3Row> results = new ArrayList<>();
                try (Stream<Path> stream = isRecursive ? Files.walk(root) : Files.list(root)) {
                    List<Path> mp3Paths = stream
                            .filter(Files::isRegularFile)
                            .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3"))
                            .sorted()
                            .toList();

                    int total = mp3Paths.size();
                    for (int i = 0; i < total; i++) {
                        Path p = mp3Paths.get(i);
                        updateProgress(i + 1, Math.max(1, total));
                        try {
                            results.add(metadataService.readMetadata(p));
                        } catch (Exception ex) {
                            Mp3Row errRow = new Mp3Row(p);
                            errRow.setStatus("Corrupted / Unreadable");
                            results.add(errRow);
                            Platform.runLater(() -> appendLog("SKIPPED (read error): " + p + " -> " + ex.getMessage()));
                        }
                    }
                }
                return results;
            }
        };

        progressBar.progressProperty().bind(task.progressProperty());

        task.setOnSucceeded(e -> {
            progressBar.progressProperty().unbind();
            progressBar.setVisible(false);
            allRows.setAll(task.getValue());
            long errors = allRows.stream().filter(r -> r.getStatus().startsWith("Corrupted")).count();
            statusLabel.setText("Screen 2: Loaded " + allRows.size() + " MP3 file(s) (" + errors + " skipped/corrupted).");
            appendLog("Scan complete: " + allRows.size() + " MP3 file(s) discovered.");
        });

        task.setOnFailed(e -> {
            progressBar.progressProperty().unbind();
            progressBar.setVisible(false);
            statusLabel.setText("Scan failed: " + task.getException().getMessage());
        });

        Thread t = new Thread(task, "mp3-scanner");
        t.setDaemon(true);
        t.start();
    }

    private void copyMetadataFromSelectedRow() {
        Mp3Row sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) {
            alert("Select a single MP3 row in the table first to copy its metadata.");
            return;
        }
        for (Field f : Field.values()) {
            if (f == Field.LYRICS) continue;
            TextField tf = editorFields.get(f);
            CheckBox cb = clearFieldChecks.get(f);
            if (cb != null) cb.setSelected(false);
            if (tf != null) tf.setText(metadataService.getFieldValue(sel, f));
        }
        clearLyricsCheck.setSelected(false);
        lyricsArea.setText(sel.getLyrics());
        statusLabel.setText("Copied metadata from '" + sel.getFileName() + "' into editor. Select target rows and click Apply.");
    }

    private void showPreviewDialog(Stage owner, boolean all) {
        List<Mp3Row> targets = getTargets(all);
        if (targets.isEmpty()) return;

        BulkUpdateRequest req = buildRequestFromUi();
        if (!req.hasAnyOperation()) {
            alert("Configure at least one metadata change, artwork update, rename rule, or timestamp update to preview.");
            return;
        }

        List<PreviewChangeItem> changes = metadataService.previewChanges(targets, req);

        Stage dialog = new Stage();
        dialog.initOwner(owner);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Preview Metadata & File Changes (" + changes.size() + " change(s) across " + targets.size() + " file(s))");

        TableView<PreviewChangeItem> previewTable = new TableView<>(FXCollections.observableArrayList(changes));
        previewTable.setPlaceholder(new Label("No effective differences detected for the selected files."));

        TableColumn<PreviewChangeItem, String> cFile = new TableColumn<>("File");
        cFile.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFileName()));
        cFile.setPrefWidth(230);

        TableColumn<PreviewChangeItem, String> cField = new TableColumn<>("Field / Property");
        cField.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFieldName()));
        cField.setPrefWidth(160);

        TableColumn<PreviewChangeItem, String> cOld = new TableColumn<>("Current Value");
        cOld.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getOldValue()));
        cOld.setPrefWidth(260);

        TableColumn<PreviewChangeItem, String> cNew = new TableColumn<>("New Value");
        cNew.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getNewValue()));
        cNew.setPrefWidth(260);

        previewTable.getColumns().addAll(cFile, cField, cOld, cNew);

        Button applyNowBtn = new Button("Confirm & Apply Changes");
        applyNowBtn.setStyle("-fx-font-weight: bold;");
        Button closeBtn = new Button("Cancel");

        applyNowBtn.setOnAction(e -> {
            dialog.close();
            applyChanges(all);
        });
        closeBtn.setOnAction(e -> dialog.close());

        HBox btnBar = new HBox(10, applyNowBtn, closeBtn);
        btnBar.setAlignment(Pos.CENTER_RIGHT);

        VBox layout = new VBox(10, previewTable, btnBar);
        layout.setPadding(new Insets(12));
        VBox.setVgrow(previewTable, Priority.ALWAYS);

        dialog.setScene(new Scene(layout, 950, 520));
        dialog.showAndWait();
    }

    private void applyChanges(boolean all) {
        List<Mp3Row> targets = getTargets(all);
        if (targets.isEmpty()) return;

        BulkUpdateRequest req = buildRequestFromUi();
        if (!req.hasAnyOperation()) {
            alert("Enter at least one metadata field or bulk option before applying.");
            return;
        }

        if (req.getArtworkAction() != ArtworkAction.KEEP
                && req.getArtworkAction() != ArtworkAction.REMOVE_ALL
                && (req.getArtworkFile() == null || !Files.isRegularFile(req.getArtworkFile()))) {
            alert("Please choose a valid JPG/PNG image file for the selected artwork action.");
            return;
        }

        progressBar.setVisible(true);
        statusLabel.setText("Updating " + targets.size() + " file(s)…");

        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() {
                AtomicInteger okCount = new AtomicInteger();
                int total = targets.size();
                for (int i = 0; i < total; i++) {
                    Mp3Row row = targets.get(i);
                    updateProgress(i + 1, total);
                    String beforeSummary = row.getArtist() + " - " + row.getTitle();
                    try {
                        metadataService.applyToFile(row, req);
                        okCount.incrementAndGet();
                        String afterSummary = row.getArtist() + " - " + row.getTitle() + " [" + row.getFileName() + "]";
                        historyService.recordChange(row.getPath().toString(), "BULK_UPDATE", beforeSummary, afterSummary);
                    } catch (Exception ex) {
                        Platform.runLater(() -> {
                            row.setStatus("Error");
                            appendLog("ERROR updating " + row.getPath() + ": " + ex.getMessage());
                        });
                    }
                }
                return okCount.get();
            }
        };

        progressBar.progressProperty().bind(task.progressProperty());

        task.setOnSucceeded(e -> {
            progressBar.progressProperty().unbind();
            progressBar.setVisible(false);
            table.refresh();
            int updated = task.getValue();
            statusLabel.setText("Completed: Updated " + updated + " of " + targets.size() + " MP3 file(s).");
            appendLog("Bulk update finished: " + updated + "/" + targets.size() + " succeeded.");
        });

        task.setOnFailed(e -> {
            progressBar.progressProperty().unbind();
            progressBar.setVisible(false);
            statusLabel.setText("Bulk update failed: " + task.getException().getMessage());
        });

        Thread t = new Thread(task, "mp3-bulk-updater");
        t.setDaemon(true);
        t.start();
    }

    private List<Mp3Row> getTargets(boolean all) {
        List<Mp3Row> targets = all
                ? new ArrayList<>(filteredRows)
                : new ArrayList<>(table.getSelectionModel().getSelectedItems());
        if (targets.isEmpty()) {
            alert(all ? "No MP3 files are loaded in the table." : "Select one or more MP3 rows in the table first.");
        }
        return targets;
    }

    private void clearEditor() {
        for (TextField tf : editorFields.values()) {
            tf.clear();
            tf.setDisable(false);
        }
        for (CheckBox cb : clearFieldChecks.values()) {
            cb.setSelected(false);
        }
        lyricsArea.clear();
        lyricsArea.setDisable(false);
        clearLyricsCheck.setSelected(false);
        id3VersionCombo.setValue(Id3TargetVersion.KEEP_EXISTING);
        artworkActionCombo.setValue(ArtworkAction.KEEP);
        artworkPathField.clear();
        autoTitleCheck.setSelected(false);
        removeEmptyCheck.setSelected(false);
        parseFilenameCheck.setSelected(false);
        renameFilesCheck.setSelected(false);
        findReplaceFieldCombo.setValue(null);
        findTextField.clear();
        replaceTextField.clear();
        updateCreatedCheck.setSelected(false);
        updateModifiedCheck.setSelected(false);
        preserveModifiedCheck.setSelected(false);
    }

    private void saveCurrentAsPreset() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Save Metadata Preset");
        dialog.setHeaderText("Save current editor values as a reusable template");
        dialog.setContentText("Preset name:");
        dialog.showAndWait().ifPresent(name -> {
            if (!name.isBlank()) {
                Mp3Row snapshot = new Mp3Row(Path.of("preset"));
                snapshot.setArtist(editorFields.get(Field.ARTIST).getText());
                snapshot.setAlbum(editorFields.get(Field.ALBUM).getText());
                snapshot.setAlbumArtist(editorFields.get(Field.ALBUM_ARTIST).getText());
                snapshot.setGenre(editorFields.get(Field.GENRE).getText());
                snapshot.setYear(editorFields.get(Field.YEAR).getText());
                snapshot.setCopyright(editorFields.get(Field.COPYRIGHT).getText());
                snapshot.setPublisher(editorFields.get(Field.PUBLISHER).getText());
                snapshot.setLabel(editorFields.get(Field.LABEL).getText());
                snapshot.setLicenseName(editorFields.get(Field.LICENSE_NAME).getText());
                snapshot.setLicenseUrl(editorFields.get(Field.LICENSE_URL).getText());
                historyService.savePreset(name.trim(), snapshot);
                presetCombo.getItems().setAll(historyService.listPresetNames());
                presetCombo.setValue(name.trim());
                statusLabel.setText("Saved preset '" + name.trim() + "' to local SQLite database.");
            }
        });
    }

    private void loadSelectedPreset() {
        String name = presetCombo.getValue();
        if (name == null || name.isBlank()) return;
        Mp3Row p = historyService.loadPreset(name);
        if (p != null) {
            editorFields.get(Field.ARTIST).setText(p.getArtist());
            editorFields.get(Field.ALBUM).setText(p.getAlbum());
            editorFields.get(Field.ALBUM_ARTIST).setText(p.getAlbumArtist());
            editorFields.get(Field.GENRE).setText(p.getGenre());
            editorFields.get(Field.YEAR).setText(p.getYear());
            editorFields.get(Field.COPYRIGHT).setText(p.getCopyright());
            editorFields.get(Field.PUBLISHER).setText(p.getPublisher());
            editorFields.get(Field.LABEL).setText(p.getLabel());
            editorFields.get(Field.LICENSE_NAME).setText(p.getLicenseName());
            editorFields.get(Field.LICENSE_URL).setText(p.getLicenseUrl());
            statusLabel.setText("Loaded preset '" + name + "'.");
        }
    }

    private void showSqliteHistoryDialog(Stage owner) {
        List<String> entries = historyService.getRecentHistory(200);
        Stage dialog = new Stage();
        dialog.initOwner(owner);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Local SQLite Metadata Audit History");

        TextArea area = new TextArea(entries.isEmpty()
                ? "No history recorded yet."
                : String.join(System.lineSeparator(), entries));
        area.setEditable(false);

        VBox box = new VBox(10, new Label("Recent metadata updates stored in ~/.mp3-metadata-manager/history.db:"), area);
        box.setPadding(new Insets(12));
        VBox.setVgrow(area, Priority.ALWAYS);

        dialog.setScene(new Scene(box, 880, 460));
        dialog.showAndWait();
    }

    private void applyTableFilter(String query) {
        if (query == null || query.isBlank()) {
            filteredRows.setPredicate(r -> true);
            return;
        }
        String q = query.toLowerCase(Locale.ROOT).trim();
        filteredRows.setPredicate(r ->
                r.getFileName().toLowerCase(Locale.ROOT).contains(q)
                        || r.getTitle().toLowerCase(Locale.ROOT).contains(q)
                        || r.getArtist().toLowerCase(Locale.ROOT).contains(q)
                        || r.getAlbum().toLowerCase(Locale.ROOT).contains(q)
                        || r.getGenre().toLowerCase(Locale.ROOT).contains(q));
    }

    private void exportCsv(Stage stage) {
        if (allRows.isEmpty()) {
            alert("No rows to export.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Complete MP3 Metadata Report");
        chooser.setInitialFileName("mp3-metadata-report.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File out = chooser.showSaveDialog(stage);
        if (out == null) return;

        try (var writer = Files.newBufferedWriter(out.toPath())) {
            writer.write("File,Path,Title,Artist,Album,AlbumArtist,Genre,Year,Track,Disc,Composer,Comment,Copyright,Publisher,Label,LicenseName,LicenseUrl,ISRC,Encoder,OriginalArtist,ID3Version,Artwork,CreatedDate,ModifiedDate,Status
");
            for (Mp3Row r : allRows) {
                writer.write(String.join(",",
                        csv(r.getFileName()), csv(r.getPath().toString()), csv(r.getTitle()), csv(r.getArtist()),
                        csv(r.getAlbum()), csv(r.getAlbumArtist()), csv(r.getGenre()), csv(r.getYear()),
                        csv(r.getTrack()), csv(r.getDisc()), csv(r.getComposer()), csv(r.getComment()),
                        csv(r.getCopyright()), csv(r.getPublisher()), csv(r.getLabel()),
                        csv(r.getLicenseName()), csv(r.getLicenseUrl()), csv(r.getIsrc()),
                        csv(r.getEncoder()), csv(r.getOriginalArtist()), csv(r.getTagVersion()),
                        csv(r.getArtworkInfo()), csv(r.getCreationDate()), csv(r.getModifiedDate()),
                        csv(r.getStatus())) + "
");
            }
            statusLabel.setText("Exported CSV report to: " + out.getAbsolutePath());
        } catch (Exception ex) {
            alert("CSV export failed: " + ex.getMessage());
        }
    }

    private String csv(String v) {
        return """ + Objects.toString(v, "").replace(""", """") + """;
    }

    private void appendLog(String msg) {
        logArea.appendText(Instant.now() + "  " + msg + System.lineSeparator());
    }

    private void alert(String msg) {
        new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK).showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
