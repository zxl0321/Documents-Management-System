package com.demo.dms;

import java.util.List;
import java.util.Optional;

public interface Repository {
    List<Document> list(boolean archived);
    List<Document> search(boolean archived, String keyword, String type, String tag);
    Optional<Document> find(long id);
    int addAll(List<DocumentData> documents);
    boolean update(long id, DocumentData data);
    boolean changeArchived(long id, boolean archived);
    boolean deleteArchived(long id);
}
