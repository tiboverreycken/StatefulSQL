package com.statefulSQL.structure;


import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.access.MapDict;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.DataBaseTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ClassFlush
class ArrayDummyElement1{
    public int getVal() {
        return val;
    }

    public void setVal(int val) {
        this.val = val;
    }

    private int val = 0;
}

@ClassFlush
class ArrayDummy1{
    private int[] array1 = {1, 2, -1, 4};
    private String[] array2 = {"", "a", null};

    private String[] array3 = {null, "", "a"};

    public String[] getArray4() {
        return array4;
    }

    private String[] array4 = {null, null, null};

    public ArrayDummyElement1[] getArray5() {
        return array5;
    }

    private ArrayDummyElement1[] array5 = {null};

    public void setArray4(int index, String item){
        array4[index] = item;
    }

    public void setArray5(int index, ArrayDummyElement1 item){
        array5[index] = item;
    }

    public int[] getArray1() {
        return array1;
    }

    public String[] getArray2() {
        return array2;
    }

    public String[] getArray3() {
        return array3;
    }
}

public class ArrayTests {
    /*
    * Test suite containing objects with arrays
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
    void arraySerializer(){
        /*
        * check that the array serializer works properly for array fields.
        * */

        DatabaseSingleton.getInstance(DataBaseTest.getConnection());

        MapDict<String, ArrayDummy1> dummies = new MapDict<>("a",String.class, ArrayDummy1.class);
        ArrayDummy1 a = dummies.createRow("A", new ArrayDummy1());

        /*
        * verify arrays correct init
        * */
        assertEquals(4, a.getArray1().length);
        assertEquals(1, a.getArray1()[0]);
        assertEquals(2, a.getArray1()[1]);
        assertEquals(-1, a.getArray1()[2]);
        assertEquals(4, a.getArray1()[3]);

        assertEquals(3, a.getArray2().length);
        assertEquals("", a.getArray2()[0]);
        assertEquals("a", a.getArray2()[1]);
        assertEquals(null, a.getArray2()[2]);

        assertEquals(3, a.getArray3().length);
        assertEquals(null, a.getArray3()[0]);
        assertEquals("", a.getArray3()[1]);
        assertEquals("a", a.getArray3()[2]);

        assertEquals(3, a.getArray4().length);
        assertEquals(null, a.getArray4()[0]);
        assertEquals(null, a.getArray4()[1]);
        assertEquals(null, a.getArray4()[2]);

        assertEquals(1, a.getArray5().length);
        assertEquals(null, a.getArray5()[0]);

        /*
        * set array4[2] to "b"
        * */
        a.setArray4(2, "b");

        assertEquals(3, a.getArray4().length);
        assertEquals(null, a.getArray4()[0]);
        assertEquals(null, a.getArray4()[1]);
        assertEquals("b", a.getArray4()[2]);

        /*
        * assign a value to array5
        * init val with 3
        * */
        ArrayDummyElement1 dumm = new ArrayDummyElement1();
        dumm.setVal(3);

        a.setArray5(0, dumm);
        assertEquals(1, a.getArray5().length);
        assertEquals(3, a.getArray5()[0].getVal());

        /*
        * change val to 4
        * */
        a.getArray5()[0].setVal(4);
        assertEquals(4, a.getArray5()[0].getVal());

    }
}
