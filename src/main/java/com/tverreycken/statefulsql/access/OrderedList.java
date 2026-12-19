package com.tverreycken.statefulsql.access;


import com.tverreycken.statefulsql.DatabaseSingleton;
import org.jetbrains.annotations.NotNull;

import java.sql.*;
import java.util.*;


public class OrderedList<T> extends AbstractList<T> implements AccessPoint<T> {
    /**
     * List stored in SQL, everything not defined here (iterators, subList, indexOf, ...) is derived by AbstractList
     * */

    private final Class<T> type;

    private final String groupName;

    public OrderedList(String name, Class<T> type) {

        this.type = type;
        this.groupName = name;
        DatabaseSingleton.getInstance().checkSetupTable(name, "OrderedList");
        DatabaseSingleton.getInstance().checkTable(type, new ArrayList<>());
        DatabaseSingleton.getInstance().registerAccessedClass("OrderedList_"+groupName, type);
    }

    public void storeInTable(UUID autoFlushId) throws SQLException{

        UUID id = DatabaseSingleton.getInstance().getIdByGroup(groupName, "OrderedList");

        //get next index
        String sql = """
                SELECT COUNT(*)
                FROM statefulSQL"""+"OrderedList"+"""
                WHERE id = ?
            """;

        PreparedStatement ps = DatabaseSingleton.getInstance().getConnection().prepareStatement(sql);
        ps.setObject(1, id);

        ResultSet rs3 = ps.executeQuery();

        int count = 0;
        if (rs3.next()) {
            count = rs3.getInt(1);
        }

        String colNames = "id, index, autoflushid";
        String placeholders = "?, ?, ?";
        String insertSql = "INSERT INTO statefulSQL"+"OrderedList"+" (" + colNames + ") VALUES (" + placeholders + ")";
        PreparedStatement insertStmt = DatabaseSingleton.getInstance().getConnection().prepareStatement(insertSql);
        insertStmt.setObject(1, id);
        insertStmt.setInt(2, count);
        insertStmt.setObject(3, autoFlushId);
        insertStmt.executeUpdate();
    }


    public T createRow(T entity) {

        if (!DatabaseSingleton.isClassFlush(type)){
            throw new RuntimeException("Provided class is not Class Flushable");
        }
        if(!type.isInstance(entity)){
            throw new RuntimeException("Entity not instance of clazz");
        }

       return DatabaseSingleton.getInstance().createRow(groupName, "OrderedList", (u) -> storeInTable(u), entity);
    }

    @Override
    public int size() {
        Connection connection =  DatabaseSingleton.getInstance().getConnection();

        String countSql = "SELECT COUNT(*) FROM statefulSQL" + "OrderedList" +" o JOIN statefulSQL s ON o.id = s.id WHERE s.groupname = ?";

        try {
            PreparedStatement stmt = connection.prepareStatement(countSql);
            stmt.setString(1, groupName);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                int rowCount = rs.getInt(1);
                return rowCount;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return 0;
    }

    @Override
    public boolean isEmpty() {
        return size() == 0;
    }

    @Override
    public boolean add(T t) {
        createRow(t);
        modCount++;
        return true;
    }

    @Override
    public boolean remove(Object o) {
        int index = indexOf(o);

        if (index == -1){
            return false;
        }

        remove(index);
        return true;
    }

    @Override
    public boolean containsAll(@NotNull Collection<?> c) {
        for (Object element : c) {
            if (!this.contains(element)) {
                return false;
            }
        }

        return true;
    }

    @Override
    public boolean addAll(@NotNull Collection<? extends T> c) {
        for (T element : c) {
            this.add(element);
        }

        return true;
    }

    @Override
    public boolean addAll(int index, @NotNull Collection<? extends T> c) {
        List<T> list = new ArrayList<>(c);
        /*
        * reverse list to match normal list behaviour
        * */
        Collections.reverse(list);

        for (T item : list) {
            add(index, item);
        }
        return true;
    }

    @Override
    public T get(int index) {
        Objects.checkIndex(index, size());

        String findAutoFlushId = "SELECT o.autoFlushId FROM statefulSQL" + "OrderedList" +" o JOIN statefulSQL s ON o.id = s.id WHERE s.groupname = ? AND o.index = ?";

        try {
            PreparedStatement stmt = DatabaseSingleton.getInstance().getConnection().prepareStatement(findAutoFlushId);
            stmt.setString(1, groupName);
            stmt.setInt(2, index);

            ResultSet rs = stmt.executeQuery();

            boolean suc6 = rs.next();
            assert suc6;

            UUID autoFlushId = (UUID) rs.getObject("autoflushid");
            Class<?> realClass = DatabaseSingleton.getInstance().getRealClass(autoFlushId);

            return DatabaseSingleton.getInstance().getObjectByKey(autoFlushId, realClass, true);

        }catch (Exception e){
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }

    @Override
    public T set(int index, T element) {
        T previous = this.remove(index);

        /*
         * set from last index to the chosen index (indexes already updates, so a plain add will work)
         * */
        internalAdd(index, element);

        /*
         * set is no structural change, so don't invalidate iterators
         * */
        modCount--;
        return previous;
    }

    private void internalAdd(int index, T element){
        createRow(element);
        try {
            UUID id = DatabaseSingleton.getInstance().getIdByGroup(groupName, "OrderedList");

            String updateSql =
                    "UPDATE statefulSQLOrderedList " +
                            "SET index = index + 1 " +
                            "WHERE id = ? AND index >= ? ";

            PreparedStatement updatePs = DatabaseSingleton.getInstance().getConnection().prepareStatement(updateSql);
            updatePs.setObject(1, id);
            updatePs.setInt(2, index);
            updatePs.executeUpdate();

            updateSql =
                    "UPDATE statefulSQLOrderedList " +
                            "SET index = "+index+" " +
                            "WHERE id = ? AND index = ?";

            updatePs = DatabaseSingleton.getInstance().getConnection().prepareStatement(updateSql);
            updatePs.setObject(1, id);
            /*
            * the new row was last, and is moved 1 further by the update above
            * */
            updatePs.setInt(2, size());

            updatePs.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }

    @Override
    public void add(int index, T element) {
        Objects.checkIndex(index, size() + 1);
        internalAdd(index, element);
        modCount++;
    }

    @Override
    public T remove(int index) {
        T entity = this.get(index);
        UUID uuid;

        /*
        * database
        * */
        UUID id = DatabaseSingleton.getInstance().getIdByGroup(groupName, "OrderedList");

        String sql = "DELETE FROM statefulSQL"+"OrderedList"+" WHERE index = ? AND id = ? RETURNING autoflushid";

        try {
            PreparedStatement ps = DatabaseSingleton.getInstance().getConnection().prepareStatement(sql);
            ps.setInt(1, index);
            ps.setObject(2, id);
            ResultSet rs = ps.executeQuery();
            rs.next();
            uuid = (UUID) rs.getObject("autoflushid");

            /*
            * update the index
            * */
            String updateSql =
                    "UPDATE statefulSQLOrderedList " +
                            "SET index = index - 1 " +
                            "WHERE id = ? AND index > ?";

            PreparedStatement updatePs = DatabaseSingleton.getInstance().getConnection().prepareStatement(updateSql);
            updatePs.setObject(1, id);
            updatePs.setInt(2, index);

            updatePs.executeUpdate();

        }catch (Exception e){
            throw new RuntimeException(e);
        }

        DatabaseSingleton.getInstance().checkDelete(uuid, type);
        modCount++;

        return entity;
    }
}
