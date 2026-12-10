package com.demo.dms;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

final class DocumentEditor extends JPanel {
    private final JTextField name = new JTextField(32);
    private final JTextField type = new JTextField(32);
    private final JTextField path = new JTextField(32);
    private final JTextField tags = new JTextField(32);
    private final JTextArea notes = new JTextArea(4, 32);

    private DocumentEditor(DocumentData initial) {
        super(new GridBagLayout());
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        notes.setMargin(new Insets(6, 9, 6, 9));
        if (initial != null) {
            name.setText(initial.name());
            type.setText(initial.type());
            path.setText(initial.path());
            tags.setText(String.join(", ", initial.tags()));
            notes.setText(initial.description());
        }
        JButton browse = new JButton("Browse...");
        CatalogTheme.styleButton(browse, CatalogTheme.Tone.SECONDARY);
        browse.addActionListener(event -> choosePath());
        JPanel pathField = new JPanel(new BorderLayout(6, 0));
        pathField.add(path, BorderLayout.CENTER);
        pathField.add(browse, BorderLayout.EAST);
        row(0, "Name", name, name);
        row(1, "File type", type, type);
        row(2, "Full file path", pathField, path);
        row(3, "Tags (comma-separated)", tags, tags);
        JScrollPane noteScroll = new JScrollPane(notes);
        noteScroll.setBorder(BorderFactory.createLineBorder(CatalogTheme.RULE, 1, true));
        row(4, "Notes", noteScroll, notes);
    }

    static boolean show(CatalogFrame owner, String title, DocumentData initial, Consumer<DocumentData> save) {
        DocumentEditor form = new DocumentEditor(initial);
        while (true) {
            int choice = JOptionPane.showOptionDialog(owner, form, title, JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE, null, new String[]{"Save entry", "Cancel"}, "Save entry");
            if (choice != JOptionPane.OK_OPTION) {
                return false;
            }
            try {
                save.accept(form.values());
                return true;
            } catch (CatalogException e) {
                owner.showError(e);
            }
        }
    }

    private void row(int index, String title, java.awt.Component field, java.awt.Component input) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = index;
        constraints.gridx = 0;
        constraints.anchor = GridBagConstraints.NORTHWEST;
        constraints.insets = new Insets(5, 2, 5, 10);
        JLabel label = new JLabel(title);
        label.setLabelFor(input);
        add(label, constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(5, 0, 5, 2);
        add(field, constraints);
    }

    private void choosePath() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path selected = chooser.getSelectedFile().toPath().toAbsolutePath();
        path.setText(selected.toString());
        String filename = selected.getFileName().toString();
        if (name.getText().isBlank()) {
            name.setText(filename);
        }
        if (type.getText().isBlank()) {
            int dot = filename.lastIndexOf('.');
            type.setText(dot > 0 && dot < filename.length() - 1
                    ? filename.substring(dot + 1).toUpperCase(Locale.ROOT) : "FILE");
        }
    }

    private DocumentData values() {
        return new DocumentData(name.getText(), type.getText(), path.getText(), notes.getText(),
                Arrays.asList(tags.getText().split(",")));
    }
}
