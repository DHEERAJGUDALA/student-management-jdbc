# Student Management System with JDBC (Complete Guide)

This guide covers every concept, design decision, and production principle used to build this Project .

---

## Architecture Overview

```
App.main() (entry point + wiring)
    └→ StudentService (business logic + validation)
        └→ StudentDaoImpl (SQL execution via JDBC)
            └→ HikariCP Connection Pool
                └→ PostgreSQL Database
```

```
com.studentdb/
├── config/
│   └── DatabaseConfig.java        ← Connection pool (HikariCP)
├── model/
│   └── Student.java               ← Entity
├── dao/
│   ├── StudentDao.java            ← Interface (contract)
│   └── StudentDaoImpl.java        ← JDBC implementation
├── exception/
│   ├── DatabaseException.java     ← Base exception
│   ├── EntityNotFoundException.java
│   └── DuplicateEntityException.java
├── service/
│   └── StudentService.java        ← Business logic + validation
└── App.java                       ← Entry point + wiring
```

---

## Step 1: Maven Project Setup

### What is Maven?
Maven solves three problems:
1. **Dependency management** — declare what you need, Maven downloads it (and everything it needs)
2. **Standardized project structure** — every Java developer knows where `src/main/java` and `src/test/java` are
3. **Reproducible builds** — run `mvn package` on any machine, get the same result (critical for CI/CD)

### Maven command to generate project:
```
mvn archetype:generate -DgroupId=com.studentdb -DartifactId=student-management-jdbc -DarchetypeArtifactId=maven-archetype-quickstart -DarchetypeVersion=1.4 -DinteractiveMode=false
```

| Flag | Meaning |
|------|---------|
| `-DgroupId=com.studentdb` | Your package namespace (reverse domain convention) |
| `-DartifactId=student-management-jdbc` | Project folder name |
| `-DarchetypeArtifactId=maven-archetype-quickstart` | Template: basic Java project |
| `-DarchetypeVersion=1.4` | Template version |
| `-DinteractiveMode=false` | Don't prompt, just create |

### Standard Maven Directory Layout:
```
student-management-jdbc/
├── pom.xml                          ← project config + dependencies
├── src/
│   ├── main/
│   │   ├── java/                    ← production code
│   │   │   └── com/studentdb/
│   │   └── resources/               ← config files (db.properties, etc.)
│   └── test/
│       └── java/                    ← test code
```

**Production principle**: Code and config are separated. Connection strings, pool sizes, credentials go in `resources/`, never hardcoded in Java files. This is the **Externalized Configuration** pattern.

### pom.xml — Key Sections:

| Section | Purpose |
|---------|---------|
| `groupId` | Your organization identifier |
| `artifactId` | Project name, becomes JAR filename |
| `version` | `SNAPSHOT` = in development, `1.0.0` = released |
| `properties` | Variables: Java version, encoding, dependency versions |
| `dependencies` | Libraries Maven downloads automatically |

### Dependencies used:

| Dependency | Purpose | Why this version |
|-----------|---------|-----------------|
| PostgreSQL `42.7.4` | JDBC driver for PostgreSQL | Latest stable, supports PostgreSQL 12-17 |
| HikariCP `6.2.1` | Connection pooling | Fastest pool in Java, Spring Boot's default |
| SLF4J Simple `2.0.16` | Logging (HikariCP requires it) | Matches SLF4J API version in HikariCP 6.x |

### Properties settings:
```xml
<maven.compiler.source>21</maven.compiler.source>  <!-- Java language version -->
<maven.compiler.target>21</maven.compiler.target>  <!-- Bytecode target version -->
```
These should almost always match. source=21 + target=11 means "write modern Java but run on older JVMs" — rare and causes subtle bugs.

---

## Step 2: Database Setup

