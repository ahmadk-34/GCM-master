# GCM (Global City Map) — group setup

Use this after you unzip the project folder (and the database dump file, if included).

**Course / lecturer acceptance:** requirement-to-demo mapping is in **[LECTURER_CHECKLIST.md](LECTURER_CHECKLIST.md)** (includes search modes, city+first map, price deny, NFR notes).

## Teammates — simple checklist (do in this order)

1. **Install** JDK 21+ (21 recommended), Maven, and MySQL 8+. Make sure the MySQL **service is running**.
2. **Unzip** the project. Put **`gcm_full_dump.sql`** in the same folder as `README.md` (or know where it is).
3. **Import the database** as root (see **Windows** or **macOS** below).
4. **Create the app database user** — run the SQL in **section 1** (`gcm_user` / `StrongPass123!`) if the dump did not already create it.
5. Before starting the server, if you already imported full data: set `GCM_SKIP_EUROPEAN_SEED=true` (see platform examples below).
6. **Build and run** — use **`scripts/`** helpers or the manual commands in **section 4** and **`RUN.txt`**.

The project builds **native JavaFX libraries for the OS where you run `mvn package`** (Mac Apple Silicon → `mac-aarch64`, Windows → `win`). Teammates on another OS must run `mvn package` (or `scripts/build`) on their own machine — do not copy only `target/jfx` from a different platform.

### Windows (Command Prompt)

```bat
cd C:\path\to\GCM-master
mysql -u root -p < gcm_full_dump.sql
set GCM_SKIP_EUROPEAN_SEED=true
scripts\build.bat
scripts\run-server.bat
```

Second window: `scripts\run-client.bat`

### macOS (Terminal)

```bash
cd ~/Desktop/GCM-master
# Start MySQL (Oracle installer example; or use MySQL Workbench / brew services):
# sudo /usr/local/mysql/support-files/mysql.server start

chmod +x scripts/*.sh
./scripts/setup-db-macos.sh    # imports gcm_full_dump.sql + creates gcm_user
export GCM_SKIP_EUROPEAN_SEED=true
./scripts/build.sh
./scripts/run-server.sh        # terminal 1
./scripts/run-client.sh        # terminal 2
```

If `mysql` is not on your PATH, the scripts look under `/usr/local/mysql*/bin` and Homebrew.

The sections below spell out the same things with options and troubleshooting.

## What you need installed

- **JDK 21**
- **Maven**
- **MySQL 8** (Server running locally, or adjust host/port via env vars)

---

## 1. MySQL user (required once per machine)

The app expects a MySQL user that can use the `gcm` database. Defaults match the code (`server/JPAUtil.java`): user **`gcm_user`**, password **`StrongPass123!`**, database **`gcm`**.

Connect as **root** (or another admin) and run:

```sql
CREATE DATABASE IF NOT EXISTS gcm CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'gcm_user'@'localhost' IDENTIFIED BY 'StrongPass123!';
GRANT ALL PRIVILEGES ON gcm.* TO 'gcm_user'@'localhost';
FLUSH PRIVILEGES;
```

If you prefer your own password (or user), set environment variables **before** starting the server (Windows **cmd** example):

```bat
set GCM_DB_USER=your_user
set GCM_DB_PASS=your_password
set GCM_DB_NAME=gcm
set GCM_DB_HOST=localhost
set GCM_DB_PORT=3306
```

---

## 2. Import the full database (same data as your teammate)

You should receive a file such as **`gcm_full_dump.sql`** (or similar). That file is a **logical backup** of the whole `gcm` schema **and data** (cities, maps, tours, test users, etc.).

**Option A — dump includes `CREATE DATABASE` (recommended export from sender)**  
From a command prompt, in the folder that contains the `.sql` file:

```bat
mysql -u root -p < gcm_full_dump.sql
```

Then ensure `gcm_user` still has privileges on `gcm` (run the `GRANT` from section 1 if this is a fresh MySQL install).

**Option B — only table/data dump into existing `gcm` DB**  
After `CREATE DATABASE gcm` and creating `gcm_user`:

```bat
mysql -u root -p gcm < gcm_full_dump.sql
```

**After a successful import:** you can skip empty-DB seeding. If the server tries to bootstrap European cities and you already have data, set this **before** starting the server:

```bat
set GCM_SKIP_EUROPEAN_SEED=true
```

---

## 3. Optional: empty database only (no shared dump)

If you **do not** import a dump: create `gcm` from **`gcm_schema.sql`** and the DB user (section 1), then start the server once so Hibernate can align the schema, or run your normal seed flow. You will **not** have the same data as someone who imported the dump.

---

## 4. Build and run

Use **two** terminals. Fix the path to wherever you unzipped the project.

**Cross-platform scripts** (recommended): `scripts/build.sh` / `scripts/run-server.sh` / `scripts/run-client.sh` on macOS and Linux; `scripts\build.bat` etc. on Windows.

### Terminal 1 — build and server

**Windows:**

```bat
cd "C:\path\to\GCM-master"
mvn clean package -DskipTests
java -jar target\GCM-1.0-SNAPSHOT-server.jar
```

**macOS / Linux:**

```bash
cd "/path/to/GCM-master"
./scripts/build.sh
./scripts/run-server.sh
```

Optional port: pass `6000` after the script, or `java -jar target/GCM-1.0-SNAPSHOT-server.jar 6000`.

### Terminal 2 — client

**Windows:**

```bat
java --module-path target\jfx --add-modules javafx.controls,javafx.fxml -jar target\GCM-1.0-SNAPSHOT-client.jar
```

**macOS / Linux:**

```bash
./scripts/run-client.sh
```

Optional remote server: `...client.jar 192.168.x.x 5555` or `./scripts/run-client.sh 192.168.x.x 5555`.

More detail is in **`RUN.txt`**.

---

## 5. Security note

The SQL dump can contain **personal or test credentials** (e.g. user table contents). Share it only inside your group. For coursework, treat it like any other artefact with sensitive test data.

---

## Zip checklist (person sharing the project)

1. Zip the **project source** (this repo folder). You do **not** have to include `target\` — teammates run `mvn clean package`.
2. Add **`gcm_full_dump.sql`** next to the zip or inside the zip so everyone imports the same DB.
3. Tell them: MySQL → import dump → create `gcm_user` if needed → set `GCM_SKIP_EUROPEAN_SEED=true` if data is already there → build → run server → run client.

---

## How to produce `gcm_full_dump.sql` (machine that already has the real data)

On the computer where MySQL has your working `gcm` database:

1. Open **cmd** or PowerShell.
2. Run **`mysqldump`** (same install as your MySQL server — often under `C:\Program Files\MySQL\MySQL Server 8.x\bin\` or XAMPP’s `mysql\bin\`).

**Recommended one-liner** (includes database creation line, data, routines, triggers; good for sharing):

```bat
mysqldump -u root -p --single-transaction --routines --triggers --databases gcm --result-file=gcm_full_dump.sql
```

- You will be prompted for the **MySQL root** password (not `gcm_user`).
- Move **`gcm_full_dump.sql`** into the folder you zip, or send it alongside the zip.

**Restore sanity check:** on another machine, after MySQL is installed: `mysql -u root -p < gcm_full_dump.sql`, then ensure **`gcm_user`** exists and has **`ALL PRIVILEGES` on `gcm.*`** (section 1), then start the GCM server.

**Note:** `mysqldump` does **not** export MySQL login accounts like `gcm_user` by default; that is why the README tells everyone to create `gcm_user` (or use env vars). The dump **does** export all **tables and rows** in `gcm`.
