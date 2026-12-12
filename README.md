# Document Catalog — Project 2

Document Catalog is a local Java desktop application for keeping track of files. It extends the Project 1 command-line catalog with a Swing interface, an embedded Derby database, batch imports, tag filtering and an archive.

## Build and run

Requires JDK 17 or later. Maven downloads the declared dependencies on the first build. The application creates its database automatically at `data/library` relative to the working directory.

```powershell
.\mvnw.cmd -B clean package
java -jar target\document-catalog.jar
```

On Windows, double-click `run.bat` to run the built JAR or build it on first launch. With Maven already installed, you can use `mvn -B clean package`. On macOS and Linux, use `sh ./mvnw -B clean package` and `java -jar target/document-catalog.jar`.

The resulting JAR contains the runtime dependencies. Running it requires Java and a writable working directory. The application has no account or login.

## Use the catalog

- **Import files** registers one or more existing local files. It fills in the name and file type and skips paths already in Library or Archive. The original file remains in its current location.
- **New entry** allows manual registration. **Edit** changes the recorded name, type, full path, tags and notes. Use commas between tags.
- **Search** combines a keyword with an optional exact file type or tag. The keyword matches name, type, recorded path and notes. The search applies to the current Library or Archive view.
- **Archive** moves a record out of the active list. **Restore** brings it back. **Remove entry** is available in Archive after confirmation and removes the database record.
- **Open file** opens the recorded path through the desktop. If a file moves outside the app, edit its recorded path to reconnect it.
- **File → Import Project 1 data** reads the old UTF-8 `documents.txt`. Existing file paths and paths that end in the stored filename are used directly. A legacy folder path has the stored filename appended. The import creates new record IDs and skips paths already in the catalog.

Use the three small files in `demo/` for a recording or walkthrough. To isolate a recording from your regular catalog, start with `java "-Dcatalog.database=data/recording" -jar target/document-catalog.jar`.

## Code and tests

| Layer | Responsibility |
| --- | --- |
| `CatalogFrame`, `DocumentEditor`, `CatalogTableModel` | Swing navigation, forms, results and feedback |
| `DocumentManager` | Validation, tag normalization, import and archive rules |
| `Repository`, `DerbyDocumentRepository` | DAO boundary, parameterized SQL, transactions and persistence |
| `DocumentFactory`, `Document` and its subclasses | Rebuild catalog entries and determine their category |

`mvn test` runs the JUnit 4 suite. It uses temporary embedded Derby databases and covers persistence across database shutdown and reopening, exact tag and literal keyword search, duplicate paths, archive transitions, catalog entry removal, and Project 1 data import.

The commit history follows the work from the initial Maven skeleton through the domain model, the Derby persistence layer, the Swing workflows, the JUnit 4 suite and the handoff materials.
