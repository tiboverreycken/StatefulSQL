package com.statefulSQL.migrations;

import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.migration.MigrationManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.DataBaseTest;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ClassFlush
class ABCDifference{
    private String fieldA;

    private short fieldC;

    private int fieldD; // new addition

}

public class DifferenceTests {
    /**
     * These test check if we find the correct migration differences
     * */

    @BeforeEach
    public void setUp() throws Exception {
        DataBaseTest.initDb();
    }

    @AfterEach
    public void tearDown() throws Exception {
        DataBaseTest.shutdown();
        DatabaseSingleton.clear();
    }

    private void setupOriginal(Connection connection) throws SQLException{
        /**
         * setup stored version of a class
         * */
        connection.prepareStatement("CREATE TABLE abcdifference (\n" +
                "    \"fieldA\" VARCHAR,\n" +
                "    \"fieldB\" INT,\n" +
                "    \"fieldC\" BIGINT\n" +
                ");").executeUpdate();

    }

    @Test
    void getSimpleAttributeChanges() throws SQLException{
        /**
         * Detect that a class attribute is added/removed/...
         * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        MigrationManager mgr = DatabaseSingleton.getInstance().getMigrationManager();

        setupOriginal(DatabaseSingleton.getInstance().getConnection());

        Map<String, String> foundColumns = mgr.getColumnDict(ABCDifference.class);

        assertEquals(3, foundColumns.keySet().size());
        assertEquals("varchar", foundColumns.get("fieldA"));
        assertEquals("int4", foundColumns.get("fieldB"));
        assertEquals("int8", foundColumns.get("fieldC"));

        Map<String, String> realColumns = mgr.getColumnDictCurrent(ABCDifference.class);

        assertEquals(3, realColumns.keySet().size());
        assertEquals("varchar", realColumns.get("fieldA"));
        assertEquals("int2", realColumns.get("fieldC"));
        assertEquals("int4", realColumns.get("fieldD"));

        Map<String, String> toAdd = mgr.getToAdd(ABCDifference.class);
        assertEquals(1, toAdd.keySet().size());
        assertEquals("int4", toAdd.get("fieldD"));

        Map<String, String> toRemove = mgr.getToRemove(ABCDifference.class);
        assertEquals(1, toRemove.keySet().size());
        assertEquals("int4", toRemove.get("fieldB"));

        Map<String, String> toRetype = mgr.getToRetype(ABCDifference.class);
        assertEquals(1, toRetype.keySet().size());
        assertEquals("int2", toRetype.get("fieldC"));



    }
}
