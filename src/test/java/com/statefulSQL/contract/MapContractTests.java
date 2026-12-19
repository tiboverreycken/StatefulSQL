package com.statefulSQL.contract;

import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.access.MapDict;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.DataBaseTest;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@ClassFlush
class MapHolder {
    private final Map<Integer, Item> items = new HashMap<>();

    public Map<Integer, Item> getItems() {
        return items;
    }
}

public class MapContractTests {
    /**
     * Both map implementations must behave like a java.util.Map:
     * 'access' is a MapDict, 'internal' is a Map attribute of a stored object
     * */

    @BeforeEach
    public void setUp() throws Exception {
        DataBaseTest.initDb();
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
    }

    @AfterEach
    public void tearDown() throws Exception {
        DataBaseTest.shutdown();
        DatabaseSingleton.clear();
    }

    private Map<Integer, Item> create(String kind){
        return kind.equals("access") ? new MapDict<>("items", Integer.class, Item.class)
                : new MapDict<>("holders", String.class, MapHolder.class).createRow("A", new MapHolder()).getItems();
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void putReturnsPrevious(String kind){
        Map<Integer, Item> map = create(kind);

        assertNull(map.put(1, new Item(10)));
        assertEquals(10, map.put(1, new Item(11)).getVal());
        assertEquals(11, map.get(1).getVal());
        assertEquals(1, map.size());

        map.put(1, map.get(1));
        assertEquals(11, map.get(1).getVal());

        assertNull(map.get(2));
        assertNull(map.remove(2));
        assertEquals(12, map.getOrDefault(2, new Item(12)).getVal());
        assertEquals(11, map.remove(1).getVal());
        assertTrue(map.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void viewsStoreChanges(String kind){
        Map<Integer, Item> map = create(kind);
        map.putAll(Map.of(1, new Item(1), 2, new Item(2)));

        for (Item item: map.values()){
            item.setVal(item.getVal() * 10);
        }
        for (Map.Entry<Integer, Item> entry: map.entrySet()){
            assertEquals(entry.getKey() * 10, entry.getValue().getVal());
            entry.getValue().setVal(entry.getKey());
        }
        assertEquals(1, map.get(1).getVal());
        assertEquals(2, map.get(2).getVal());
        assertEquals(Set.of(1, 2), map.keySet());
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void sameObjectTwice(String kind){
        Map<Integer, Item> map = create(kind);
        map.put(1, new Item(5));
        map.put(2, map.get(1));

        map.remove(1);
        assertFalse(map.containsKey(1));
        assertEquals(5, map.get(2).getVal());
        assertEquals(1, map.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void derivedClassAsValue(String kind){
        Map<Integer, Item> map = create(kind);
        map.put(1, new SubItem(3));

        assertEquals(1, map.size());
        assertEquals(3, map.get(1).getVal());
        assertEquals(5, ((SubItem) map.get(1)).getExtra());
        assertEquals(1, map.values().size());
        assertTrue(map.containsValue(map.get(1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void clearRemovesElements(String kind) throws Exception {
        Map<Integer, Item> map = create(kind);
        map.put(1, new Item(1));
        map.put(2, new Item(2));
        map.clear();

        assertTrue(map.isEmpty());
        var rs = DataBaseTest.getConnection().createStatement().executeQuery("SELECT COUNT(*) FROM item");
        rs.next();
        assertEquals(0, rs.getInt(1));
    }
}
