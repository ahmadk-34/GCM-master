# GCM — Complete System Guide (Lecturer Q&A)

> Study guide aligned with **מתווה בדיקה למערכת GCM.pdf** and the codebase.  
> Demo accounts: `USERS.txt` · Run instructions: `RUN.txt` · Quick checklist: `LECTURER_CHECKLIST.md`

---

## What is GCM?

**GCM (Global City Map)** is a **client–server business system** for selling interactive city maps.

- **Client:** JavaFX desktop app (`client/`)
- **Server:** Java TCP server on port **5555** (`server/GCMServer.java`)
- **Database:** MySQL 8 (`gcm` schema)
- **Communication:** Serialized Java objects — `ClientRequest` / `ServerResponse` with `MessageType` enum
- **Framework:** OCSF (Object Client Server Framework) for TCP networking

### Architecture diagram

```
JavaFX Views (client/*View.java)
        ↓
ClientController → GCMClient (extends ocsf.client.AbstractClient)
        ↓ TCP :5555 (default)
GCMServer (extends ocsf.server.AbstractServer)
        ↓ switch(MessageType)
Controllers (server/control/*Controller.java)
        ↓
Repositories (server/*Repository.java)
        ↓ EntityManager per operation
JPA Entities (server/entity/*Entity.java) → MySQL `gcm` DB
```

---

## Project structure

| Folder / file | Purpose |
|---------------|---------|
| `client/` | JavaFX UI — Login, Home, Maps, Purchases, Admin screens |
| `client/ClientController.java` | Sends requests, receives responses, role checks on client |
| `client/Navigator.java` | Screen navigation stack |
| `client/BaseLayout.java` | Top menu bar — **different buttons per role** |
| `server/GCMServer.java` | Main router — `switch` on every `MessageType` |
| `server/control/` | Business logic (Auth, City, Purchase, Version, Report…) |
| `server/*Repository.java` | Database access via JPA/Hibernate |
| `server/entity/` | JPA entities = DB tables |
| `common/` | Shared DTOs + protocol (`City`, `Purchase`, `MessageType`) |
| `ocsf/` | Low-level TCP client/server framework |
| `pom.xml` | Maven build → server JAR + client JAR + JavaFX libs |
| `gcm_schema.sql` | Full DB schema definition |
| `USERS.txt` | Demo login accounts |
| `LECTURER_CHECKLIST.md` | Requirement → code mapping |
| `DEMO_SCRIPT.md` | 5-minute demo walkthrough |

---

## 1. Login & roles (PDF §1 — התחברות)

After login, each role sees a **different menu** (`BaseLayout.java` + `HomeView.java`).

| Role | Login example | What they can do |
|------|---------------|------------------|
| **CUSTOMER** | `customer1` / `1234` | Browse catalog, buy maps, view/download, profile, support |
| **CONTENT_EMPLOYEE** | `editor1` / `1234` | Create/edit cities, maps, POIs, tours; submit versions; service inbox |
| **CONTENT_MANAGER** | `content_mgr` / `1234` | Everything editor can + approve versions, set prices, reports |
| **COMPANY_MANAGER** | `admin` / `1234` | Everything + approve prices, users, dashboard, run maintenance |

### How authorization works

- Server enforces everything in `GCMServer.java` via `requireRole()` and `requireAuth()`
- Client menus are **UX only** — real security is on the server
- Example: only `COMPANY_MANAGER` can call `ADD_USER`, `APPROVE_PRICE`

### Single session policy (PDF §13)

- One user = one active TCP connection (`AuthController.java`)
- If you log in again from another client, the **old session is closed**
- Console shows: `[AUTH] Single-session policy`

---

## 2. Search without login (PDF §2 — חיפוש)

**No login needed** for catalog search. Defined in `MessagePolicies.java`:
- `BROWSE_CATALOG`, `SEARCH`, `REGISTER_CUSTOMER`, `LOGIN`

### Three search modes (`SearchMode.java`)

| Mode | UI label | What it searches |
|------|----------|------------------|
| **CITY** | City / map / tour text only | City name, description, map descriptions, tour text |
| **POI** | Place of interest only | POI name/description on visible maps |
| **BOTH** | City + maps + tours + places | Union of both |

**Where in code:**
- Client: `CatalogBrowseView.java` (before login), `HomeView.java` (customer after login)
- Server: `SearchRepository.java` → `SearchController.java` → `GCMServer` case `SEARCH`

**Demo:** Open client → **Browse Catalog (no login needed)** → change scope → search `museum` or a city name.

### POI on multiple maps

- **`poi_places`** = shared identity of a place in a city (name, description, category, image)
- **`points_of_interest`** = marker on a **specific map** (x, y coordinates)
- Same museum can appear on Map A and Map B as two `points_of_interest` rows linked to one `poi_places` row

