package com.statefulSQL.DatabaseSingleton;

import com.tverreycken.statefulsql.ClassFlush;
import com.tverreycken.statefulsql.DatabaseSingleton;
import com.tverreycken.statefulsql.access.OrderedList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.DataBaseTest;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

@ClassFlush
class ConnectionDetailsDummy {
    private int val = 1;

    public int getVal() {
        return val;
    }

    public void inc(){
        val += 1;
    }
}

public class ConnectionDetailsTests {
    @BeforeEach
    public void setUp() throws Exception {
        DataBaseTest.initDb();
        DatabaseSingleton.clear();
    }

    @AfterEach
    public void tearDown() throws Exception {
        DataBaseTest.shutdown();
        DatabaseSingleton.clear();
    }

    private void setDetails(){
        var postgres = DataBaseTest.getPostgres();
        DatabaseSingleton.setConnectionDetails(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    @Test
    void noConnectionDetails(){
        assertThrows(IllegalStateException.class, DatabaseSingleton::getInstance);
        assertThrows(IllegalStateException.class, () -> new OrderedList<>("a", ConnectionDetailsDummy.class));

        /*
        * a failed attempt may not block setting the details afterwards
        * */
        setDetails();
        assertDoesNotThrow(() -> DatabaseSingleton.getInstance().getConnection().close());
    }

    @Test
    void connectWithDetails() throws SQLException {
        setDetails();
        OrderedList<ConnectionDetailsDummy> dummies = new OrderedList<>("a", ConnectionDetailsDummy.class);
        dummies.add(new ConnectionDetailsDummy());
        dummies.get(0).inc();
        assertEquals(2, dummies.get(0).getVal());

        assertSame(DatabaseSingleton.getInstance(), DatabaseSingleton.getInstance());
        DatabaseSingleton.getInstance().getConnection().close();
    }

    @Test
    void changeDetailsWhenConnected(){
        /*
        * the new details would be ignored, so this must give an error, until cleared
        * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        assertThrows(IllegalStateException.class, this::setDetails);

        DatabaseSingleton.clear();
        assertDoesNotThrow(this::setDetails);
    }

    @Test
    void wrongDetails(){
        var postgres = DataBaseTest.getPostgres();
        DatabaseSingleton.setConnectionDetails(postgres.getJdbcUrl(), postgres.getUsername(), "wrong");
        assertThrows(RuntimeException.class, DatabaseSingleton::getInstance);
    }
}
