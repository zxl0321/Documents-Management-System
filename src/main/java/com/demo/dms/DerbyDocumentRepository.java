package com.demo.dms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class DerbyDocumentRepository implements Repository {
    private static final String COLUMNS = "id, name, file_type, file_path, description, tags, archived, modified";
    private static final String INSERT = """
            INSERT INTO documents (name, file_type, file_path, path_key, description, tags)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
    private static final String ORDER = " ORDER BY modified DESC, id DESC";
    private final String url;

    public DerbyDocumentRepository(Path location) {
        Path path = location.toAbsolutePath().normalize();
        try {
            Files.createDirectories(path.getParent());
        } catch (IOException e) {
            throw new CatalogException("Could not create the catalog data directory.", e);
        }
        url = "jdbc:derby:" + path;
        try (Connection connection = DriverManager.getConnection(url + ";create=true");
             var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE documents (
                        id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        name VARCHAR(255) NOT NULL,
                        file_type VARCHAR(32) NOT NULL,
                        file_path VARCHAR(2048) NOT NULL,
                        path_key CHAR(64) NOT NULL UNIQUE,
                        description VARCHAR(2048) NOT NULL,
                        tags VARCHAR(512) NOT NULL,
                        archived BOOLEAN NOT NULL DEFAULT FALSE,
                        modified TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
        } catch (SQLException e) {
            if (!"X0Y32".equals(e.getSQLState())) {
                throw failure("Could not open the catalog database.", e);
            }
        }
    }

    @Override
    public List<Document> list(boolean archived) {
        String sql = "SELECT " + COLUMNS + " FROM documents WHERE archived = ?" + ORDER;
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, archived);
            return readAll(statement);
        } catch (SQLException e) {
            throw failure("Could not load the document list.", e);
        }
    }

    @Override
    public List<Document> search(boolean archived, String keyword, String type, String tag) {
        String sql = "SELECT " + COLUMNS + """
                 FROM documents
                 WHERE archived = ?
                   AND (LOWER(name) LIKE ? ESCAPE '!' OR LOWER(file_type) LIKE ? ESCAPE '!'
                        OR LOWER(file_path) LIKE ? ESCAPE '!' OR LOWER(description) LIKE ? ESCAPE '!')
                   AND (? = '' OR file_type = ?)
                   AND tags LIKE ? ESCAPE '!'
                """ + ORDER;
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, archived);
            String pattern = "%" + escapeLike(keyword.toLowerCase(Locale.ROOT)) + "%";
            for (int i = 2; i <= 5; i++) {
                statement.setString(i, pattern);
            }
            statement.setString(6, type);
            statement.setString(7, type);
            statement.setString(8, tag.isEmpty() ? "%" : "%," + escapeLike(tag) + ",%");
            return readAll(statement);
        } catch (SQLException e) {
            throw failure("Could not search the catalog.", e);
        }
    }

    @Override
    public Optional<Document> find(long id) {
        String sql = "SELECT " + COLUMNS + " FROM documents WHERE id = ?";
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(map(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw failure("Could not load the selected document.", e);
        }
    }

    @Override
    public int addAll(List<DocumentData> documents) {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
                int count = 0;
                for (DocumentData document : documents) {
                    bindData(statement, document);
                    try {
                        count += statement.executeUpdate();
                    } catch (SQLException e) {
                        if (!"23505".equals(e.getSQLState())) {
                            throw e;
                        }
                    }
                }
                connection.commit();
                return count;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw failure("Could not import the selected documents.", e);
        }
    }

    @Override
    public boolean update(long id, DocumentData data) {
        String sql = """
                UPDATE documents SET name = ?, file_type = ?, file_path = ?, path_key = ?,
                    description = ?, tags = ?, modified = CURRENT_TIMESTAMP
                WHERE id = ? AND archived = FALSE
                """;
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bindData(statement, data);
            statement.setLong(7, id);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new CatalogException("This file path is already in the catalog, including archived records.", e);
            }
            throw failure("Could not save the document.", e);
        }
    }

    @Override
    public boolean changeArchived(long id, boolean archived) {
        String sql = """
                UPDATE documents SET archived = ?, modified = CURRENT_TIMESTAMP
                WHERE id = ? AND archived = ?
                """;
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBoolean(1, archived);
            statement.setLong(2, id);
            statement.setBoolean(3, !archived);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw failure("Could not change the document's archive status.", e);
        }
    }

    @Override
    public boolean deleteArchived(long id) {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM documents WHERE id = ? AND archived = TRUE")) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw failure("Could not remove the archived catalog entry.", e);
        }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(url);
    }

    private static List<Document> readAll(PreparedStatement statement) throws SQLException {
        try (ResultSet rows = statement.executeQuery()) {
            List<Document> documents = new ArrayList<>();
            while (rows.next()) {
                documents.add(map(rows));
            }
            return documents;
        }
    }

    private static Document map(ResultSet row) throws SQLException {
        String storedTags = row.getString("tags");
        List<String> tags = storedTags.isEmpty()
                ? List.of()
                : Arrays.asList(storedTags.substring(1, storedTags.length() - 1).split(","));
        DocumentData data = new DocumentData(row.getString("name"), row.getString("file_type"),
                row.getString("file_path"), row.getString("description"), tags);
        return DocumentFactory.create(row.getLong("id"), data, row.getBoolean("archived"),
                row.getTimestamp("modified").toLocalDateTime());
    }

    private static void bindData(PreparedStatement statement, DocumentData data) throws SQLException {
        statement.setString(1, data.name());
        statement.setString(2, data.type());
        statement.setString(3, data.path());
        statement.setString(4, pathKey(data.path()));
        statement.setString(5, data.description());
        statement.setString(6, data.tags().isEmpty() ? "" : "," + String.join(",", data.tags()) + ",");
    }

    private static String pathKey(String path) {
        String key = java.io.File.separatorChar == '\\' ? path.toLowerCase(Locale.ROOT) : path;
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform.", e);
        }
    }

    private static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static CatalogException failure(String message, SQLException e) {
        if ("XJ040".equals(e.getSQLState()) && e.getNextException() != null
                && "XSDB6".equals(e.getNextException().getSQLState())) {
            return new CatalogException("This catalog is already open in another application window.", e);
        }
        return new CatalogException(message, e);
    }
}
