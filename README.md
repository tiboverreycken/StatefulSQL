# StatefulSQL

Change a Java object, and the change is stored in PostgreSQL automatically.

```xml
<dependency>
    <groupId>io.github.tiboverreycken</groupId>
    <artifactId>statefulsql</artifactId>
    <version>1.0.0</version>
</dependency>
```

Requires Java 17+. Run `mvn install` to install it locally (the tests need Docker, skip them with `-DskipTests`).

## Usage

Annotate each class that must be stored with `@ClassFlush`:

```java
@ClassFlush
public class Account {
    private int balance = 0;
    private List<Payment> payments = new ArrayList<>(); // Payment is also a @ClassFlush

    public int getBalance() { return balance; }
    public void deposit(int amount) { balance += amount; }
}
```

Connect once at startup, then use a stored collection:

```java
DatabaseSingleton.setConnectionDetails("jdbc:postgresql://localhost:5432/mydb", user, password);

MapDict<String, Account> accounts = new MapDict<>("accounts", String.class, Account.class);

Account account = accounts.createRow("Alice", new Account());
account.deposit(10);                  // stored
accounts.get("Alice").getBalance();   // 10, also after a restart
```

| Collection                         | Behaves like     |
|------------------------------------|------------------|
| `OrderedList<>(name, Class)`       | `java.util.List` |
| `MapDict<>(name, keyClass, Class)` | `java.util.Map`  |

Using the library without connection details throws an `IllegalStateException`.
You can also pass your own connection once, with `DatabaseSingleton.getInstance(connection)`.

The name identifies the collection in the database. Tables are created on first use.

For a class you can't annotate, call `DatabaseSingleton.addClassFlush(SomeClass.class)` before using it.

## Rules

- **Use the stored object**, so the one returned by `createRow` or `get`. The object you passed in is not tracked.
- **Change objects through their methods.** Writing a field from outside (`account.balance = 5`) is not stored.
  Classes and methods can't be `final`.
- Annotate every class of an inheritance chain, `@ClassFlush` is not inherited.
- Declare collection attributes as `List`, `Map` or an array. With `@ClassFlush` elements, changes to the collection
  are stored directly. With other elements (`List<Integer>`), only changes made inside a method of the class are stored.
- `keySet()`, `values()` and `entrySet()` of a map are copies: changing an element is stored, removing from them is not.
- Map keys can be a `String`, `Integer` or `UUID`.
- The table name is the simple class name, so it must be unique and can't be an SQL keyword (`User`, `Order`).
- Removing an object does not remove the objects it points to.
- 2 stored objects are `equals` when they are the same row, your own `equals` is only used to compare with an object that is not stored.
- Not thread safe, use it from 1 thread.

## Custom types

Primitives, `String`, `UUID`, and lists, maps and arrays of `Integer`, `Double`, `Boolean`, `String` or `UUID` work by default.
Register a serializer for other types, before creating the collection:

```java
public class ColorSerializer extends SQLSerializer<Color> {
    public ColorSerializer() { super(Color.class); }

    @Override public String serialize(Color value) { return String.valueOf(value.getRGB()); }
    @Override public Color deserialize(String value) { return new Color(Integer.parseInt(value)); }
}

DatabaseSingleton.getInstance().getSerializeManager().registerSerializer(new ColorSerializer());
```

## Migrations

Existing tables are not changed automatically when you change a class. Generate a migration instead:

```java
DatabaseSingleton.getInstance().generateMigrationFile(Path.of("src/main/java"), "1.0", "1.1");
```

This compares all stored classes with their tables, and writes `Migrationv10v11.java` with the needed SQL
(or returns `null` when nothing changed). **Review it**, then run it once, before creating your collections:

```java
Migrationv10v11.migrate(connection);
```

- New fields are empty (`0`, `false`, `null`) for existing rows.
- A renamed field is seen as a removed and a new field, so **its data is dropped**. Change the SQL to `RENAME COLUMN` to keep it.
- An existing migration file is never overwritten.
- Pass your own template as 4th argument to fit your project: `%1$s` class name, `%2$s` from, `%3$s` to, `%4$s` SQL.

To only inspect the differences of 1 class, use `getMigrationManager()` with `getToAdd`, `getToRemove` or `getToRetype`.

## Releasing

Raise the `<version>` in `pom.xml`, commit, push, and run:

```bash
./deploy.sh            # test, build, sign and publish to Maven Central
./deploy.sh --dry-run  # the same, without publishing
```

A published version can never be changed or removed.
