package com.statefulSQL.internal;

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
class NestedEmployee {
    private int salary;

    NestedEmployee(int salary){
        this.salary = salary;
    }

    public int getSalary() {
        return salary;
    }

    public void raise(int amount){
        salary += amount;
    }
}

@ClassFlush
class NestedTeam {
    private final List<NestedEmployee> employees = new ArrayList<>();

    public List<NestedEmployee> getEmployees() {
        return employees;
    }

    public void hire(int salary){
        employees.add(new NestedEmployee(salary));
    }
}

@ClassFlush
class NestedCompany {
    private final Map<String, NestedTeam> teams = new HashMap<>();

    public Map<String, NestedTeam> getTeams() {
        return teams;
    }

    public void hire(String team, int salary){
        if (!teams.containsKey(team)){
            teams.put(team, new NestedTeam());
        }
        teams.get(team).hire(salary);
    }

    public void raiseAll(int amount){
        for (NestedTeam team: teams.values()){
            for (NestedEmployee employee: team.getEmployees()){
                employee.raise(amount);
            }
        }
    }

    public int totalSalary(){
        return teams.values().stream().flatMap(t -> t.getEmployees().stream()).mapToInt(NestedEmployee::getSalary).sum();
    }
}

public class NestedStructureTests {
    /*
    * Test suite for a structure of multiple levels: company -> map of teams -> list of employees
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
    void changeAllLevels(){
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        MapDict<String, NestedCompany> companies = new MapDict<>("a", String.class, NestedCompany.class);
        NestedCompany company = companies.createRow("A", new NestedCompany());

        company.hire("dev", 100);
        company.hire("dev", 200);
        company.hire("sales", 300);
        assertEquals(600, company.totalSalary());
        assertEquals(2, company.getTeams().get("dev").getEmployees().size());

        company.raiseAll(10);
        assertEquals(630, company.totalSalary());

        /*
        * change the lowest level directly
        * */
        company.getTeams().get("dev").getEmployees().get(1).raise(1);
        assertEquals(631, companies.get("A").totalSalary());

        company.getTeams().remove("sales");
        assertEquals(321, companies.get("A").totalSalary());
    }

    @Test
    void storePrefilledStructure(){
        /*
        * everything is filled before it is stored
        * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        NestedCompany preCompany = new NestedCompany();
        preCompany.hire("dev", 100);
        preCompany.hire("sales", 300);

        NestedCompany company = new OrderedList<>("a", NestedCompany.class).createRow(preCompany);
        assertEquals(400, company.totalSalary());

        /*
        * the original object is not linked
        * */
        preCompany.raiseAll(5);
        assertEquals(400, company.totalSalary());
    }

    @Test
    void moveEmployee(){
        /*
        * move an employee to another team, and keep a pointer to it
        * */
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        NestedCompany company = new OrderedList<>("a", NestedCompany.class).createRow(new NestedCompany());
        company.hire("dev", 100);
        company.hire("sales", 300);

        List<NestedEmployee> dev = company.getTeams().get("dev").getEmployees();
        List<NestedEmployee> sales = company.getTeams().get("sales").getEmployees();

        NestedEmployee employee = dev.remove(0);
        employee.raise(50);
        sales.add(0, employee);
        employee.raise(50);

        assertTrue(dev.isEmpty());
        assertEquals(2, sales.size());
        assertEquals(200, sales.get(0).getSalary());
        assertEquals(500, company.totalSalary());
    }

    @Test
    void nullElements(){
        DatabaseSingleton.getInstance(DataBaseTest.getConnection());
        NestedTeam team = new OrderedList<>("a", NestedTeam.class).createRow(new NestedTeam());
        List<NestedEmployee> employees = team.getEmployees();
        employees.add(null);
        employees.add(new NestedEmployee(1));
        employees.add(null);

        assertEquals(3, employees.size());
        assertNull(employees.get(0));
        assertEquals(1, employees.get(1).getSalary());
        assertEquals(0, employees.indexOf(null));
        assertEquals(2, employees.lastIndexOf(null));

        assertNull(employees.remove(0));
        employees.set(1, new NestedEmployee(2));
        assertEquals(2, employees.size());
        assertFalse(employees.contains(null));
        assertEquals(2, employees.get(1).getSalary());
    }
}