### SQL to create database and table:
```sql
CREATE DATABASE student_management;
\c student_management

CREATE TABLE students (
    id          SERIAL PRIMARY KEY,
    first_name  VARCHAR(50) NOT NULL,
    last_name   VARCHAR(50) NOT NULL,
    email       VARCHAR(100) NOT NULL UNIQUE,
    age         INTEGER NOT NULL CHECK (age >= 16 AND age <= 100),
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### Why this table design (production thinking):
- **`SERIAL PRIMARY KEY`** — auto-incrementing ID. Database owns identity generation, not the application. Avoids race conditions.
- **`NOT NULL`** — data integrity at database level. If a bug skips validation, DB catches it. **Defense in depth.**
- **`UNIQUE` on email** — prevents duplicates. Enforced at DB, not just app code.
- **`CHECK` constraint on age** — business rule enforced at DB layer.
- **`created_at` / `updated_at`** — audit columns. In production, always know when records were created/modified. Non-negotiable.

### Credentials file: `src/main/resources/database.properties`
```properties
db.url=jdbc:postgresql://localhost:5432/student_management
db.username=postgres
db.password=YOUR_PASSWORD
```

**NEVER commit credentials to git.** Add `*.properties` to `.gitignore`.

### JDBC URL breakdown:
```
jdbc:postgresql://localhost:5432/student_management
│    │            │         │    │
│    │            │         │    └── database name
│    │            │         └── port
│    │            └── host
│    └── which driver
└── protocol (Java Database Connectivity)
```

---

## Step 3: Raw JDBC Connection (Understanding the Foundation)

### The JDBC Flow:
```
DriverManager  →  Connection  →  PreparedStatement  →  ResultSet
   (factory)      (TCP link)      (SQL query)          (rows)
