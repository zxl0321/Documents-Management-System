package com.demo.dms;

import static com.demo.dms.CatalogTheme.BODY;
import static com.demo.dms.CatalogTheme.INK;
import static com.demo.dms.CatalogTheme.MUTED;
import static com.demo.dms.CatalogTheme.RULE;
import static com.demo.dms.CatalogTheme.SELECTED;
import static com.demo.dms.CatalogTheme.SURFACE;
import static com.demo.dms.CatalogTheme.TEAL;
import static com.demo.dms.CatalogTheme.Tone.PRIMARY;
import static com.demo.dms.CatalogTheme.Tone.SECONDARY;
import static com.demo.dms.CatalogTheme.Tone.TAB;
import static com.demo.dms.CatalogTheme.styleButton;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

final class CatalogFrame extends JFrame {
    private static final Font DISPLAY = new Font("Georgia", Font.PLAIN, 30);

    private final DocumentManager manager;
    private final CatalogTableModel model = new CatalogTableModel();
    private final JTable table = new JTable(model) {
        @Override
        public String getToolTipText(MouseEvent event) {
            int row = rowAtPoint(event.getPoint());
            int column = columnAtPoint(event.getPoint());
            return row >= 0 && column >= 0 ? getValueAt(row, column).toString() : null;
        }
    };
    private final JTextField keyword = new JTextField(16);
    private final JTextField type = new JTextField(5);
    private final JTextField tag = new JTextField(9);
    private final JLabel section = new JLabel();
    private final JLabel sectionCount = new JLabel();
    private final JLabel status = new JLabel(" ");
    private final CatalogDetails details = new CatalogDetails();
    private final JButton open = new JButton("Open file");
    private final JButton edit = new JButton("Edit");
    private final JButton archive = new JButton("Archive");
    private final JButton restore = new JButton("Restore");
    private final JButton remove = new JButton("Remove entry");
    private final JButton add = new JButton("New entry");
    private final JButton importFiles = new JButton("Import files");
    private final JMenuItem legacy = new JMenuItem("Import Project 1 data...");
    private final JToggleButton library = new JToggleButton("Library", true);
    private final JToggleButton archiveView = new JToggleButton("Archive");
    private final JButton search = new JButton("Search");
    private final JButton clear = new JButton("Clear");
    private Filters applied = new Filters("", "", "");
    private boolean archived;
    private boolean importing;

