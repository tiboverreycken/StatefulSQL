package com.tverreycken.statefulsql.internal;

import com.tverreycken.statefulsql.DatabaseSingleton;
import org.jetbrains.annotations.NotNull;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

public class InternalListWrapper<T> extends AbstractList<T> {
    /**
     * This component mimics the implementation of a list stored as a class attribute.
     * Everything not defined here (iterators, subList, indexOf, ...) is derived by AbstractList
     * */

    private final String listTableName;
    private final UUID parentAutoFlushId;
    private final String variable;

    private final Class<?> clazz;

    public InternalListWrapper(String listTableName, UUID parentAutoFlushId, Class<?> clazz, String variable){
        this.listTableName = listTableName;
        this.parentAutoFlushId = parentAutoFlushId;
        this.clazz = clazz;
        this.variable = variable;
    }

    public boolean isAttribute(UUID parentAutoFlushId, String variable){
        return this.parentAutoFlushId.equals(parentAutoFlushId) && this.variable.equals(variable);
    }

    @Override
    public int size() {

        String sql = "SELECT COUNT(*) FROM "+listTableName+" WHERE autoFlushId1 = ? AND variable = ?";
        try {
            PreparedStatement ps = DatabaseSingleton.getInstance().getConnection().prepareStatement(sql);
            ps.setObject(1, parentAutoFlushId);
            ps.setString(2, variable);

            ResultSet rs3 = ps.executeQuery();

            int count = 0;
            if (rs3.next()) {
                count = rs3.getInt(1);
            }

            return count;

        }catch (SQLException e){
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean isEmpty() {
        return size() == 0;
    }

    @NotNull
    @Override
    public Object[] toArray() {
        Object[] arr = new Object[size()];
        int i = 0;

        for(int j=0; j<size(); j++){
            arr[i++] = get(j);
        }

        return arr;
    }

    @Override
    public boolean add(Object o) {
        UUID newUUID = DatabaseSingleton.getInstance().store(o, (u) -> {}, true);

        String insertListSql = "INSERT INTO "+listTableName+" (variable, autoFlushId1, autoFlushId2, index) VALUES (?, ?, ?, ?)";

        try {
            PreparedStatement insertStmt = DatabaseSingleton.getInstance().getConnection().prepareStatement(insertListSql);
            insertStmt.setString(1, variable);
            insertStmt.setObject(2, parentAutoFlushId);
            insertStmt.setObject(3, newUUID);
            insertStmt.setObject(4, size());
            insertStmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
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
    public boolean addAll(@NotNull Collection<? extends T> c) {
        for (T element : c) {
            this.add(element);
        }
        return true;
    }

    @Override
    public boolean addAll(int index, @NotNull Collection c) {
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
    public void clear() {
        modCount++;
        String sql = "DELETE FROM "+listTableName+" WHERE variable = ? AND autoflushid1 = ? RETURNING autoflushid2";

        try {
            PreparedStatement ps = DatabaseSingleton.getInstance().getConnection().prepareStatement(sql);
            ps.setString(1, variable);
            ps.setObject(2, parentAutoFlushId);

            ResultSet rs = ps.executeQuery();

            while (rs.next()){
                UUID autoFlushId2 = (UUID) rs.getObject("autoflushid2");
                DatabaseSingleton.getInstance().checkDelete(autoFlushId2, clazz);
            }


        }catch (SQLException e){
            throw new RuntimeException(e);
        }
    }

    @Override
    public T get(int index) {
        Objects.checkIndex(index, size());

        String sql = "SELECT autoFlushId2 FROM "+listTableName+" WHERE autoFlushId1 = ? AND index = ? AND variable = ?";

        try {
            PreparedStatement ps = DatabaseSingleton.getInstance().getConnection().prepareStatement(sql);
            ps.setObject(1, parentAutoFlushId);
            ps.setInt(2, index);
            ps.setString(3, variable);

            ResultSet rs3 = ps.executeQuery();

            if (rs3.next()){
                UUID autoFlushId2 = (UUID) rs3.getObject("autoFlushId2");
                Class<?> realClass = DatabaseSingleton.getInstance().getRealClass(autoFlushId2);

                T instance = DatabaseSingleton.getInstance().getObjectByKey(autoFlushId2, realClass, true);

                return instance;
            }

            return null;

        }catch (SQLException e){
            throw new RuntimeException(e);
        }
    }

    @Override
    public T set(int index, Object element) {
        T previous = remove(index);
        add(index, element);

        /*
        * set is no structural change, so don't invalidate iterators
        * */
        modCount -= 2;
        return previous;
    }

    @Override
    public void add(int index, Object element) {

        if (index < 0){
            throw new IndexOutOfBoundsException(index);
        }

        if (index > size()){
            throw new IndexOutOfBoundsException("Index: "+index+", Size: "+size());
        }

        /*
        * update index with higher values
        * */
        try {
            /*
             * update index with higher values
             * */
            String updateSql =
                    "UPDATE "+listTableName+" " +
                            "SET index = index + 1 " +
                            "WHERE autoflushid1 = ? AND variable = ? AND index >= ?";

            PreparedStatement updatePs = DatabaseSingleton.getInstance().getConnection().prepareStatement(updateSql);

            updatePs.setObject(1, parentAutoFlushId);
            updatePs.setString(2, variable);
            updatePs.setInt(3, index);

            updatePs.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }

        /*
        * add new item
        * */
        UUID newUUID = DatabaseSingleton.getInstance().store(element, (u) -> {}, true);

        String insertListSql = "INSERT INTO "+listTableName+" (variable, autoFlushId1, autoFlushId2, index) VALUES (?, ?, ?, ?)";

        try {
            PreparedStatement insertStmt = DatabaseSingleton.getInstance().getConnection().prepareStatement(insertListSql);
            insertStmt.setString(1, variable);
            insertStmt.setObject(2, parentAutoFlushId);
            insertStmt.setObject(3, newUUID);
            insertStmt.setObject(4, index);
            insertStmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        modCount++;
    }

    @Override
    public T remove(int index) {
        T entity = get(index);

        String sql = "DELETE FROM "+listTableName+" WHERE index = ? AND variable = ? AND autoflushid1 = ? RETURNING autoflushid2";

        try {
            PreparedStatement ps = DatabaseSingleton.getInstance().getConnection().prepareStatement(sql);
            ps.setInt(1, index);
            ps.setString(2, variable);
            ps.setObject(3, parentAutoFlushId);

            ResultSet rs = ps.executeQuery();

            rs.next();
            UUID autoFlushId2 = (UUID) rs.getObject("autoflushid2");
            DatabaseSingleton.getInstance().checkDelete(autoFlushId2, clazz);

            /*
             * update index with higher values
             * */
            String updateSql =
                    "UPDATE "+listTableName+" " +
                            "SET index = index - 1 " +
                            "WHERE autoflushid1 = ? AND variable = ? AND index > ?";

            PreparedStatement updatePs = DatabaseSingleton.getInstance().getConnection().prepareStatement(updateSql);

            updatePs.setObject(1, parentAutoFlushId);
            updatePs.setString(2, variable);
            updatePs.setInt(3, index);

            updatePs.executeUpdate();

            //TODO later do checkDelete toa void dangling ptrs, but then we need SQLLookupTable to keep ref count

        }catch (SQLException e){
            throw new RuntimeException(e);
        }

        modCount++;
        return entity;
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
}
