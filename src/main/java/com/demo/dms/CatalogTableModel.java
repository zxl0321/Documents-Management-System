package com.demo.dms;

import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.table.AbstractTableModel;

final class CatalogTableModel extends AbstractTableModel {
    private static final String[] HEADINGS = {"Document", "Type", "Tags", "Updated"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private List<Document> documents = List.of();

    void replace(List<Document> documents) {
        this.documents = List.copyOf(documents);
        fireTableDataChanged();
    }

    Document documentAt(int row) {
        return documents.get(row);
    }

    @Override
    public int getRowCount() {
        return documents.size();
    }

    @Override
    public int getColumnCount() {
        return HEADINGS.length;
    }

    @Override
    public String getColumnName(int column) {
        return HEADINGS[column];
    }

    @Override
    public Object getValueAt(int row, int column) {
        Document document = documentAt(row);
        return switch (column) {
            case 0 -> document.data().name();
            case 1 -> document.data().type();
            case 2 -> String.join(", ", document.data().tags());
            case 3 -> TIME.format(document.modified());
            default -> throw new IllegalArgumentException("Invalid column: " + column);
        };
    }
}