    CatalogFrame(DocumentManager manager) {
        super("Document Catalog");
        this.manager = manager;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(980, 700));
        setSize(1150, 780);
        setLocationByPlatform(true);
        JMenuBar menu = new JMenuBar();
        menu.setBackground(Color.WHITE);
        menu.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, RULE));
        JMenu file = new JMenu("File");
        file.setMnemonic('F');
        file.setBorder(new EmptyBorder(4, 13, 4, 13));
        legacy.addActionListener(event -> importProjectOne());
        file.add(legacy);
        menu.add(file);
        setJMenuBar(menu);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(SURFACE);
        root.add(header(), BorderLayout.NORTH);
        root.add(content(), BorderLayout.CENTER);
        status.setFont(BODY);
        status.setForeground(MUTED);
        status.setBorder(new EmptyBorder(0, 24, 12, 24));
        root.add(status, BorderLayout.SOUTH);
        setContentPane(root);
        bindActions();
        perform(() -> reload(null, null));
    }

    private JPanel header() {
        JPanel header = new JPanel(new BorderLayout(20, 0));
        header.setBackground(INK);
        header.setBorder(new EmptyBorder(17, 24, 17, 24));
        JLabel title = new JLabel("Document Catalog");
        title.setFont(DISPLAY);
        title.setForeground(Color.WHITE);
        header.add(title, BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 3));
        actions.setOpaque(false);
        styleButton(add, SECONDARY);
        styleButton(importFiles, PRIMARY);
        actions.add(add);
        actions.add(importFiles);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel content() {
        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(13, 23, 10, 23));
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);

        library.getAccessibleContext().setAccessibleDescription("Show active documents");
        archiveView.getAccessibleContext().setAccessibleDescription("Show archived documents");
        ButtonGroup group = new ButtonGroup();
        group.add(library);
        group.add(archiveView);
        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tabs.setOpaque(false);
        styleButton(library, TAB);
        styleButton(archiveView, TAB);
        tabs.add(library);
        tabs.add(archiveView);
        library.addActionListener(event -> switchView(false));
        archiveView.addActionListener(event -> switchView(true));
        top.add(tabs, BorderLayout.NORTH);
        top.add(filters(), BorderLayout.CENTER);
        content.add(top, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, records(), inspector());
        split.setBorder(null);
        split.setBackground(SURFACE);
        split.setResizeWeight(0.7);
        split.setDividerSize(10);
        split.setDividerLocation(705);
        split.setOneTouchExpandable(false);
        content.add(split, BorderLayout.CENTER);
        return content;
    }

    private JPanel filters() {
        JPanel filters = new JPanel(new GridBagLayout());
        filters.setBackground(Color.WHITE);
        filters.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(RULE, 1, true), new EmptyBorder(8, 13, 10, 13)));
        filterControl(filters, input("Keyword", keyword), 0, 1.0);
        filterControl(filters, input("File type", type), 1, 0.24);
        filterControl(filters, input("Tag", tag), 2, 0.48);
        styleButton(search, PRIMARY);
        styleButton(clear, SECONDARY);
        search.addActionListener(event -> perform(this::applyFilters));
        clear.addActionListener(event -> {
            keyword.setText("");
            type.setText("");
            tag.setText("");
            perform(this::applyFilters);
        });
        for (JTextField field : List.of(keyword, type, tag)) {
            field.addActionListener(event -> search.doClick());
        }
        filterControl(filters, search, 3, 0);
        filterControl(filters, clear, 4, 0);
        return filters;
    }

    private JPanel records() {
        JPanel list = card(new BorderLayout());
        list.setMinimumSize(new Dimension(535, 310));
        JPanel heading = new JPanel(new BorderLayout());
        heading.setBorder(new EmptyBorder(13, 15, 13, 15));
        heading.setBackground(Color.WHITE);
        section.setFont(BODY.deriveFont(Font.BOLD, 17f));
        section.setForeground(INK);
        sectionCount.setFont(BODY);
        sectionCount.setForeground(MUTED);
        heading.add(section, BorderLayout.WEST);
        heading.add(sectionCount, BorderLayout.EAST);
        list.add(heading, BorderLayout.NORTH);

        table.setFont(BODY);
        table.setFillsViewportHeight(true);
        table.setRowHeight(39);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(SELECTED);
        table.setSelectionForeground(INK);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setShowGrid(false);
        table.setAutoCreateRowSorter(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 35));
        table.getAccessibleContext().setAccessibleName("Catalog entries");
        int[] widths = {340, 84, 150, 150};
        TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
        for (int column = 0; column < widths.length; column++) {
            table.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
            table.getColumnModel().getColumn(column).setHeaderRenderer((component, value, selected, focus, row, col) -> {
                var label = (JLabel) header.getTableCellRendererComponent(component, value, selected, focus, row, col);
                label.setBackground(SURFACE);
                label.setForeground(INK);
                label.setFont(BODY.deriveFont(Font.BOLD, 12f));
                label.setHorizontalAlignment(col == 1 ? SwingConstants.CENTER : SwingConstants.LEFT);
                label.setBorder(new EmptyBorder(0, 13, 0, 7));
                return label;
            });
        }
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                    boolean focused, int row, int column) {
                putClientProperty("html.disable", Boolean.TRUE);
                super.getTableCellRendererComponent(table, value, selected, focused, row, column);
                setHorizontalAlignment(column == 1 ? CENTER : LEFT);
                setFont(column == 1 ? BODY.deriveFont(Font.BOLD, 12f) : BODY);
                setBorder(focused
                        ? BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(TEAL),
                                new EmptyBorder(0, 12, 0, 6))
                        : new EmptyBorder(0, 13, 0, 7));
                if (!selected) {
                    setForeground(column == 1 ? TEAL : INK);
                    setBackground(row % 2 == 0 ? Color.WHITE : new Color(0xF6FAF8));
                }
                return this;
            }
        });
        JScrollPane scrolling = new JScrollPane(table);
        scrolling.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, RULE));
        scrolling.getViewport().setBackground(Color.WHITE);
        list.add(scrolling, BorderLayout.CENTER);
        return list;
    }

    private JPanel inspector() {
        JPanel inspector = card(new BorderLayout());
        inspector.setMinimumSize(new Dimension(330, 310));
        JLabel title = new JLabel("Document details");
        title.setFont(BODY.deriveFont(Font.BOLD, 17f));
        title.setForeground(INK);
        title.setBorder(new EmptyBorder(13, 17, 8, 17));
        inspector.add(title, BorderLayout.NORTH);
        JScrollPane scrolling = new JScrollPane(details);
        scrolling.setBorder(null);
        scrolling.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrolling.getVerticalScrollBar().setUnitIncrement(14);
        inspector.add(scrolling, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        actions.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, RULE), new EmptyBorder(4, 9, 4, 9)));
        actions.setBackground(SURFACE);
        for (JButton button : List.of(open, edit, archive, restore, remove)) {
            styleButton(button, button == edit || button == restore ? PRIMARY : SECONDARY);
            actions.add(button);
        }
        inspector.add(actions, BorderLayout.SOUTH);
        return inspector;
    }

    private void bindActions() {
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                perform(this::refreshDetails);
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && open.isEnabled() && table.rowAtPoint(event.getPoint()) >= 0) {
                    open.doClick();
                }
            }
        });
        add.addActionListener(event -> {
            if (DocumentEditor.show(this, "New catalog entry", null, manager::add)) {
                perform(() -> reload(null, "Entry added."));
            }
        });
        edit.addActionListener(event -> perform(() -> {
            Document document = selectedDetails();
            if (DocumentEditor.show(this, "Edit catalog entry", document.data(),
                    data -> manager.update(document.id(), data))) {
                reload(document.id(), "Changes saved.");
            }
        }));
        open.addActionListener(event -> perform(this::openSelected));
        archive.addActionListener(event -> perform(() -> {
            manager.archive(selectedId());
            reload(null, "Entry archived. Restore it from Archive.");
        }));
        restore.addActionListener(event -> perform(() -> {
            manager.restore(selectedId());
            reload(null, "Entry restored to the Library.");
        }));
        remove.addActionListener(event -> perform(this::removeSelected));
        importFiles.addActionListener(event -> chooseFiles());
    }

    private void switchView(boolean showArchive) {
        try {
            List<Document> documents = load(showArchive, applied);
            archived = showArchive;
            showList(documents, null, null);
        } catch (CatalogException e) {
            (archived ? archiveView : library).setSelected(true);
            showError(e);
        }
    }

    private void reload(Long keep, String feedback) {
        showList(load(archived, applied), keep, feedback);
    }

    private void applyFilters() {
        Filters candidate = new Filters(keyword.getText(), type.getText(), tag.getText());
        List<Document> documents = load(archived, candidate);
        applied = candidate;
        showList(documents, null, null);
    }

    private List<Document> load(boolean showArchive, Filters filters) {
        return manager.list(showArchive, filters.keyword(), filters.type(), filters.tag());
    }

    private void showList(List<Document> documents, Long keep, String feedback) {
        table.clearSelection();
        model.replace(documents);
        section.setText(archived ? "Archived documents" : "Active documents");
        int count = model.getRowCount();
        sectionCount.setText(count + (count == 1 ? " entry" : " entries"));
        refreshDetails();
        if (keep != null) {
            for (int row = 0; row < count; row++) {
                if (model.documentAt(row).id() == keep) {
                    int viewRow = table.convertRowIndexToView(row);
                    table.setRowSelectionInterval(viewRow, viewRow);
                    break;
                }
            }
        }
        status.setText(feedback != null ? feedback : count == 0
                ? "No matching entries. Clear the filters or import files into the Library."
                : "Select a document to see its details.");
    }

    private void refreshDetails() {
        int selected = table.getSelectedRow();
        Document document = selected == -1 ? null : selectedDetails();
        boolean hasEntry = document != null;
        open.setEnabled(hasEntry && !importing);
        edit.setVisible(!archived);
        archive.setVisible(!archived);
        restore.setVisible(archived);
        remove.setVisible(archived);
        for (JButton button : List.of(edit, archive, restore, remove)) {
            button.setEnabled(hasEntry && !importing);
        }
        details.setDocumentDetails(document);
    }

    private long selectedId() {
        int row = table.getSelectedRow();
        if (row == -1) {
            throw new CatalogException("Select a document first.");
        }
        return model.documentAt(table.convertRowIndexToModel(row)).id();
    }

    private Document selectedDetails() {
        return manager.details(selectedId());
    }

    private void chooseFiles() {
        JFileChooser chooser = new JFileChooser();
        chooser.setMultiSelectionEnabled(true);
        chooser.setDialogTitle("Import files into the Library");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            List<Path> paths = Arrays.stream(chooser.getSelectedFiles()).map(java.io.File::toPath).toList();
            importInBackground(() -> manager.importFiles(paths));
        }
    }

    private void importProjectOne() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select the Project 1 documents.txt file");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path path = chooser.getSelectedFile().toPath();
            importInBackground(() -> manager.importProjectOne(path));
        }
    }

    private void importInBackground(Supplier<DocumentManager.ImportResult> action) {
        if (importing) {
            return;
        }
        setImporting(true);
        status.setText("Importing records...");
        new SwingWorker<DocumentManager.ImportResult, Void>() {
            @Override
            protected DocumentManager.ImportResult doInBackground() {
                return action.get();
            }

            @Override
            protected void done() {
                setImporting(false);
                try {
                    var result = get();
                    String message = "Added " + result.added() + " / skipped " + result.duplicates()
                            + " duplicate paths." + (archived ? " New entries are in Library." : "");
                    perform(() -> reload(null, message));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showError(new CatalogException("The import was interrupted.", e));
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    showError(cause instanceof CatalogException catalogError ? catalogError
                            : new CatalogException("Could not complete the import.", cause));
                }
            }
        }.execute();
    }

    private void setImporting(boolean value) {
        importing = value;
        if (value) {
            table.clearSelection();
        }
        table.setEnabled(!value);
        add.setEnabled(!value);
        importFiles.setEnabled(!value);
        legacy.setEnabled(!value);
        library.setEnabled(!value);
        archiveView.setEnabled(!value);
        search.setEnabled(!value);
        clear.setEnabled(!value);
        perform(this::refreshDetails);
    }

    private void removeSelected() {
        Document document = selectedDetails();
        int choice = JOptionPane.showConfirmDialog(this,
                "Remove this catalog entry? The original file will stay where it is.\n" + document.data().name(),
                "Remove archived entry", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.OK_OPTION) {
            manager.deleteArchived(document.id());
            reload(null, "Catalog entry removed.");
        }
    }

    private void openSelected() {
        Path path = Path.of(selectedDetails().data().path());
        if (!Files.isRegularFile(path)) {
            throw new CatalogException("The file has moved or is unavailable. Edit the entry to update its path.");
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            throw new CatalogException("This desktop cannot open files from the catalog. Use the path shown in the details.");
        }
        try {
            Desktop.getDesktop().open(path.toFile());
        } catch (IOException | IllegalArgumentException e) {
            throw new CatalogException("Could not open this file. Check that an application is associated with its type.", e);
        }
    }

    void showError(CatalogException error) {
        status.setText(error.getMessage());
        JOptionPane.showMessageDialog(this, error.getMessage(), "Document Catalog", JOptionPane.ERROR_MESSAGE);
    }

    private void perform(Runnable action) {
        try {
            action.run();
        } catch (CatalogException e) {
            showError(e);
        }
    }

    private static JPanel card(BorderLayout layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createLineBorder(RULE));
        return panel;
    }

    private static JPanel input(String title, JTextField field) {
        JPanel panel = new JPanel(new BorderLayout(0, 3));
        panel.setOpaque(false);
        JLabel label = new JLabel(title);
        label.setLabelFor(field);
        label.setFont(BODY.deriveFont(Font.BOLD, 12f));
        label.setForeground(MUTED);
        field.setFont(BODY);
        panel.add(label, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    private static void filterControl(JPanel panel, JComponent control, int column, double weight) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = 0;
        constraints.anchor = GridBagConstraints.SOUTH;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(0, column == 0 ? 0 : 8, 0, 0);
        constraints.weightx = weight;
        panel.add(control, constraints);
    }

    private record Filters(String keyword, String type, String tag) {
    }
}
