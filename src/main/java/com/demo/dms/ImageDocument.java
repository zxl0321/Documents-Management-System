package com.demo.dms;

import java.time.LocalDateTime;

public final class ImageDocument extends Document {
    ImageDocument(long id, DocumentData data, boolean archived, LocalDateTime modified) {
        super(id, data, archived, modified);
    }

    @Override
    public String category() {
        return "Image";
    }
}
