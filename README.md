# GCM (Global City Map) — group setup

Use this after you unzip the project folder (and the database dump file, if included).

**Course / lecturer acceptance:** requirement-to-demo mapping is in **[LECTURER_CHECKLIST.md](LECTURER_CHECKLIST.md)** (includes search modes, city+first map, price deny, NFR notes).

## Teammates — simple checklist (do in this order)

1. **Install** JDK 21, Maven, and MySQL 8. Make sure the MySQL **service is running**.
2. **Unzip** the project. Put **`gcm_full_dump.sql`** in the same folder as `README.md` (or know where it is).
3. Open **Command Prompt**, go to that folder, e.g. `cd /d "C:\path\to\GCM-master"`.
4. **Import the database** as root (if `mysql` is not recognized, use the full path to `mysql.exe`, usually under `C:\Program Files\MySQL\MySQL Server 8.0\bin\`):

   ```bat
   mysql -u root -p < gcm_full_dump.sql
   ```

5. **Create the app database user** — connect to MySQL as root (Workbench or `mysql -u root -p`) and run the SQL in **section 1** below (`gcm_user` / `StrongPass123!`).

6. Before starting the server, if you already imported full data: `set GCM_SKIP_EUROPEAN_SEED=true`

7. **Build and run:** `mvn clean package -DskipTests`, then start the **server** JAR in one window and the **client** JAR in another — same commands as **section 4** below (and `RUN.txt`).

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

Use **two** terminals. Fix the `cd` path to wherever you unzipped the project.

### Terminal 1 — build and server

```bat
cd "C:\path\to\GCM-master"
mvn clean package -DskipTests
java -jar target\GCM-1.0-SNAPSHOT-server.jar
```

Optional port: `java -jar target\GCM-1.0-SNAPSHOT-server.jar 6000`

### Terminal 2 — client

```bat
cd "C:\path\to\GCM-master"
java --module-path target\jfx --add-modules javafx.controls,javafx.fxml -jar target\GCM-1.0-SNAPSHOT-client.jar
```

Optional remote server: `...client.jar 192.168.x.x 5555` (use the host and port where the server listens).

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
