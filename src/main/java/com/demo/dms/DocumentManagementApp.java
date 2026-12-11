package com.demo.dms;

import java.awt.EventQueue;
import java.nio.file.Path;
import javax.swing.JOptionPane;

public final class DocumentManagementApp {
    private DocumentManagementApp() {
    }

    public static void main(String[] args) {
        try {
            Path database = Path.of(System.getProperty("catalog.database", "data/library"));
            DocumentManager manager = new DocumentManager(new DerbyDocumentRepository(database));
            EventQueue.invokeLater(() -> {
                CatalogTheme.install();
                new CatalogFrame(manager).setVisible(true);
            });
        } catch (CatalogException e) {
            System.err.println(e.getMessage());
            EventQueue.invokeLater(() -> JOptionPane.showMessageDialog(null, e.getMessage(),
                    "Could not open Document Catalog", JOptionPane.ERROR_MESSAGE));
        }
    }
}
