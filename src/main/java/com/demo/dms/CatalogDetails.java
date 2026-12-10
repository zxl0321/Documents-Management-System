package com.demo.dms;

import java.awt.Color;
import java.awt.Insets;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

final class CatalogDetails extends JTextPane {
    private static final SimpleAttributeSet LABEL = textStyle(CatalogTheme.MUTED, 12, true);
    private static final SimpleAttributeSet VALUE = textStyle(CatalogTheme.INK, 13, false);
    private static final SimpleAttributeSet NAME = textStyle(CatalogTheme.INK, 17, true);

    CatalogDetails() {
        setEditable(false);
        setFont(CatalogTheme.BODY);
        setBackground(Color.WHITE);
        setMargin(new Insets(9, 17, 12, 17));
        getAccessibleContext().setAccessibleName("Selected document details");
        setDocumentDetails(null);
    }

    void setDocumentDetails(Document document) {
        setText("");
        if (document == null) {
            append("Select a document to view its details.", VALUE, 0);
        } else {
            DocumentData data = document.data();
            append(data.name(), NAME, 0);
            field("Type and category", data.type() + " / " + document.category());
            field("Tags", String.join(", ", data.tags()));
            field("File path", data.path());
            field("Notes", data.description());
        }
        setCaretPosition(0);
    }

    private void field(String label, String value) {
        append("\n" + label + "\n", LABEL, 9);
        append(value.isBlank() ? "None" : value, VALUE, 2);
    }

    private void append(String text, SimpleAttributeSet style, int spaceAbove) {
        var document = getStyledDocument();
        int start = document.getLength();
        try {
            document.insertString(start, text, style);
            int paragraphStart = text.startsWith("\n") ? start + 1 : start;
            SimpleAttributeSet spacing = new SimpleAttributeSet();
            StyleConstants.setSpaceAbove(spacing, spaceAbove);
            document.setParagraphAttributes(paragraphStart,
                    text.length() - (paragraphStart - start), spacing, false);
        } catch (BadLocationException e) {
            throw new IllegalStateException("Could not display document details.", e);
        }
    }

    private static SimpleAttributeSet textStyle(Color color, int size, boolean bold) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, CatalogTheme.BODY.getFamily());
        StyleConstants.setForeground(style, color);
        StyleConstants.setFontSize(style, size);
        StyleConstants.setBold(style, bold);
        return style;
    }
}
