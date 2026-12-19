package com.statefulSQL.structure;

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
interface AbstractTypeShape {
    int area();

    void grow();

    default int doubleArea(){
        return area() * 2;
    }
}

@ClassFlush
abstract class AbstractTypeBase implements AbstractTypeShape {
    protected int size;

    AbstractTypeBase(int size){
        this.size = size;
    }

    @Override
    public void grow() {
        size += 1;
    }
}

@ClassFlush
class AbstractTypeSquare extends AbstractTypeBase {
    AbstractTypeSquare(int size){
        super(size);
    }

    @Override
    public int area() {
        return size * size;
    }
}

@ClassFlush
class AbstractTypeRectangle extends AbstractTypeBase {
    private final int height;

    AbstractTypeRectangle(int size, int height){
        super(size);
        this.height = height;
    }

    @Override
    public int area() {
        return size * height;
    }
}

@ClassFlush
class AbstractTypeHolder {
    private final AbstractTypeShape shape = new AbstractTypeSquare(2);
    private final List<AbstractTypeShape> shapes = new ArrayList<>(List.of(new AbstractTypeSquare(3), new AbstractTypeRectangle(2, 5)));
    private final Map<String, AbstractTypeBase> bases = new HashMap<>(Map.of("R", new AbstractTypeRectangle(1, 4)));

    public AbstractTypeShape getShape() {
        return shape;
    }

    public List<AbstractTypeShape> getShapes() {
        return shapes;
    }

    public Map<String, AbstractTypeBase> getBases() {
        return bases;
    }

    public int totalArea(){
        int total = shape.area();
        for (AbstractTypeShape s: shapes){
            total += s.area();
        }
        for (AbstractTypeBase b: bases.values()){
            total += b.area();
        }
        return total;
    }
}

public class AbstractTypeTests {
    /*
    * Test suite storing objects by their interface or abstract class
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
    void interfaceAsListElement(){
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        OrderedList<AbstractTypeShape> shapes = new OrderedList<>("a", AbstractTypeShape.class);
        shapes.add(new AbstractTypeSquare(2));
        shapes.add(new AbstractTypeRectangle(2, 3));

        assertEquals(2, shapes.size());
        assertEquals(4, shapes.get(0).area());
        assertEquals(6, shapes.get(1).area());
        assertEquals(12, shapes.get(1).doubleArea());

        for (AbstractTypeShape shape: shapes){
            shape.grow();
        }
        assertEquals(9, shapes.get(0).area());
        assertEquals(9, shapes.get(1).area());
    }

    @Test
    void abstractClassAsMapValue(){
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        MapDict<String, AbstractTypeBase> shapes = new MapDict<>("a", String.class, AbstractTypeBase.class);
        shapes.put("A", new AbstractTypeSquare(2));
        shapes.get("A").grow();

        assertEquals(9, shapes.get("A").area());
        assertEquals(9, shapes.remove("A").area());
        assertTrue(shapes.isEmpty());
    }

    @Test
    void abstractAttributes(){
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        OrderedList<AbstractTypeHolder> holders = new OrderedList<>("a", AbstractTypeHolder.class);
        AbstractTypeHolder holder = holders.createRow(new AbstractTypeHolder());
        assertEquals(4+9+10+4, holder.totalArea());

        holder.getShape().grow();
        holder.getShapes().get(1).grow();
        holder.getBases().get("R").grow();
        assertEquals(9+9+15+8, holder.totalArea());
    }
}
