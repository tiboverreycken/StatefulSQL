package com.tverreycken.statefulsql.migration;

import com.tverreycken.statefulsql.DatabaseSingleton;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

import static com.tverreycken.statefulsql.DatabaseSingleton.getTableName;

public class MigrationManager {

    private final Connection connection;

    public MigrationManager(Connection connection){
        this.connection = connection;
    }

    public Map<String, String> getColumnDict(Class<?> clazz) {
        /**
         * Get dictionary of the SQL columns (with data types) of a given table
         * */
        try {
            DatabaseMetaData metaData = connection.getMetaData();

            Map<String, String> existingColumns = new HashMap<>();

            try (ResultSet rs = metaData.getColumns(null, "public", getTableName(clazz), null)) {
                while (rs.next()) {

                    String columnName = rs.getString("COLUMN_NAME");
                    String columnType = rs.getString("TYPE_NAME");

                    if (columnName.equalsIgnoreCase("autoFlushId")){
                        continue;
                    }

                    existingColumns.put(
                            columnName,
                            columnType
                    );
                }
            }

            return existingColumns;

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }

    }

    public Map<String, String> getColumnDictCurrent(Class<?> clazz) {
        List<String> columns = DatabaseSingleton.getInstance().getTableColumns(clazz, new ArrayList<>());

        Map<String, String> columnMap = new HashMap<>();

        for (String column: columns){
            String fieldName = Arrays.stream(column.split("\"")).toList().get(1);
            String typeName = Arrays.stream(column.split("\"")).toList().get(2).substring(1);

            columnMap.put(fieldName, typeName);
        }

        return columnMap;
    }

    public Map<String, String> getToAdd(Class<?> clazz){
        /**
         * Get which new fields need to be added
         * */
        Map<String, String> foundColumns = getColumnDict(clazz);

        Map<String, String> realColumns = getColumnDictCurrent(clazz);

        Map<String, String> toAddMap = new HashMap<>();

        for (String column: realColumns.keySet()){
            if (! foundColumns.containsKey(column)){
                toAddMap.put(column, realColumns.get(column));
            }
        }

        return toAddMap;
    }

    public Map<String, String> getToRemove(Class<?> clazz){
        /**
         * Get which new fields need to be added
         * */
        Map<String, String> foundColumns = getColumnDict(clazz);

        Map<String, String> realColumns = getColumnDictCurrent(clazz);

        Map<String, String> toRemoveMap = new HashMap<>();

        for (String column: foundColumns.keySet()){
            if (! realColumns.containsKey(column)){
                toRemoveMap.put(column, foundColumns.get(column));
            }
        }

        return toRemoveMap;
    }

    public Map<String, String> getToRetype(Class<?> clazz){
        /**
         * Get which new fields need to be added
         * */
        Map<String, String> foundColumns = getColumnDict(clazz);

        Map<String, String> realColumns = getColumnDictCurrent(clazz);

        Map<String, String> toRetype = new HashMap<>();

        for (String column: foundColumns.keySet()){
            if (realColumns.containsKey(column) && !Objects.equals(realColumns.get(column), foundColumns.get(column))){
                toRetype.put(column, realColumns.get(column));
            }
        }

        return toRetype;
    }
}
