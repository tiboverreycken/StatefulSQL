package com.statefulSQL.contract;

import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.access.OrderedList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.DataBaseTest;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@ClassFlush
class Primitives {
    private short s = 1;
    private byte b = 2;
    private char c = 'c';
    private long l = 4;
    private float f = 5.5f;
    private double d = 6.5;
    private boolean bool = true;
    private Short boxed = 7;
    private Integer empty = null;
    private String text = "it's \"quoted\"";
    private List<Integer> numbers = new ArrayList<>(List.of(1, 2));

    public void change(){
        s += 1;
        b += 1;
        c = 'd';
        l += 1;
        text = null;
        numbers.add(3);
    }

    public String print(){
        return s+" "+b+" "+c+" "+l+" "+f+" "+d+" "+bool+" "+boxed+" "+empty+" "+text+" "+numbers;
    }
}

@ClassFlush
class Holder {
    private Item item = new Item(1);
    private List<Item> first = new ArrayList<>(List.of(new Item(1)));
    private List<Item> second = new ArrayList<>(List.of(new Item(2), new Item(3)));
    private Map<String, Item> firstMap = new HashMap<>(Map.of("A", new Item(1)));
    private Map<String, Item> secondMap = new HashMap<>(Map.of("A", new Item(2), "B", new Item(3)));

    public Item getItem() {
        return item;
    }

    public void setItem(Item item) {
        this.item = item;
    }

    public List<Item> getFirst() {
        return first;
    }

    public void setFirst(List<Item> first) {
        this.first = first;
    }

    public List<Item> getSecond() {
        return second;
    }

    public Map<String, Item> getFirstMap() {
        return firstMap;
    }

    public void setFirstMap(Map<String, Item> firstMap) {
        this.firstMap = firstMap;
    }

    public Map<String, Item> getSecondMap() {
        return secondMap;
    }
}

@ClassFlush
class EqualHolder {
    private final List<EqualItem> items = new ArrayList<>(List.of(new EqualItem("x"), new EqualItem("x")));

    public List<EqualItem> getItems() {
        return items;
    }
}

@ClassFlush
class NullHolder {
    private String[] array = null;
    private List<Integer> numbers = null;
    private Map<String, Integer> map = null;
    private List<Item> items = null;

    public List<Item> getItems() {
        return items;
    }

    public String print(){
        return array+" "+numbers+" "+map;
    }
}

@ClassFlush
class ArrayHolder {
    private Item[] items = {new Item(0)};

    public Item[] getItems() {
        return items;
    }

    public void setItems(Item[] items) {
        this.items = items;
    }
}

@ClassFlush
class Node {
    private Node other;

    public Node getOther() {
        return other;
    }

    public void setOther(Node other) {
        this.other = other;
    }
}

