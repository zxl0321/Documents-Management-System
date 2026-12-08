package com.demo.dms;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;

public final class DocumentFactory {
    private static final Set<String> IMAGE_TYPES = Set.of("JPG", "JPEG", "PNG", "GIF", "BMP", "WEBP", "SVG");

    private DocumentFactory() {
    }

    public static Document create(long id, DocumentData data, boolean archived, LocalDateTime modified) {
        if (IMAGE_TYPES.contains(data.type().toUpperCase(Locale.ROOT))) {
            return new ImageDocument(id, data, archived, modified);
        }
        return new GeneralDocument(id, data, archived, modified);
    }
}
