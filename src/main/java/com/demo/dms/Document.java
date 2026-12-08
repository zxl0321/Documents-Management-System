package com.demo.dms;

import java.time.LocalDateTime;

public abstract class Document {
    private final long id;
    private final DocumentData data;
    private final boolean archived;
    private final LocalDateTime modified;

    protected Document(long id, DocumentData data, boolean archived, LocalDateTime modified) {
        this.id = id;
        this.data = data;
        this.archived = archived;
        this.modified = modified;
    }

    public long id() {
        return id;
    }

    public DocumentData data() {
        return data;
    }

    public boolean archived() {
        return archived;
    }

    public LocalDateTime modified() {
        return modified;
    }

    public abstract String category();
}
