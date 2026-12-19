package com.statefulSQL.contract;

import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.access.OrderedList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.DataBaseTest;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@ClassFlush
class ListHolder {
    private final List<Item> items = new ArrayList<>();

    public List<Item> getItems() {
        return items;
    }
}

public class ListContractTests {
    /**
     * Both list implementations must behave like a java.util.List:
     * 'access' is an OrderedList, 'internal' is a List attribute of a stored object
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

    private List<Item> create(String kind, int... values){
        List<Item> list = kind.equals("access") ? new OrderedList<>("items", Item.class)
                : new OrderedList<>("holders", ListHolder.class).createRow(new ListHolder()).getItems();
        for (int value: values){
            list.add(new Item(value));
        }
        return list;
    }

    private List<Integer> values(List<Item> list){
        List<Integer> values = new ArrayList<>();
        for (int i = 0; i < list.size(); i++){
            values.add(list.get(i).getVal());
        }
        return values;
    }

    private List<Integer> iterated(Iterable<Item> items){
        List<Integer> values = new ArrayList<>();
        for (Item item: items){
            values.add(item.getVal());
        }
        return values;
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void iterationKeepsOrderAndStoresChanges(String kind){
        List<Item> list = create(kind, 1, 2, 3);

        /*
        * An SQL update moves the row, this may not change the order
        * */
        list.get(0).setVal(10);
        assertEquals(List.of(10, 2, 3), iterated(list));

        for (Item item: list){
            item.setVal(item.getVal() + 1);
        }
        assertEquals(List.of(11, 3, 4), values(list));

        assertEquals(11, ((Item) list.toArray()[0]).getVal());
        assertEquals(11, list.toArray(new Item[0])[0].getVal());
        assertEquals(List.of(11, 3, 4), list.stream().map(Item::getVal).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void setReturnsPrevious(String kind){
        List<Item> list = create(kind, 1, 2, 3);

        assertEquals(2, list.set(1, new Item(20)).getVal());
        assertEquals(List.of(1, 20, 3), values(list));

        list.set(2, list.get(2));
        assertEquals(List.of(1, 20, 3), values(list));
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void indexOutOfBounds(String kind){
        List<Item> list = create(kind, 1, 2);

        for (int index: new int[]{-1, 2}){
            assertThrows(IndexOutOfBoundsException.class, () -> list.get(index));
            assertThrows(IndexOutOfBoundsException.class, () -> list.set(index, new Item(9)));
            assertThrows(IndexOutOfBoundsException.class, () -> list.remove(index));
        }
        assertThrows(IndexOutOfBoundsException.class, () -> list.add(-1, new Item(9)));
        assertThrows(IndexOutOfBoundsException.class, () -> list.add(3, new Item(9)));
        assertEquals(List.of(1, 2), values(list));

        list.add(2, new Item(3));
        assertEquals(List.of(1, 2, 3), values(list));
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void sameObjectTwice(String kind){
        List<Item> list = create(kind, 1, 2);
        list.add(list.get(0));
        assertEquals(List.of(1, 2, 1), values(list));
        assertEquals(0, list.indexOf(list.get(0)));
        assertEquals(2, list.lastIndexOf(list.get(0)));

        assertEquals(1, list.remove(2).getVal());
        assertEquals(List.of(1, 2), values(list));

        list.get(0).setVal(7);
        assertEquals(List.of(7, 2), values(list));

        list.add(0, list.get(1));
        assertEquals(List.of(2, 7, 2), values(list));
        list.remove(list.get(0));
        assertEquals(List.of(7, 2), values(list));
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void bulkOperations(String kind){
        List<Item> list = create(kind, 1, 2, 3, 4);
        Item first = list.get(0);
        Item second = list.get(1);

        assertFalse(list.removeAll(List.of(new Item(99))));
        assertTrue(list.removeAll(List.of(first)));
        assertEquals(List.of(2, 3, 4), values(list));

        assertFalse(list.retainAll(new ArrayList<>(list)));
        assertTrue(list.retainAll(List.of(second)));
        assertEquals(List.of(2), values(list));

        list.addAll(0, List.of(new Item(5), new Item(6)));
        assertEquals(List.of(5, 6, 2), values(list));
        assertTrue(list.removeIf(i -> i.getVal() == 6));
        list.sort(Comparator.comparing(Item::getVal));
        assertEquals(List.of(2, 5), values(list));

        list.clear();
        assertTrue(list.isEmpty());
        assertFalse(list.contains(second));
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void iterators(String kind){
        List<Item> list = create(kind, 1, 2, 3);

        Iterator<Item> it = list.iterator();
        it.next();
        it.remove();
        assertEquals(2, it.next().getVal());
        assertEquals(List.of(2, 3), values(list));

        ListIterator<Item> lit = list.listIterator(1);
        assertEquals(3, lit.next().getVal());
        lit.set(new Item(30));
        lit.add(new Item(40));
        assertFalse(lit.hasNext());
        assertEquals(40, lit.previous().getVal());
        assertEquals(List.of(2, 30, 40), values(list));

        assertThrows(NoSuchElementException.class, () -> {
            Iterator<Item> end = list.iterator();
            while (true){
                end.next();
            }
        });
        assertThrows(ConcurrentModificationException.class, () -> {
            for (Item ignored: list){
                list.add(new Item(0));
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void subListIsLiveView(String kind){
        List<Item> list = create(kind, 1, 2, 3, 4);
        List<Item> sub = list.subList(1, 3);

        assertFalse(sub.isEmpty());
        assertEquals(List.of(2, 3), iterated(sub));
        assertEquals(1, sub.indexOf(list.get(2)));

        sub.set(0, new Item(20));
        sub.add(new Item(35));
        sub.remove(1);
        assertEquals(List.of(1, 20, 35, 4), values(list));

        sub.clear();
        assertTrue(sub.isEmpty());
        assertEquals(List.of(1, 4), values(list));
    }

    @ParameterizedTest
    @ValueSource(strings = {"access", "internal"})
    void derivedClassAsElement(String kind){
        List<Item> list = create(kind, 1);
        list.add(new SubItem(2));

        assertEquals(2, list.size());
        assertEquals(List.of(1, 2), iterated(list));

        SubItem sub = (SubItem) list.get(1);
        assertTrue(list.contains(sub));
        assertEquals(1, list.indexOf(sub));
        assertTrue(list.remove(sub));
        assertEquals(List.of(1), values(list));

        /*
        * removed, but a pointer to it keeps working and can be stored again
        * */
        assertEquals(5, sub.getExtra());
        list.add(sub);
        assertEquals(5, ((SubItem) list.get(1)).getExtra());
    }
}
