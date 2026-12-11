package com.demo.dms;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DocumentCatalogTest {
    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    private Path database;
    private DerbyDocumentRepository repository;
    private DocumentManager manager;

    @Before
    public void openCatalog() {
        database = temporary.getRoot().toPath().resolve("library");
        repository = new DerbyDocumentRepository(database);
        manager = new DocumentManager(repository);
    }

    @After
    public void shutDownDerby() throws SQLException {
        if (database == null) {
            return;
        }
        try {
            DriverManager.getConnection("jdbc:derby:" + database + ";shutdown=true");
            fail("Derby should acknowledge database shutdown with SQLState 08006");
        } catch (SQLException e) {
            if (!"08006".equals(e.getSQLState())) {
                throw e;
            }
        }
    }

    @Test
    public void editedMetadataPersistsAfterDatabaseReopens() throws SQLException {
        manager.add(data("Plan.txt", "txt", "Draft", List.of("Course")));
        Document original = only(list(false));
        manager.update(original.id(), data("Plan.txt", "txt", "Reviewed", List.of("Course", "Final")));

        shutDownDerby();
        DocumentManager reopened = new DocumentManager(new DerbyDocumentRepository(database));
        Document record = reopened.details(original.id());
        assertEquals("Reviewed", record.data().description());
        assertEquals(List.of("course", "final"), record.data().tags());
        assertEquals("TXT", record.data().type());
    }

    @Test
    public void filtersCombineAndTagsMatchWholeLabels() {
        manager.add(data("Roadmap.txt", "txt", "Student project", List.of("course", "planning")));
        manager.add(data("Checklist.txt", "txt", "Student project", List.of("coursework")));
        manager.add(data("Guide.pdf", "pdf", "Student project", List.of("course")));

        Document result = only(manager.list(false, "STUDENT", "txt", "COURSE"));
        assertEquals("Roadmap.txt", result.data().name());
        assertTrue(manager.list(false, "student", "TXT", "plan").isEmpty());
    }

    @Test
    public void searchTreatsSqlWildcardCharactersAsText() {
        manager.add(data("Guide.txt", "txt", "50%_done!", List.of("50%_")));
        manager.add(data("Other.txt", "txt", "50xdone", List.of("50xx")));
        assertEquals("Guide.txt", only(manager.list(false, "%_done!", "", "50%_")).data().name());
        assertTrue(manager.list(false, "' OR 1=1 --", "", "").isEmpty());
    }

    @Test
    public void archiveAndRestoreMoveOneEntryAndRejectRepeatedTransitions() {
        manager.add(data("Plan.txt", "txt", "", List.of("planning")));
        long id = only(list(false)).id();

        manager.archive(id);
        assertTrue(list(false).isEmpty());
        assertEquals(id, only(manager.list(true, "plan", "", "planning")).id());
        assertThrows(CatalogException.class, () -> manager.archive(id));
        assertThrows(CatalogException.class, () -> manager.update(id, data("New.txt", "txt", "", List.of())));

        manager.restore(id);
        assertEquals(id, only(list(false)).id());
        assertTrue(list(true).isEmpty());
        assertThrows(CatalogException.class, () -> manager.restore(id));
    }

    @Test
    public void batchImportSkipsDuplicatePathsIncludingArchivedEntries() throws Exception {
        Path file = Files.writeString(temporary.getRoot().toPath().resolve("Image.png"), "metadata demo");
        Path second = Files.writeString(temporary.getRoot().toPath().resolve("Notes.txt"), "notes");
        var result = manager.importFiles(List.of(file, file));
        assertEquals(new DocumentManager.ImportResult(1, 1), result);
        Document first = only(list(false));
        assertEquals("Image", first.category());
        manager.archive(first.id());

        assertEquals(new DocumentManager.ImportResult(1, 1), manager.importFiles(List.of(file, second)));
        assertEquals("Notes.txt", only(list(false)).data().name());
        assertEquals(first.id(), only(list(true)).id());
    }

    @Test
    public void badFileSelectionLeavesBatchUnchanged() throws Exception {
        Path good = Files.writeString(temporary.getRoot().toPath().resolve("Existing.txt"), "example");
        Path missing = temporary.getRoot().toPath().resolve("Missing.txt");
        assertThrows(CatalogException.class, () -> manager.importFiles(List.of(good, missing)));
        assertTrue(list(false).isEmpty());
    }

    @Test
    public void rejectsEmptyNameAndNormalizesUniqueTags() {
        assertThrows(CatalogException.class, () -> manager.add(new DocumentData(
                " ", "txt", temporary.getRoot().toString(), "", List.of())));
        assertTrue(list(false).isEmpty());
        manager.add(data("Plan.txt", "txt", "", List.of(" Course ", "course", "FINal")));
        assertEquals(List.of("course", "final"), only(list(false)).data().tags());
    }

    @Test
    public void duplicatePathOnEditLeavesBothEntriesIntact() {
        DocumentData first = data("First.txt", "txt", "First notes", List.of());
        DocumentData second = data("Second.txt", "txt", "Second notes", List.of());
        manager.add(first);
        manager.add(second);
        long firstId = only(manager.list(false, "First.txt", "", "")).id();
        DocumentData savedBeforeEdit = manager.details(firstId).data();

        assertThrows(CatalogException.class, () -> manager.update(firstId, second));
        assertEquals(savedBeforeEdit, manager.details(firstId).data());
        assertEquals(2, list(false).size());
    }

    @Test
    public void removingArchivedMetadataDoesNotDeleteTheOriginalFile() throws Exception {
        Path file = Files.writeString(temporary.getRoot().toPath().resolve("Original.txt"), "original");
        manager.importFiles(List.of(file));
        long id = only(list(false)).id();
        assertThrows(CatalogException.class, () -> manager.deleteArchived(id));

        manager.archive(id);
        manager.deleteArchived(id);
        assertTrue(repository.find(id).isEmpty());
        assertEquals("original", Files.readString(file));
    }

    @Test
    public void projectOneImportPreservesNotesAndSkipsRecordsOnRetry() throws Exception {
        Path directory = temporary.getRoot().toPath();
        Path input = directory.resolve("documents.txt");
        Files.writeString(input, "\uFEFF1\tCourse Notes.txt\tTXT\t" + directory + "\tOriginal notes\n",
                StandardCharsets.UTF_8);
        assertEquals(new DocumentManager.ImportResult(1, 0), manager.importProjectOne(input));
        assertEquals(new DocumentManager.ImportResult(0, 1), manager.importProjectOne(input));
        var data = only(list(false)).data();
        assertEquals(directory.resolve("Course Notes.txt").toString(), data.path());
        assertEquals("Original notes", data.description());
    }

    @Test
    public void malformedLegacyFileDoesNotPartiallyImport() throws Exception {
        Path input = temporary.getRoot().toPath().resolve("documents.txt");
        Files.writeString(input, "1\tValid.txt\tTXT\t" + temporary.getRoot() + "\tValid\nnot a record\n");
        CatalogException error = assertThrows(CatalogException.class, () -> manager.importProjectOne(input));
        assertTrue(error.getMessage().contains("line 2"));
        assertTrue(list(false).isEmpty());
    }

    private List<Document> list(boolean archive) {
        return manager.list(archive, "", "", "");
    }

    private DocumentData data(String name, String type, String notes, List<String> tags) {
        return new DocumentData(name, type, temporary.getRoot().toPath().resolve(name).toString(), notes, tags);
    }

    private static Document only(List<Document> rows) {
        assertEquals(1, rows.size());
        return rows.get(0);
    }
}
