# Sweet Corner PostgreSQL database

Sweet_Corner.sql contains the PostgreSQL schema and data. It includes the schema,
constraints, triggers, sequences and all records, including employee passwords,
phone numbers and salaries. Keep this repository private and share access only
with authorized collaborators.

## Restore locally

1. Install PostgreSQL 18.
2. Create an empty database named Sweet_Corner in pgAdmin.
3. From the project root, run

   ```powershell
   psql -h localhost -U postgres -d Sweet_Corner -v ON_ERROR_STOP=1 -f database/Sweet_Corner.sql
   ```

   Enter your local PostgreSQL password when prompted. Use a fresh database to
   avoid duplicate objects.
4. In IntelliJ, set the environment variable DB_PASSWORD in the JavaFX run
   configuration to your local PostgreSQL password. The application connects
   to localhost:5432/Sweet_Corner as postgres.

The data is written as individual INSERT statements for review. The SQL was
restored in PostgreSQL 18 and its rows and sequence values were compared with
the original export. Do not run the migrations after restoring this file.
