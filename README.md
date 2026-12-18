# Sweet Corner

A JavaFX desktop application for managing a bakery's orders, products, recipes, raw materials, purchases, customers, and employees.

## Project structure

```text
DB-Proj/
├── src/main/java/          Java source and controllers
├── src/main/resources/     FXML, CSS, images, reports, and migrations
├── database/               PostgreSQL schema and seed data
├── setup/                  Database initialization script
├── pom.xml                 Maven configuration
├── mvnw / mvnw.cmd         Maven Wrapper
├── run.ps1                 Windows launcher
└── README.md               Detailed setup instructions

Diagrams/
├── Crow’s Foot Notationfinalversion.drawio
├── DB_UML finalversion.drawio
└── sweet_corner_mappingfinalwithedit.drawio
```

## Requirements

- JDK 21
- PostgreSQL 18, running on localhost:5432
- Internet access for the first Maven dependency download

## Run on Windows

Open PowerShell in `DB-Proj` and initialize the database.

```powershell
.\setup\Initialize-Database.ps1
.\run.ps1
```

Enter the local PostgreSQL password when prompted. The initialization script
stops if `Sweet_Corner` already exists. See `DB-Proj/README.md` for manual
setup and macOS/Linux instructions.

## Database and diagrams

`DB-Proj/database/Sweet_Corner.sql` contains the final schema and data.
The editable draw.io diagrams are in `Diagrams`.

## Backup archives

The two ZIP files are optional backups of the same submission. To use them, extract both into the same folder. The individual project files are available above for browsing and downloading.