---

## 3. Editorial workflow (PDF §3 — עריכת מפה)

### 3.1 Create city with first map

- **UI:** `CreateCityView.java` → **+ New City**
- **Server:** `CityController.createCity()` → `CityRepository.createCity()` — **one DB transaction** creates city + first map
- New city starts as **draft**: `isApproved = false` — customers cannot buy yet

### 3.2 Add map to existing city

- **UI:** City hub (`CityView.java`) → **+ Add Map** → `AddMapView.java`
- Can upload image file or use OSM/external source
- **Message:** `ADD_MAP`

### 3.3–3.4 Add / edit / delete POI

- **UI:** `MapEditorView.java`
- POIs placed on map with x/y coordinates
- **Messages:** `ADD_POI`, `UPDATE_POI`, `DELETE_POI`

### 3.5–3.6 Tours with POIs on route

- **UI:** `AddTourView.java`, `EditTourView.java`
- Tour = ordered list of POI stops (`tour_stops` table)
- Each stop has order + duration in minutes

### Managers can also edit maps

Content employees, content managers, and company managers all have editorial access (server role check includes all three).

---

## 4. Version workflow (PDF §4 — פרסום גרסה)

### Flow

1. **Editor** finishes city content → clicks **Submit Version** on city hub
2. Creates `city_versions` row with status **PENDING**
3. **Notifications** sent to all Content Managers + Company Managers (`PENDING_VERSION_APPROVAL`)
4. **Manager** opens Version Approval → reviews diff → **Approve** or **Reject**
5. On **approve:**
   - City `version` number increases
   - `isApproved = true` → city appears in customer catalog
   - **All customers who purchased that city** get `NEW_VERSION` notification
6. On **reject:** status `REJECTED` with reason; editor must fix and resubmit

**Key classes:** `VersionController.java`, `CityVersionRepository.java`, `VersionApprovalView.java`, `VersionReviewView.java`

**Q: Can customers buy before approval?**  
**A:** No. `PurchaseRepository` checks `city.isApproved`. Unapproved cities are drafts.

**Q: What happens to existing purchasers when a new version is published?**  
**A:** They **keep access**. Purchase stores `versionAtPurchase`. They get a **notification** about the update, not loss of access.

---

## 5. Customer registration (PDF §5 — רישום)

- **UI:** `RegistrationView.java` (from login screen)
- **Server:** `AuthController.registerCustomer()` → `CustomerRepository.registerCustomer()`
- Creates **two rows:** `users` + `customers` (1:1 link)
- **Payment terms required** (e.g. “credit card”, “invoice”)
- Email + phone validated (`InputValidation.java` — valid email format, phone exactly 10 digits)
- Admin can also register customers via **Users** screen (`UserManagementView.java`) — also creates `customers` row automatically

---

## 6. One-time purchase + download (PDF §6 — רכישה חד-פעמית)

### Purchase

- **UI:** `PurchaseView.java`
- Customer buys city once → row in `purchases` with `purchase_type = ONE_TIME`
- Price from `cities.one_time_price` (must be price-approved first)

### Download rules

- **One-time:** limited downloads per map via `one_time_map_downloads` table
  - One **archive** download + one **visit list** download **per map**
- **Subscription:** unlimited downloads during active period

### View map

- `MapViewerView.java` — view raster map image
- Server tracks views in daily statistics

### 10% discount

- If customer had an **expired subscription** for that city, one-time purchase gets **10% off**
- Logic in `PurchaseRepository.hadExpiredSubscription()`

---

## 7. Subscription (PDF §6 continued — מנוי)

- Customer buys subscription for 1–6 months
- Price = `subscription_price × months`
- `expiry_date` set on purchase
- While `active = true` and not expired → full map access

### Renew

- **UI:** `MyPurchasesView.java` → **Renew**
- Gets **10% discount** on renewal
- Old subscription deactivated, new one created

### Cancel

- Sets `cancelled = true`
- Access continues until `expiry_date` (no auto-renewal)

---

## 8. Customer profile & history (PDF §7 — כרטיס לקוח)

### Customer (7.1)

- **UI:** `ProfileView.java`
- View/edit: name, email, phone, payment terms
- Change password (shows error if current password wrong)
- **Purchase history table** — all past purchases

### Manager (7.2)

- **UI:** `UserManagementView.java` (Company Manager only)
- Select customer → **View purchase history**
- Server: `GET_PURCHASE_HISTORY` with role check — customers see only their own

---

## 9. Expiry notifications (PDF §8 — התראות)