public class ObjectStateTests {
    /**
     * Changing the attributes of an object must be stored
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

    private Holder holder(){
        return new OrderedList<>("holders", Holder.class).createRow(new Holder());
    }

    private void restart(){
        /*
        * simulate a restart of the application, only the database is kept
        * */
        DatabaseSingleton.clear();
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
    }

    @Test
    void allPrimitiveTypes(){
        new OrderedList<>("p", Primitives.class).add(new Primitives());
        restart();

        Primitives p = new OrderedList<>("p", Primitives.class).get(0);
        assertEquals("1 2 c 4 5.5 6.5 true 7 null it's \"quoted\" [1, 2]", p.print());
        p.change();
        restart();

        p = new OrderedList<>("p", Primitives.class).get(0);
        assertEquals("2 3 d 5 5.5 6.5 true 7 null null [1, 2, 3]", p.print());
    }

    @Test
    void multipleAttributesOfSameType(){
        Holder holder = holder();

        assertEquals(1, holder.getFirst().size());
        assertEquals(2, holder.getSecond().size());
        assertEquals(1, holder.getFirst().get(0).getVal());
        assertEquals(2, holder.getSecond().get(0).getVal());
        assertFalse(holder.getFirst().contains(holder.getSecond().get(1)));
        holder.getFirst().add(new Item(9));
        assertEquals(9, holder.getFirst().get(1).getVal());

        assertEquals(1, holder.getFirstMap().size());
        assertEquals(1, holder.getFirstMap().get("A").getVal());
        assertEquals(2, holder.getSecondMap().get("A").getVal());
        assertFalse(holder.getFirstMap().containsKey("B"));
        holder.getFirstMap().clear();
        assertEquals(2, holder.getSecondMap().size());
    }

    @Test
    void replacePointer(){
        Holder holder = holder();
        Item old = holder.getItem();

        holder.setItem(new Item(50));
        assertEquals(50, holder.getItem().getVal());
        holder.getItem().setVal(51);
        assertEquals(51, holder.getItem().getVal());
        assertEquals(1, old.getVal());

        /*
        * share an already stored object
        * */
        Item shared = holder.getFirst().get(0);
        holder.setItem(shared);
        shared.setVal(60);
        assertEquals(60, holder.getItem().getVal());

        holder.setItem(null);
        assertNull(holder.getItem());
        assertEquals(60, holder.getFirst().get(0).getVal());

        holder.setItem(new Item(70));
        assertEquals(70, holder.getItem().getVal());
    }

    @Test
    void replaceCollections(){
        Holder holder = holder();

        holder.setFirst(new ArrayList<>(List.of(new Item(7), new Item(8))));
        assertEquals(2, holder.getFirst().size());
        assertEquals(7, holder.getFirst().get(0).getVal());
        assertEquals(2, holder.getSecond().size());

        /*
        * keep some of the old elements
        * */
        holder.setFirst(new ArrayList<>(holder.getFirst().subList(1, 2)));
        assertEquals(1, holder.getFirst().size());
        assertEquals(8, holder.getFirst().get(0).getVal());

        holder.setFirstMap(new HashMap<>(Map.of("Z", new Item(26))));
        assertEquals(Set.of("Z"), holder.getFirstMap().keySet());
        assertEquals(26, holder.getFirstMap().get("Z").getVal());
    }

    @Test
    void equalObjectsStayDifferentObjects(){
        EqualHolder holder = new OrderedList<>("e", EqualHolder.class).createRow(new EqualHolder());

        holder.getItems().get(0).setVal(1);
        assertEquals(1, holder.getItems().get(0).getVal());
        assertEquals(0, holder.getItems().get(1).getVal());
    }

    @Test
    void removeAndStoreAgain(){
        /*
        * Move an object with attributes to another list
        * */
        OrderedList<Holder> from = new OrderedList<>("from", Holder.class);
        OrderedList<Holder> to = new OrderedList<>("to", Holder.class);
        Holder holder = from.createRow(new Holder());

        from.remove(holder);
        to.add(holder);

        assertEquals(0, from.size());
        assertEquals(1, to.get(0).getFirst().size());
        assertEquals(3, to.get(0).getSecond().get(1).getVal());
        assertEquals(3, to.get(0).getSecondMap().get("B").getVal());
        assertEquals(1, to.get(0).getItem().getVal());
    }

    @Test
    void storedAfterError(){
        /*
        * An Error inside a method may not stop the object from being stored
        * */
        Item item = new OrderedList<>("items", Item.class).createRow(new Item(1));

        assertThrows(AssertionError.class, item::fail);
        item.setVal(10);
        restart();
        assertEquals(10, new OrderedList<>("items", Item.class).get(0).getVal());
    }

    @Test
    void usableAsHashKey(){
        Item item = new OrderedList<>("items", Item.class).createRow(new Item(1));

        Set<Item> set = new HashSet<>(Set.of(item));
        item.setVal(2);
        assertTrue(set.contains(item));
        assertTrue(set.contains(new OrderedList<>("items", Item.class).get(0)));
    }

    private int storedVal(int index) throws Exception {
        /*
        * read directly from SQL, so no java cache can hide a missing update
        * */
        var rs = DataBaseTest.getConnection().createStatement().executeQuery(
                "SELECT t.val FROM item t JOIN statefulSQLOrderedList o ON t.autoflushid = o.autoflushid WHERE o.index = "+index);
        assertTrue(rs.next());
        return rs.getInt(1);
    }

    @Test
    void storedAfterEquals() throws Exception {
        OrderedList<Item> items = new OrderedList<>("items", Item.class);
        Item item = items.createRow(new Item(1));

        assertTrue(items.contains(item));
        assertNotEquals(item, new Item(1));
        assertNotEquals(item, null);
        item.setVal(5);
        assertEquals(5, storedVal(0));
    }

    @Test
    void storedInSqlAfterError() throws Exception {
        Item item = new OrderedList<>("items", Item.class).createRow(new Item(1));

        assertThrows(AssertionError.class, item::fail);
        assertEquals(2, storedVal(0));
        item.setVal(10);
        assertEquals(10, storedVal(0));
    }

    @Test
    void nullAttributes(){
        NullHolder holder = new OrderedList<>("n", NullHolder.class).createRow(new NullHolder());

        assertEquals("null null null", holder.print());
        assertTrue(holder.getItems().isEmpty());
        holder.getItems().add(new Item(3));
        assertEquals(3, holder.getItems().get(0).getVal());
    }

    @Test
    void resizeArray(){
        ArrayHolder holder = new OrderedList<>("arr", ArrayHolder.class).createRow(new ArrayHolder());

        holder.setItems(new Item[]{new Item(1), null, new Item(3)});
        assertEquals(3, holder.getItems().length);
        assertNull(holder.getItems()[1]);
        assertEquals(3, holder.getItems()[2].getVal());

        holder.setItems(new Item[]{holder.getItems()[2]});
        assertEquals(1, holder.getItems().length);
        assertEquals(3, holder.getItems()[0].getVal());
    }

    @Test
    void circularPointerKeepsObject(){
        /*
        * Removing the pointer back may not delete the object, because the list still contains it
        * */
        OrderedList<Node> nodes = new OrderedList<>("nodes", Node.class);
        Node first = new Node();
        Node second = new Node();
        first.setOther(second);
        second.setOther(first);

        Node stored = nodes.createRow(first);
        assertEquals(stored, stored.getOther().getOther());
        stored.getOther().setOther(null);

        assertEquals(1, nodes.size());
        assertNotNull(nodes.get(0).getOther());
        assertNull(nodes.get(0).getOther().getOther());
    }

    @Test
    void sameObjectInMultipleCollections(){
        OrderedList<Item> first = new OrderedList<>("first", Item.class);
        OrderedList<Item> second = new OrderedList<>("second", Item.class);
        first.add(new Item(1));
        second.add(first.get(0));

        second.get(0).setVal(2);
        assertEquals(2, first.get(0).getVal());

        first.clear();
        assertEquals(1, second.size());
        assertEquals(2, second.get(0).getVal());
    }
}
