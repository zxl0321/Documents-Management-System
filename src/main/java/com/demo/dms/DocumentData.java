package com.demo.dms;

import java.util.List;

public record DocumentData(String name, String type, String path, String description, List<String> tags) {
    public DocumentData {
        tags = List.copyOf(tags);
    }
}
