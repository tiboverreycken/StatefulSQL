package com.statefulSQL.DatabaseSingleton;

import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.access.MapDict;
import com.tverreycken.statefulsql.access.OrderedList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.DataBaseTest;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@ClassFlush
class RestartElement {
    private int val = 1;

    public int getVal() {
        return val;
    }

    public void inc(){
        val += 1;
    }
}

@ClassFlush
class RestartDummy {
    private final RestartElement ptr = new RestartElement();
    private final List<RestartElement> list = new ArrayList<>(List.of(new RestartElement(), new RestartElement()));
    private final Map<Integer, RestartElement> map = new HashMap<>(Map.of(5, new RestartElement()));

    public RestartElement getPtr() {
        return ptr;
    }

    public List<RestartElement> getList() {
        return list;
    }

    public Map<Integer, RestartElement> getMap() {
        return map;
    }
}

public class RestartTests {
    /*
    * Test suite loading everything back with a new DatabaseSingleton, like after a restart of the application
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

    @Test
    void loadAfterRestart(){
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        RestartDummy dum = new MapDict<>("a", String.class, RestartDummy.class).createRow("A", new RestartDummy());
        dum.getPtr().inc();
        dum.getList().get(1).inc();
        dum.getList().add(new RestartElement());
        dum.getMap().get(5).inc();

        DatabaseSingleton.clear();
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());

        MapDict<String, RestartDummy> dummies = new MapDict<>("a", String.class, RestartDummy.class);
        assertEquals(Set.of("A"), dummies.keySet());
        dum = dummies.get("A");
        assertEquals(2, dum.getPtr().getVal());
        assertEquals(3, dum.getList().size());
        assertEquals(1, dum.getList().get(0).getVal());
        assertEquals(2, dum.getList().get(1).getVal());
        assertEquals(Set.of(5), dum.getMap().keySet());
        assertEquals(2, dum.getMap().get(5).getVal());
    }

    @Test
    void sameNameForListAndMap(){
        /*
        * a list and map with the same name are 2 different collections, also after a restart
        * */
        for (int i = 1; i <= 2; i++){
            DatabaseSingleton.getInstance(DataBaseTest.getConnection());
            OrderedList<RestartElement> list = new OrderedList<>("a", RestartElement.class);
            MapDict<String, RestartElement> map = new MapDict<>("a", String.class, RestartElement.class);
            list.add(new RestartElement());
            map.put("A"+i, new RestartElement());

            assertEquals(i, list.size());
            assertEquals(i, map.size());
            DatabaseSingleton.clear();
        }
    }
}
