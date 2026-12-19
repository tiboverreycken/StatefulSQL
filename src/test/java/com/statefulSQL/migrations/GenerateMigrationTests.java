package com.statefulSQL.migrations;

import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.access.OrderedList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.DataBaseTest;

import javax.tools.ToolProvider;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ClassFlush
class GenerateElement {
    private int val = 7;

    public int getVal() {
        return val;
    }
}

@ClassFlush
class GenerateDummy {
    private boolean added = true;
    private int kept = 5;
    private long retyped = 6;
    private GenerateElement addedPtr = new GenerateElement();
    private GenerateElement[] addedArray = {new GenerateElement()};
    private List<GenerateElement> addedList = new ArrayList<>(List.of(new GenerateElement()));

    public boolean isAdded() {
        return added;
    }

    public int getKept() {
        return kept;
    }

    public long getRetyped() {
        return retyped;
    }

    public GenerateElement getAddedPtr() {
        return addedPtr;
    }

    public GenerateElement[] getAddedArray() {
        return addedArray;
    }

    public List<GenerateElement> getAddedList() {
        return addedList;
    }
}

public class GenerateMigrationTests {

    @TempDir
    private Path directory;

    private OrderedList<GenerateDummy> dummies;

    @BeforeEach
    public void setUp() throws Exception {
        DataBaseTest.initDb();
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());

        dummies = new OrderedList<>("a", GenerateDummy.class);
        dummies.add(new GenerateDummy());
    }

    @AfterEach
    public void tearDown() throws Exception {
        DataBaseTest.shutdown();
        DatabaseSingleton.clear();
    }

    private void toOldSchema() throws Exception {
        try (Statement stmt = DataBaseTest.getConnection().createStatement()) {
            stmt.execute("""
                    ALTER TABLE generatedummy
                        DROP COLUMN "added", DROP COLUMN "addedPtr",
                        ALTER COLUMN "retyped" TYPE INTEGER,
                        ADD COLUMN "removed" INTEGER DEFAULT 1;
                    DROP TABLE generatedummy_list_generateelement;
                    """);
        }
    }

    @Test
    void noChanges(){
        assertNull(DatabaseSingleton.getInstance().generateMigrationFile(directory, "1.0", "1.1"));

        var manager = DatabaseSingleton.getInstance().getMigrationManager();
        assertTrue(manager.getToAdd(GenerateDummy.class).isEmpty());
        assertTrue(manager.getToRemove(GenerateDummy.class).isEmpty());
        assertTrue(manager.getToRetype(GenerateDummy.class).isEmpty());
    }

    @Test
    void defaultTemplate() throws Exception {
        toOldSchema();
        Path file = DatabaseSingleton.getInstance().generateMigrationFile(directory, "1.0", "1.1");
        assertEquals("Migrationv10v11.java", file.getFileName().toString());

        /*
        * compile and run the generated file
        * */
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, file.toString()));
        try (URLClassLoader loader = new URLClassLoader(new URL[]{directory.toUri().toURL()})) {
            loader.loadClass("Migrationv10v11").getMethod("migrate", Connection.class)
                    .invoke(null, DataBaseTest.getConnection());
        }
        assertNull(DatabaseSingleton.getInstance().generateMigrationFile(directory, "1.0", "1.1"));

        GenerateDummy old = dummies.get(0);
        assertEquals(5, old.getKept());
        assertEquals(6, old.getRetyped());
        assertFalse(old.isAdded());
        assertNull(old.getAddedPtr());
        assertTrue(old.getAddedList().isEmpty());
        assertEquals(0, old.getAddedArray().length);

        /*
        * The column order now differs from the field order
        * */
        dummies.add(new GenerateDummy());
        GenerateDummy added = dummies.get(1);
        assertEquals(5, added.getKept());
        assertEquals(6, added.getRetyped());
        assertTrue(added.isAdded());
        assertEquals(7, added.getAddedPtr().getVal());
        assertEquals(1, added.getAddedList().size());
        assertEquals(1, added.getAddedArray().length);
    }

    @Test
    void customTemplate() throws Exception {
        toOldSchema();
        Path file = DatabaseSingleton.getInstance().generateMigrationFile(directory, "1.0", "1.1",
                "// %1$s from %2$s to %3$s\n/*\n%4$s*/\n");

        String content = Files.readString(file);
        assertTrue(content.startsWith("// Migrationv10v11 from 1.0 to 1.1\n"));
        assertTrue(content.contains("DROP COLUMN IF EXISTS \"removed\""));
        assertTrue(content.contains("ADD COLUMN IF NOT EXISTS \"added\" bool DEFAULT '0'"));

        assertThrows(RuntimeException.class,
                () -> DatabaseSingleton.getInstance().generateMigrationFile(directory, "1.0", "1.1"));
        assertEquals(content, Files.readString(file));
    }
}
