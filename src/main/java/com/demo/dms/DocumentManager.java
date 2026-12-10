package com.demo.dms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public final class DocumentManager {
    private final Repository repository;

    public DocumentManager(Repository repository) {
        this.repository = repository;
    }

    public List<Document> list(boolean archived, String keyword, String type, String tag) {
        String query = clean(keyword, "Keyword", 255);
        String format = clean(type, "File type", 32).toUpperCase(Locale.ROOT);
        String label = normalizeTag(tag);
        return query.isEmpty() && format.isEmpty() && label.isEmpty()
                ? repository.list(archived) : repository.search(archived, query, format, label);
    }

    public Document details(long id) {
        return repository.find(id).orElseThrow(() -> new CatalogException("This catalog entry no longer exists."));
    }

    public void add(DocumentData data) {
        if (repository.addAll(List.of(validate(data))) == 0) {
            throw new CatalogException("This file path is already in the catalog, including archived records.");
        }
    }

    public ImportResult importFiles(List<Path> files) {
        List<DocumentData> documents = new ArrayList<>();
        for (Path file : files) {
            if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
                throw new CatalogException("Choose a readable file. The file is unavailable: " + file.getFileName());
            }
            String name = file.getFileName().toString();
            int dot = name.lastIndexOf('.');
            String type = dot > 0 && dot < name.length() - 1 ? name.substring(dot + 1) : "FILE";
            documents.add(validate(new DocumentData(name, type, file.toAbsolutePath().toString(), "", List.of())));
        }
        return importDocuments(documents);
    }

    public ImportResult importProjectOne(Path file) {
        List<DocumentData> documents = new ArrayList<>();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                if (lineNumber == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                String[] values = line.split("\t", -1);
                if (values.length != 5 || !values[0].matches("[0-9]+")) {
                    throw new CatalogException("Project 1 import has an invalid record on line " + lineNumber + ".");
                }
                try {
                    String name = required(values[1], "Name", 255);
                    Path oldPath = absolutePath(required(values[3], "File path", 2048));
                    if (!Files.isRegularFile(oldPath) && (oldPath.getFileName() == null
                            || !oldPath.getFileName().toString().equalsIgnoreCase(name))) {
                        oldPath = oldPath.resolve(name);
                    }
                    documents.add(validate(new DocumentData(name, values[2], oldPath.toString(), values[4], List.of())));
                } catch (CatalogException e) {
                    throw new CatalogException("Project 1 import, line " + lineNumber + ". " + e.getMessage(), e);
                }
            }
        } catch (IOException e) {
            throw new CatalogException("Could not read the Project 1 text file as UTF-8.", e);
        }
        return importDocuments(documents);
    }

    public void update(long id, DocumentData data) {
        if (!repository.update(id, validate(data))) {
            throw new CatalogException("Only active entries can be edited. Refresh the list and try again.");
        }
    }

    public void archive(long id) {
        changeArchiveStatus(id, true);
    }

    public void restore(long id) {
        changeArchiveStatus(id, false);
    }

    public void deleteArchived(long id) {
        if (!repository.deleteArchived(id)) {
            throw new CatalogException("Select a current archived entry before removing it.");
        }
    }

    private void changeArchiveStatus(long id, boolean archived) {
        if (!repository.changeArchived(id, archived)) {
            throw new CatalogException("The entry has already moved or been removed. Refresh the list.");
        }
    }

    private ImportResult importDocuments(List<DocumentData> documents) {
        int added = repository.addAll(documents);
        return new ImportResult(added, documents.size() - added);
    }

    private static DocumentData validate(DocumentData data) {
        String name = required(data.name(), "Name", 255);
        String type = required(data.type(), "File type", 32).toUpperCase(Locale.ROOT);
        type = clean(type, "File type", 32);
        String path = required(data.path(), "File path", 2048);
        String normalizedPath = clean(absolutePath(path).toString(), "File path", 2048);
        String description = clean(data.description(), "Notes", 2048);
        var tags = new LinkedHashSet<String>();
        for (String tag : data.tags()) {
            String label = normalizeTag(tag);
            if (!label.isEmpty()) {
                tags.add(label);
            }
        }
        if (String.join(",", tags).length() > 510) {
            throw new CatalogException("Shorten the tags to fit the catalog entry.");
        }
        return new DocumentData(name, type, normalizedPath, description, List.copyOf(tags));
    }

    private static Path absolutePath(String path) {
        try {
            Path parsed = Path.of(path);
            if (!parsed.isAbsolute()) {
                throw new CatalogException("Enter a full file path, or choose a file with Browse.");
            }
            return parsed.normalize();
        } catch (InvalidPathException e) {
            throw new CatalogException("Enter a valid file path.", e);
        }
    }

    private static String normalizeTag(String tag) {
        String label = clean(tag.strip().toLowerCase(Locale.ROOT), "Tag", 32);
        if (label.contains(",") || label.chars().anyMatch(Character::isISOControl)) {
            throw new CatalogException("Use one tag at a time for filtering and separate tags with commas when editing.");
        }
        return label;
    }

    private static String required(String value, String label, int max) {
        String result = clean(value, label, max);
        if (result.isEmpty()) {
            throw new CatalogException(label + " is required.");
        }
        return result;
    }

    private static String clean(String value, String label, int max) {
        String result = value.strip();
        if (result.length() > max) {
            throw new CatalogException(label + " must be " + max + " characters or fewer.");
        }
        return result;
    }

    public record ImportResult(int added, int duplicates) {
    }
}
