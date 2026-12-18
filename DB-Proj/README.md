# Sweet Corner

JavaFX / Maven desktop application backed by PostgreSQL. The project source is
in `src/main`. SQL and restore instructions are in `database/`. The editable
draw.io files are in the adjacent `Diagrams/` folder of the submission.

## Requirements

- JDK 21 (make sure `java -version` reports version 21).
- PostgreSQL 18 with the command-line tools `psql` and `createdb` on PATH.
- Internet access for the first Maven Wrapper run to download Maven and dependencies.

## Set up the database

Start PostgreSQL on `localhost:5432`. The application expects the database
`Sweet_Corner` and PostgreSQL user `postgres`.

From the `DB-Proj` directory on Windows, run

```powershell
.\setup\Initialize-Database.ps1
```

Enter your local PostgreSQL password when prompted. The script creates a new
database and restores `database/Sweet_Corner.sql`. It stops if the database
already exists, protecting existing data.

Alternatively, create an empty database named `Sweet_Corner` in pgAdmin and
run the following from the project directory:

```powershell
psql -h localhost -U postgres -d Sweet_Corner -v ON_ERROR_STOP=1 --single-transaction -f database/Sweet_Corner.sql
```

The SQL already contains the final schema and data. Do not run the historical
files in `src/main/resources/database/migrations` after restoring it.

## Run the application

On Windows, from `DB-Proj`, run

```powershell
.\run.ps1
```

Enter the same local PostgreSQL password. The script supplies it to the
application through `DB_PASSWORD` for that process. No password is stored in
the source code.

Alternatively, in IntelliJ open `pom.xml` as a Maven project, select JDK 21,
and set `DB_PASSWORD` to your local PostgreSQL password in the JavaFX run
configuration. Run the Maven goal `javafx:run`.

You can also run the Maven Wrapper directly after setting `DB_PASSWORD` in
your environment

```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd javafx:run
```

On macOS/Linux, use `sh ./mvnw` with the same Maven goals and set
`DB_PASSWORD` in the shell environment before running.

The SQL contains the project's original account data. Keep the submission
restricted to authorized recipients.
