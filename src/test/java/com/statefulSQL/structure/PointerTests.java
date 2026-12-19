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
class PointerAnimal {
    protected int age = 1;

    public int getAge() {
        return age;
    }

    public void birthday(){
        age += 1;
    }

    public String sound(){
        return "...";
    }
}

@ClassFlush
class PointerDog extends PointerAnimal {
    private int tricks = 2;

    public int getTricks() {
        return tricks;
    }

    public void learn(){
        tricks += 1;
    }

    @Override
    public void birthday(){
        age += 7;
    }

    @Override
    public String sound(){
        return "woof";
    }
}

@ClassFlush
class PointerOwner {
    private PointerAnimal pet;

    PointerOwner(PointerAnimal pet){
        this.pet = pet;
    }

    public PointerAnimal getPet() {
        return pet;
    }

    public void setPet(PointerAnimal pet) {
        this.pet = pet;
    }

    public void petBirthday(){
        pet.birthday();
    }
}

@ClassFlush
class PointerBuilder {
    private int a = 0;
    private int b = 0;

    public PointerBuilder setA(int a){
        this.a = a;
        return this;
    }

    public PointerBuilder setB(int b){
        this.b = b;
        return this;
    }

    public int sum(){
        return a + b;
    }
}

public class PointerTests {
    /*
    * Test suite for attributes pointing to another stored object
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
    void sharedPointer(){
        /*
        * 2 owners of the same pet, a change by 1 owner must be visible for the other
        * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        MapDict<String, PointerOwner> owners = new MapDict<>("a", String.class, PointerOwner.class);

        PointerOwner owner1 = owners.createRow("A", new PointerOwner(new PointerAnimal()));
        PointerOwner owner2 = owners.createRow("B", new PointerOwner(owner1.getPet()));

        owner1.petBirthday();
        assertEquals(2, owner2.getPet().getAge());
        assertEquals(owner1.getPet(), owner2.getPet());

        /*
        * owner 1 gets another pet, owner 2 must keep the old one
        * */
        owner1.setPet(new PointerAnimal());
        assertEquals(1, owner1.getPet().getAge());
        assertEquals(2, owner2.getPet().getAge());

        owners.remove("A");
        assertEquals(2, owners.get("B").getPet().getAge());
    }

    @Test
    void derivedPointer(){
        /*
        * attribute has type Animal, but the stored object is a Dog
        * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        OrderedList<PointerOwner> owners = new OrderedList<>("a", PointerOwner.class);
        PointerOwner owner = owners.createRow(new PointerOwner(new PointerDog()));

        assertEquals("woof", owner.getPet().sound());
        owner.petBirthday();
        assertEquals(8, owner.getPet().getAge());

        assertTrue(owner.getPet() instanceof PointerDog);
        PointerDog dog = (PointerDog) owner.getPet();
        dog.learn();
        assertEquals(3, ((PointerDog) owners.get(0).getPet()).getTricks());

        /*
        * replace by a normal animal
        * */
        owner.setPet(new PointerAnimal());
        assertFalse(owner.getPet() instanceof PointerDog);
        assertEquals("...", owner.getPet().sound());
    }

    @Test
    void methodReturningThis(){
        /*
        * chained calls must all be stored, not only the first one
        * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        OrderedList<PointerBuilder> builders = new OrderedList<>("a", PointerBuilder.class);
        PointerBuilder builder = builders.createRow(new PointerBuilder());

        builder.setA(1).setB(2);
        assertEquals(3, builder.sum());
        assertEquals(3, builders.get(0).sum());
    }

    @Test
    void multipleReferencesToSameRow(){
        /*
        * get the same object twice, both must see the changes of the other
        * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        OrderedList<PointerAnimal> animals = new OrderedList<>("a", PointerAnimal.class);
        animals.add(new PointerAnimal());

        PointerAnimal ref1 = animals.get(0);
        PointerAnimal ref2 = animals.get(0);
        ref1.birthday();
        ref2.birthday();
        assertEquals(3, ref1.getAge());
        assertEquals(3, ref2.getAge());
        assertEquals(ref1, ref2);
    }
}
