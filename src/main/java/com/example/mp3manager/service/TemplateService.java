package com.example.mp3manager.service;

import com.example.mp3manager.model.BulkUpdateRequest.Field;
import com.example.mp3manager.model.Mp3Row;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TemplateService {

    private static final String INVALID_WIN_CHARS = "[\\\\/:*?\"<>|]";

    /**
     * Converts filename (without .mp3) into a readable title.
     * Example: "01_-_My_Awesome_Song.mp3" -> "My Awesome Song"
     */
    public String titleFromFilename(String fileName) {
        String base = stripExtension(fileName);
        base = base.replace('_', ' ');
        base = base.replaceAll("^\\d{1,3}[\\s._-]+", "");
        return base.trim().replaceAll("\\s{2,}", " ");
    }

    /**
     * Parses metadata fields from filename using placeholders like:
     * {artist} - {album} - {track} - {title}
     */
    public Map<Field, String> parseFromFilename(String fileName, String patternTemplate) {
        Map<Field, String> extracted = new EnumMap<>(Field.class);
        if (patternTemplate == null || patternTemplate.isBlank()) return extracted;

        String base = stripExtension(fileName);
        List<String> tokens = new ArrayList<>();
        Matcher tokenMatcher = Pattern.compile("\\{(artist|album|albumartist|track|disc|title|genre|year|composer)\\}",
                Pattern.CASE_INSENSITIVE).matcher(patternTemplate);

        StringBuilder regexBuilder = new StringBuilder("^");
        int lastEnd = 0;
        while (tokenMatcher.find()) {
            String literal = patternTemplate.substring(lastEnd, tokenMatcher.start());
            regexBuilder.append(Pattern.quote(literal));
            String tokenName = tokenMatcher.group(1).toLowerCase(Locale.ROOT);
            tokens.add(tokenName);
            if (tokenName.equals("track") || tokenName.equals("disc") || tokenName.equals("year")) {
                regexBuilder.append("(\\d+)");
            } else {
                regexBuilder.append("(.+?)");
            }
            lastEnd = tokenMatcher.end();
        }
        regexBuilder.append(Pattern.quote(patternTemplate.substring(lastEnd))).append("$");

        Matcher fileMatcher = Pattern.compile(regexBuilder.toString(), Pattern.CASE_INSENSITIVE).matcher(base);
        if (fileMatcher.matches()) {
            for (int i = 0; i < tokens.size(); i++) {
                String val = fileMatcher.group(i + 1).trim();
                Field f = mapTokenToField(tokens.get(i));
                if (f != null && !val.isEmpty()) {
                    extracted.put(f, val);
                }
            }
        }
        return extracted;
    }

    /**
     * Formats a new filename (including .mp3) from row metadata and template.
     */
    public String formatFilename(Mp3Row row, String template) {
        if (template == null || template.isBlank()) return row.getFileName();
        String result = template;
        result = replaceToken(result, "{artist}", fallback(row.getArtist(), "Unknown Artist"));
        result = replaceToken(result, "{albumartist}", fallback(row.getAlbumArtist(), fallback(row.getArtist(), "Unknown Artist")));
        result = replaceToken(result, "{album}", fallback(row.getAlbum(), "Unknown Album"));
        result = replaceToken(result, "{title}", fallback(row.getTitle(), stripExtension(row.getFileName())));
        result = replaceToken(result, "{genre}", fallback(row.getGenre(), "Unknown"));
        result = replaceToken(result, "{year}", fallback(row.getYear(), "0000"));
        result = replaceToken(result, "{composer}", fallback(row.getComposer(), ""));
        result = replaceToken(result, "{track}", padNumber(row.getTrack(), 2));
        result = replaceToken(result, "{disc}", padNumber(row.getDisc(), 1));

        result = result.replaceAll(INVALID_WIN_CHARS, "_").trim();
        result = result.replaceAll("\\s{2,}", " ");
        if (result.isEmpty()) result = stripExtension(row.getFileName());
        if (!result.toLowerCase(Locale.ROOT).endsWith(".mp3")) {
            result += ".mp3";
        }
        return result;
    }

    private Field mapTokenToField(String token) {
        return switch (token) {
            case "artist" -> Field.ARTIST;
            case "albumartist" -> Field.ALBUM_ARTIST;
            case "album" -> Field.ALBUM;
            case "track" -> Field.TRACK;
            case "disc" -> Field.DISC;
            case "title" -> Field.TITLE;
            case "genre" -> Field.GENRE;
            case "year" -> Field.YEAR;
            case "composer" -> Field.COMPOSER;
            default -> null;
        };
    }

    private String replaceToken(String source, String token, String replacement) {
        return Pattern.compile(Pattern.quote(token), Pattern.CASE_INSENSITIVE)
                .matcher(source)
                .replaceAll(Matcher.quoteReplacement(replacement));
    }

    private String padNumber(String raw, int width) {
        if (raw == null || raw.isBlank()) return "0".repeat(width);
        String digits = raw.contains("/") ? raw.substring(0, raw.indexOf('/')) : raw;
        digits = digits.replaceAll("\\D", "");
        if (digits.isEmpty()) return "0".repeat(width);
        try {
            int n = Integer.parseInt(digits);
            return String.format("%0" + width + "d", n);
        } catch (NumberFormatException e) {
            return digits;
        }
    }

    private String fallback(String v, String def) {
        return (v == null || v.isBlank()) ? def : v.trim();
    }

    public static String stripExtension(String fileName) {
        int idx = fileName.lastIndexOf('.');
        return idx > 0 ? fileName.substring(0, idx) : fileName;
    }
}