```

Like making a phone call:
1. **DriverManager** — phone company (picks right driver)
2. **Connection** — active phone call (open TCP connection)
3. **PreparedStatement** — what you say (SQL query)
4. **ResultSet** — what you hear back (returned data)

### Key concepts:
- **`getResourceAsStream`** — reads files from `src/main/resources`. Maven puts them on classpath automatically.
- **`try-with-resources`** — automatically calls `.close()` when block ends, even on exceptions. Without this, you leak connections and crash your database.
- **`PreparedStatement` not `Statement`** — ALWAYS. `Statement` is vulnerable to SQL injection. `PreparedStatement` separates SQL from data. Non-negotiable rule.
- **`ResultSet`** — cursor pointing to rows. `rs.next()` moves to next row. `rs.getInt("column")` reads by column name.

---

## Step 4: HikariCP Connection Pool

### Why pooling exists:
Without pooling, every `DriverManager.getConnection()`:
1. Opens new TCP connection (3-way handshake)
2. PostgreSQL spawns new process
3. Authenticates credentials
4. You run one query
5. Connection closes, all work thrown away

100 requests/second = 100 TCP handshakes/second. Each ~5-10ms. **500ms-1000ms wasted per second.**

### Analogy:
- **Without pooling** — buy a new car every trip, scrap it on arrival
- **With pooling** — garage with 10 cars. Grab one, drive, return it.

### DatabaseConfig.java design:

**Static initializer block** — runs exactly once when JVM first loads the class. Pool created once, shared across entire application. This is the **Singleton pattern**.

**`DataSource` vs `DriverManager`** — `DataSource` is the production interface. By returning `DataSource` (not `HikariDataSource`), we code to an **interface, not implementation**.

### Pool configuration explained:

| Setting | Value | Why |
|---------|-------|-----|
| `maxPoolSize` | 10 | Formula: `cores * 2 + spindles`. For 4-core SSD: `4*2+0=8`. 10 is safe default. More is NOT better — causes DB contention |
| `minimumIdle` | 5 | Keep 5 connections alive even when idle |
| `connectionTimeout` | 30000ms | How long to wait for a connection from pool |
| `idleTimeout` | 600000ms (10min) | How long idle connection lives before removal |
| `maxLifetime` | 1800000ms (30min) | Max total connection lifespan. Prevents stale connections. Set LOWER than PostgreSQL's `wait_timeout` |
| `poolName` | "StudentDB-Pool" | Identifies pool in logs |

### Key behavior difference with `try-with-resources`:
- **Raw JDBC**: `conn.close()` kills the TCP connection permanently
- **HikariCP**: `conn.close()` returns connection to pool, still alive for reuse
- Same code pattern, completely different behavior — this is **polymorphism** in action.

---

## Step 5: Student Entity Class

### Entity = Java class representing a database table row.

```
students table              →    Student.java
─────────────                    ──────────────
id (SERIAL)                 →    Long id
first_name (VARCHAR)        →    String firstName
last_name (VARCHAR)         →    String lastName
email (VARCHAR)             →    String email
age (INTEGER)               →    int age
created_at (TIMESTAMP)      →    LocalDateTime createdAt
updated_at (TIMESTAMP)      →    LocalDateTime updatedAt
```

### Design decisions:

**`Long` not `long` for id:**
- `long` (primitive) defaults to `0`. New unsaved student should have `null` id ("database hasn't assigned ID yet").
- `Long` (wrapper) can be `null`. `id == null` = new record, `id != null` = exists in DB.

**`LocalDateTime` not `Date`:**
- `java.util.Date` is from 1996. Mutable, poorly designed, timezone issues.
- `LocalDateTime` is Java 8+. Immutable, thread-safe.
- **Production rule**: Never use `java.util.Date` or `java.sql.Date` in new code.

**`camelCase` in Java, `snake_case` in SQL:**
- Java convention: `firstName`, SQL convention: `first_name`
- Mapped manually in DAO. Spring JPA/Hibernate does this automatically later.

**Two constructors:**
- No-args — needed for row mapping and frameworks (Hibernate, Jackson)
- 4-arg — for creating new students (no id, no timestamps)

**`toString()`:**
- Without it: `Student@3a4b5c6d` (useless memory address)
- With it: `Student{id=1, firstName='John', ...}` (useful for debugging)

**Boilerplate problem:**
- This is why Lombok (`@Data`) and Java Records exist
- Records are immutable — doesn't work for entities needing setters for row mapping
- For now, write manually to understand what's generated

---

## Step 6: Custom Exceptions

### The problem with SQLException:
- **Checked exception** — forced try-catch everywhere, clutters code
- **Too generic** — "connection failed" and "duplicate email" are both SQLException
- **Leaks implementation** — service layer knowing about SQLException means it knows you're using JDBC

### Exception hierarchy:
```
DatabaseException (base — wraps all SQLExceptions)  [extends RuntimeException]
├── EntityNotFoundException      ("Student with id 42 not found")
├── DuplicateEntityException     ("Email already exists")
└── (DataAccessException)        ("Generic database failure")
```

### Why Unchecked (RuntimeException)?
- **Checked** (`extends Exception`) — compiler forces catch/declare
- **Unchecked** (`extends RuntimeException`) — optional catching
- Production standard: Application exceptions should be unchecked. Spring does this. If database is down, there's nothing code can do. Forcing `throws` on every method adds noise.

### Restaurant analogy:
```
Kitchen         = Database (PostgreSQL)
Waiter          = DAO layer
Customer        = Service layer
Kitchen fire    = SQLException (raw, technical)
"Can't serve"   = DatabaseException (clean, meaningful)
"Unavailable"   = EntityNotFoundException
"Already ordered"= DuplicateEntityException
```

### Translation happens in the DAO:
```java
catch (SQLException e) {
    if ("23505".equals(e.getSQLState())) {
        // TRANSLATE: SQL language → Business language
        throw new DuplicateEntityException("Student with email ... already exists", e);
    }
    throw new DatabaseException("Failed to save student", e);
}
```

Service layer never sees SQLException. Only business-meaningful exceptions.

This is the **Dependency Inversion Principle** — high-level modules (service) don't depend on low-level details (SQL errors).

---

## Step 7: DAO Layer (Data Access Object)

### Why interface + implementation?
- `StudentDao` (interface) — defines WHAT operations exist
- `StudentDaoImpl` (implementation) — defines HOW using JDBC

Benefits:
- Swap JDBC for MongoDB without changing service layer
- Create `FakeStudentDao` for unit testing — no real database needed
- Spring's `@Repository` pattern is built on this concept

### Why `Optional<T>` for find methods?
When searching by ID, two outcomes:
- Found → return the student
- Not found → return what?

Bad approaches:
- Return `null` → caller forgets to check, gets NullPointerException (#1 Java bug)
- Throw exception → "not found" isn't really an error, it's a valid outcome

Good approach: `Optional<Student>` forces caller to handle both cases explicitly.

### DAO Design Patterns:

**Constructor Injection:**
```java
private final DataSource dataSource;
public StudentDaoImpl(DataSource dataSource) {
    this.dataSource = dataSource;
}
```
DAO receives dependency from outside. This IS dependency injection. `final` = can never be reassigned. **Immutability = safer code.**

**Centralized Row Mapper:**
```java
private Student mapRowToStudent(ResultSet rs) throws SQLException
```
Every query returning students uses this one method. Add a column later → update ONE method, not five. This is **DRY** (Don't Repeat Yourself). Spring's `RowMapper<T>` is this concept.

**`Statement.RETURN_GENERATED_KEYS`:**
Tells database to return auto-generated ID after INSERT. Without this, you'd need a separate SELECT.

**`?` Placeholders (Parameterized Queries):**
```java
"VALUES (?, ?, ?, ?)"
stmt.setString(1, student.getFirstName());
```
SQL structure and data sent separately. Prevents SQL injection. Data can never be interpreted as SQL commands.

**Never do this:**
```java
"VALUES ('" + firstName + "', '" + email + "')"  // SQL INJECTION VULNERABILITY
```

**`SELECT *` is banned:**
- Performance: adding a 5MB blob column means fetching 5MB per row unnecessarily
- Breakage: column rename/removal silently changes behavior
- Clarity: explicit columns tell you exactly what data the method uses

**`if (rs.next())` vs `while (rs.next())`:**
- `findById` uses `if` — expect 0 or 1 row (ID is unique)
- `findAll` uses `while` — expect multiple rows

**`update` returns fresh data:**
UPDATE SQL doesn't return row data. We do `findById` after update to get current state (including DB-set `updated_at` timestamp).

**`deleteById` returns `boolean`:**
- `true` → student existed and was deleted
- `false` → no student with that ID
- DAO reports facts. Service layer decides policy (is deleting non-existent an error?).

**`updated_at = CURRENT_TIMESTAMP` in SQL, not Java:**
Database sets timestamp using DB server's clock. In production with multiple app servers, their clocks might differ. Database is single source of truth.

---

## Step 8: Service Layer

### Why does this layer exist?
Business rules need a home:
- Age must be 16-100
- Email must be valid format
- Deleting non-existent student is an error
- Trim whitespace from names

**Not in DAO** — DAO does SQL only. Switch from JDBC to MongoDB → lose all rules.
**Not in servlet/controller** — web API + CLI would duplicate rules.
**In Service** — enforces rules regardless of how request arrived.

### Architecture rule:

| Layer | Responsibility | Knows about |
|-------|---------------|-------------|
| Servlet/Controller | HTTP handling | Service only |
| Service | Business logic, validation | DAO only |
| DAO | SQL execution | Database only |

Each layer knows ONLY the layer below. Servlet never calls DAO. This is **Layered Architecture**.

### Key patterns:

**Constructor Injection:**
```java
private final StudentDao studentDao;
public StudentService(StudentDao studentDao) { ... }
```
In Spring Boot, this becomes `@Service` + `@Autowired`. We're doing manually what Spring automates.

**Validation at the Boundary (Fail Fast):**
All validation happens at entry point, before any DB work. Don't waste a connection to discover email is null.

**Data Normalization:**
```java
firstName.trim()           // " John " → "John"
email.trim().toLowerCase() // "JOHN@Test.COM" → "john@test.com"
```
Prevents data inconsistency.

**Business Decisions Live Here:**
```java
if (!deleted) {
    throw new EntityNotFoundException("Student with id " + id + " not found");
}
```
DAO returned `boolean` (neutral fact). Service decides policy: "deleting non-existent = error."

**Naming convention: `get` vs `find`:**
- `getStudentById` — must exist, throws if not found
- `findById` (DAO) — might not exist, returns Optional
- This convention is used throughout Spring Data.

---

## Step 9: Wiring (Manual Dependency Injection)

```java
DataSource dataSource = DatabaseConfig.getDataSource();
StudentDao studentDao = new StudentDaoImpl(dataSource);
StudentService studentService = new StudentService(studentDao);
```

These 3 lines are **the entire point of Spring's DI**. What `@Autowired` does automatically:
1. Spring creates `DataSource` (from `application.properties`)
2. Spring creates `StudentDaoImpl`, injects `DataSource`
3. Spring creates `StudentService`, injects `StudentDao`

When you see `@Autowired`, you now know it's just this wiring done for you.

### Full request flow:
```
App.main()
  └→ studentService.createStudent("John", "Doe", "john@example.com", 20)
       └→ validates inputs (service responsibility)
       └→ normalizes data: trim(), toLowerCase()
       └→ studentDao.save(student)
            └→ gets connection from HikariCP pool
            └→ executes INSERT SQL with PreparedStatement
            └→ gets generated ID
            └→ returns connection to pool
            └→ catches SQLException → throws DuplicateEntityException if 23505
       └→ returns Student with ID set
```

Every layer does its job. No layer does more than it should.

---

## Production Principles Covered

1. **Externalized Configuration** — credentials in properties files, not hardcoded
2. **Secrets Management** — never commit passwords to git
3. **Defense in Depth** — validate in Java AND in database constraints
4. **Fail Fast** — validate inputs before doing expensive work
5. **DRY (Don't Repeat Yourself)** — centralized row mapper
6. **Dependency Injection** — classes receive dependencies, don't create them
7. **Code to Interface, Not Implementation** — `DataSource` not `HikariDataSource`, `StudentDao` not `StudentDaoImpl`
8. **Dependency Inversion Principle** — high-level modules don't depend on low-level details
9. **Singleton Pattern** — one connection pool shared across application
10. **Layered Architecture** — each layer has one responsibility
11. **Immutability** — `final` fields can't be reassigned

---