**Automatic daily job** in `ServerMain.java`:
- Runs first after 1 minute, then every 24 hours
- `DailyMaintenanceTasks.run()`:
  1. Find subscriptions expiring in **3 days** → send `EXPIRY_REMINDER` notification (mentions 10% renewal discount)
  2. Deactivate subscriptions past expiry date

**Manual demo:** Company Manager → Home → **Run maintenance now** (`RUN_DAILY_MAINTENANCE`)

Notifications appear in `TopNotificationBanner.java` at top of screen.

---

## 10. Pricing workflow (PDF §9 — מחירים)

### Two-step approval (Content Manager → Company Manager)

1. **Content Manager** sets pending prices in `SetPricesView.java`
   - Sets `pending_one_time_price`, `pending_subscription_price`
   - `price_approved = false`
   - Notifies Company Managers: `PENDING_PRICE_APPROVAL`

2. **Company Manager** approves or denies on Home dashboard or `SetPricesView`
   - **Approve:** pending prices copied to live prices, `price_approved = true`
   - Notifies active purchasers: `PRICE_CHANGE`
   - **Deny:** pending cleared, live prices unchanged

**Company Manager can also** directly change one-time price via `UPDATE_CITY_PRICE` (bypasses pending workflow).

**Customers cannot purchase** until prices are approved (`price_approved = true`).

---

## 11. Customer service (PDF §10 — פניות)

### Three layers

1. **Help chat (bot)** — floating chat on customer home (`SupportChatWidget`, `ChatOverlayManager`)
   - `BOT_CHAT` message
   - Tries knowledge base first (`SupportKnowledge.java`)
   - Then keyword bot (`CustomerSupportBot.java`)

2. **Support form** — `CustomerServiceView.java`
   - Customer submits question → may get instant bot answer OR ticket goes **OPEN** for staff

3. **Service Inbox** — `ServiceInboxView.java` (editors + managers)
   - Staff see OPEN requests → write human reply → status **CLOSED**

**Session-bound:** server uses logged-in user ID from TCP session, not trusting client-sent userId.

---

## 12. Reports (PDF §11 — דוחות)

**Who:** Content Manager + Company Manager only  
**UI:** `DashboardView.java`, `CityReportView.java`

### What is tracked (`daily_statistics` table, per city per day)

- Purchases (one-time)
- Subscriptions
- Renewals
- Map views
- Downloads

### Report types

1. **All cities** over a date range
2. **Single city** over a date range
3. Shows: map count, purchase counts, one-time purchases, downloads, subscriptions, renewals, revenue

**Server:** `StatisticsRepository.getActivityReport()` via `ReportController` and `ManagedReports`.

---

## 13. Non-functional requirements (PDF §12–18)

### Client-server, separate computers, JAR, GUI (§12)

- Two JARs: `GCM-1.0-SNAPSHOT-server.jar` + `client.jar`
- JavaFX modules in `target/jfx/`
- Can run server + DB on PC A, client on PC B: `client.jar 192.168.x.x 5555`
- Documented in `RUN.txt`

### Multiple concurrent users (§13)

- OCSF: **one thread per connected client** (`ConnectionToClient`)
- `AbstractServer.receiveMessageFromClient()` is **not globally synchronized** — parallel handling
- Each DB operation uses its own `EntityManager` (short transactions)

### Single session — same user, two places (§13)

- **Not allowed** — second login kicks first (`AuthController`)

### Test data in database (§14)

- `gcm_full_dump.sql` / seeded users in `USERS.txt`
- European cities bootstrap (skippable with `GCM_SKIP_EUROPEAN_SEED=true`)

### System runs until end of semester (§15)

- Server stays alive with scheduled tasks
- Client auto-refreshes every **75 seconds** (`ClientController.startSessionRefresh()`)

### Generic / Web-ready (§16)

- Business logic separated: Controllers + Repositories
- `GcmConnectionSettings.java` documents Stage A (TCP/LAN) and Stage B (future HTTP API)
- Today: thick JavaFX client; architecture allows future web client

### Software reuse (§17)

- OCSF for networking, Hibernate/JPA for ORM, Maven for build, JavaFX for GUI

### UX (§18)

- Window title shows role + username
- Errors via `Toast`, status labels, dedicated error labels
- Success/failure feedback on major actions

---

## Database — main tables

```
users ──(1:1)── customers ──(1:N)── purchases ──(N:1)── cities
                                              │
cities ──(1:N)── maps ──(1:N)── points_of_interest
   │                              ↑ may link to poi_places
   ├──(1:N)── poi_places
   ├──(1:N)── tours ──(1:N)── tour_stops ──→ points_of_interest
   ├──(1:N)── city_versions
   └──(1:N)── daily_statistics

users ──(1:N)── notifications
customers ──(1:N)── customer_requests
categories ── used by POIs
```

