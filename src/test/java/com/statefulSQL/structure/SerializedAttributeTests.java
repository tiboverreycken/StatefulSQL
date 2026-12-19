package com.statefulSQL.structure;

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
class SerializedDummy {
    private Map<String, Integer> scores = new HashMap<>();
    private List<String> names = new ArrayList<>();
    private Map<UUID, List<Integer>> nested = new HashMap<>();
    private UUID id = null;
    private String text = "";

    public Map<String, Integer> getScores() {
        return scores;
    }

    public List<String> getNames() {
        return names;
    }

    public Map<UUID, List<Integer>> getNested() {
        return nested;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public void addScore(String name, Integer score){
        scores.put(name, score);
    }

    public void addName(String name){
        names.add(name);
    }

    public void addNested(UUID key, int value){
        nested.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
    }
}

public class SerializedAttributeTests {
    /*
    * Test suite for attributes stored inside the table itself (no ClassFlush objects)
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

    private SerializedDummy create(){
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        return new OrderedList<>("a", SerializedDummy.class).createRow(new SerializedDummy());
    }

    @Test
    void mapAttribute(){
        SerializedDummy dum = create();
        assertTrue(dum.getScores().isEmpty());

        dum.addScore("A", 1);
        dum.addScore("B", 2);
        dum.addScore("A", 3);
        assertEquals(Map.of("A", 3, "B", 2), dum.getScores());
    }

    @Test
    void mapAttributeNullValue(){
        /*
        * a null value may not depend on which entry comes first
        * */
        SerializedDummy dum = create();
        dum.addScore("A", null);
        assertEquals(1, dum.getScores().size());
        assertTrue(dum.getScores().containsKey("A"));
        assertNull(dum.getScores().get("A"));

        dum.addScore("B", 2);
        assertNull(dum.getScores().get("A"));
        assertEquals(2, dum.getScores().get("B"));
    }

    @Test
    void listAttribute(){
        SerializedDummy dum = create();
        List<String> names = Arrays.asList("", null, "null", "with \"quotes\"", "a,b", "{}", "é€", "new\nline");
        for (String name: names){
            dum.addName(name);
        }
        assertEquals(names, dum.getNames());
    }

    @Test
    void nestedAttribute(){
        SerializedDummy dum = create();
        UUID key1 = UUID.randomUUID();
        UUID key2 = UUID.randomUUID();
        dum.addNested(key1, 1);
        dum.addNested(key1, 2);
        dum.addNested(key2, 3);
        assertEquals(Map.of(key1, List.of(1, 2), key2, List.of(3)), dum.getNested());
    }

    @Test
    void simpleAttributes(){
        SerializedDummy dum = create();
        assertNull(dum.getId());

        UUID id = UUID.randomUUID();
        dum.setId(id);
        assertEquals(id, dum.getId());
        dum.setId(null);
        assertNull(dum.getId());

        for (String text: new String[]{"null", "'; DROP TABLE serializeddummy; --", "  spaces  ", "", null}){
            dum.setText(text);
            assertEquals(text, dum.getText());
        }
    }
}
