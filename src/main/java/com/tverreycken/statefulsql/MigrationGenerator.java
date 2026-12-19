package com.tverreycken.statefulsql;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

class MigrationGenerator {
    /**
     * Compares the stored classes with their SQL tables, and writes the differences to a Migration java file.
     * */

    /*
    * %1$s: class name, %2$s: old version, %3$s: new version, %4$s: SQL statements
    * */
    static final String DEFAULT_TEMPLATE = """
            import java.sql.Connection;
            import java.sql.SQLException;
            import java.sql.Statement;

            /**
             * Migration from version %2$s to %3$s
             * */
            public class %1$s {

                public static void migrate(Connection connection) throws SQLException {
                    try (Statement stmt = connection.createStatement()) {
                        stmt.execute(\"""
            %4$s                    \""");
                    }
                }
            }
            """;

    private final DatabaseSingleton database;

    MigrationGenerator(DatabaseSingleton database){
        this.database = database;
    }

    Path generate(Path directory, String from, String to, String template){
        try {
            Set<String> changes = new LinkedHashSet<>();
            for (Class<?> clazz: getStoredClasses()){
                changes.addAll(getChanges(clazz));
            }

            if (changes.isEmpty()){
                return null;
            }

            String name = ("Migrationv"+from+"v"+to).replaceAll("[^A-Za-z0-9]", "");
            String sql = String.join("\n", changes).indent(20);

            /*
            * CREATE_NEW: never overwrite an existing (maybe manually edited) migration
            * */
            return Files.writeString(directory.resolve(name+".java"), template.formatted(name, from, to, sql),
                    StandardOpenOption.CREATE_NEW);

        } catch (SQLException | ClassNotFoundException | IOException e) {
            throw new RuntimeException(e);
        }
    }

    private List<Class<?>> getStoredClasses() throws SQLException, ClassNotFoundException {
        String sql = "SELECT DISTINCT className FROM statefulSQLLookupTable WHERE NOT isBull ORDER BY className";

        List<Class<?>> classes = new ArrayList<>();
        try (PreparedStatement stmt = database.getConnection().prepareStatement(sql)) {
            ResultSet rs = stmt.executeQuery();
            while (rs.next()){
                Class<?> clazz = Class.forName(rs.getString("className"));

                /*
                * Fields of unregistered classes are invisible, so all their columns would be dropped
                * */
                if (!DatabaseSingleton.isClassFlush(clazz)){
                    throw new RuntimeException(clazz+" is stored, but is not a ClassFlush");
                }
                classes.add(clazz);
            }
        }
        return classes;
    }

    private Map<String, String> getColumnTypes(String tableName) throws SQLException {
        String sql = "SELECT column_name, udt_name FROM information_schema.columns " +
                "WHERE table_schema = 'public' AND table_name = ? AND column_name != 'autoflushid' ORDER BY ordinal_position";

        Map<String, String> columnTypes = new LinkedHashMap<>();
        try (PreparedStatement stmt = database.getConnection().prepareStatement(sql)) {
            stmt.setString(1, tableName);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()){
                columnTypes.put(rs.getString("column_name"), rs.getString("udt_name"));
            }
        }
        return columnTypes;
    }

    private List<String> getChanges(Class<?> clazz) throws SQLException {
        /*
        * Tables are created on first use, so on another server they can be missing or already up to date.
        * Hence, the IF (NOT) EXISTS
        * */
        String tableName = DatabaseSingleton.getTableName(clazz);
        String alterTable = "ALTER TABLE IF EXISTS "+tableName+" ";
        Map<String, String> oldColumns = getColumnTypes(tableName);

        List<String> changes = new ArrayList<>();
        for (Field field: DatabaseSingleton.getAllDeclaredFields(clazz)){
            if (field.getName().startsWith("$")){
                continue;
            }

            Class<?> linkedClass = DatabaseSingleton.getLinkedClass(field);
            if (linkedClass != null){
                if (!database.tableExists(DatabaseSingleton.getLinkTableName(clazz, field, linkedClass))){
                    changes.add(DatabaseSingleton.getLinkTableCreation(clazz, field, linkedClass));
                }
                continue;
            }

            String column = "\""+field.getName()+"\"";
            String type = database.getColumnType(field.getType());
            String oldType = oldColumns.remove(field.getName());

            if (oldType == null){
                /*
                * existing rows need a value, because java primitives can't be null ('0' is also a valid PSQL boolean)
                * */
                String defaultValue = field.getType().isPrimitive() ? " DEFAULT '0'" : "";
                changes.add(alterTable+"ADD COLUMN IF NOT EXISTS "+column+" "+type+defaultValue+";");
            }else if (!oldType.equalsIgnoreCase(type)){
                changes.add(alterTable+"ALTER COLUMN "+column+" TYPE "+type+" USING "+column+"::"+type+";");
            }
        }

        for (String removedColumn: oldColumns.keySet()){
            changes.add(alterTable+"DROP COLUMN IF EXISTS \""+removedColumn+"\";");
        }
        return changes;
    }
}