| Table | Meaning |
|-------|---------|
| `users` | Login account (all roles) |
| `customers` | Customer-specific data (payment terms, registration date) |
| `cities` | City product with prices, version, approval flags |
| `maps` | Raster map images belonging to a city |
| `poi_places` | Shared POI identity for a city |
| `points_of_interest` | POI marker on one map (x, y) |
| `purchases` | One-time or subscription purchase records |
| `city_versions` | Version approval workflow (PENDING/APPROVED/REJECTED) |
| `notifications` | In-app alerts |
| `customer_requests` | Support tickets |
| `daily_statistics` | Report counters |

---

## How a request travels

1. User clicks button in JavaFX view
2. View calls `ClientController.send(...)` → builds `ClientRequest`
3. `GCMClient` serializes object over TCP
4. `GCMServer.handleMessageFromClient()` deserializes, checks auth/role
5. Calls appropriate **Controller** → **Repository** → MySQL
6. Returns `ServerResponse` back to client
7. `ClientController.handleServerMessage()` runs on JavaFX thread, notifies the correct view listener

---

## 5-minute demo script

| Step | Who | What to show |
|------|-----|--------------|
| 1 | Nobody | Catalog without login → 3 search modes |
| 2 | `customer1` | Purchase → view map → download → My Purchases → Support |
| 3 | `editor1` | Create/edit city → POI → tour → Submit Version |
| 4 | `content_mgr` | Approve version → Set Prices |
| 5 | `admin` | Approve/Deny prices → Users → Reports → Service Inbox |
| 6 | Technical | Mention port 5555, single session, two JARs |

Full steps: `DEMO_SCRIPT.md`

---

## Common lecturer questions — quick answers

**Q: Why client AND server?**  
A: Separation of concerns — UI on client, business rules + DB on server; multiple clients can connect; prepares for web client later.

**Q: Why OCSF?**  
A: Handles TCP connections, threading, serialization so we focus on GCM logic.

**Q: Why Hibernate?**  
A: Maps Java objects to SQL tables; avoids writing raw SQL for every operation.

**Q: What is `MessageType`?**  
A: Enum naming every operation (LOGIN, PURCHASE_ONE_TIME, etc.) — the protocol vocabulary.

**Q: Where is security enforced?**  
A: Server-side in `GCMServer.java` — `requireRole()`, session user ID from `AuthController`.

**Q: What is public without login?**  
A: Catalog browse, search, register, login only (`MessagePolicies.java`).

**Q: Difference between `users` and `customers`?**  
A: `users` = login for everyone; `customers` = extra profile row only for CUSTOMER role (purchases link to `customers.id`).

**Q: Why two price fields (pending vs live)?**  
A: Content Manager proposes, Company Manager approves — audit/control workflow.

**Q: How do notifications work?**  
A: Rows in `notifications` table; UI groups them in `TopNotificationBanner`; dismissed via `MARK_NOTIFICATIONS_READ`.

**Q: Password storage?**  
A: Plain text in demo DB (course limitation — in production would use hashing).

---

## Test accounts (`USERS.txt`)

| User | Password | Role |
|------|----------|------|
| `admin` | `1234` | Company Manager |
| `content_mgr` | `1234` | Content Manager |
| `editor1` | `1234` | Content Employee |
| `customer1` | `1234` | Customer |
| `dania` | `1234` | Customer |

---

## Files to know for oral exam

| Topic | File |
|-------|------|
| Server entry | `server/ServerMain.java` |
| Request routing | `server/GCMServer.java` |
| Login / sessions | `server/control/AuthController.java` |
| Purchases | `server/PurchaseRepository.java`, `server/control/PurchaseController.java` |
| Versions | `server/control/VersionController.java` |
| Search | `server/SearchRepository.java`, `common/SearchMode.java` |
| Client hub | `client/ClientController.java` |
| Role menus | `client/BaseLayout.java` |
| Protocol | `common/MessageType.java`, `common/ClientRequest.java` |
| DB config | `server/JPAUtil.java`, `src/main/resources/META-INF/persistence.xml` |

---

## How to run (Windows CMD)

**Window 1 — Server:**
```bat
cd C:\Users\dania\Desktop\GCM-master
set GCM_SKIP_EUROPEAN_SEED=true
java -jar target\GCM-1.0-SNAPSHOT-server.jar
```

**Window 2 — Client:**
```bat
cd C:\Users\dania\Desktop\GCM-master
java --module-path target\jfx --add-modules javafx.controls,javafx.fxml -jar target\GCM-1.0-SNAPSHOT-client.jar
```

Build first if needed: `scripts\build.bat`
