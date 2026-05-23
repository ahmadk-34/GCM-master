# Lecturer requirements — traceability & how to demo

Accounts: see [USERS.txt](USERS.txt). Run: [RUN.txt](RUN.txt), setup: [README.md](README.md).

| # | Requirement | Status | Where / how to demo |
|---|-------------|--------|---------------------|
| 1 | Login; menu per role | OK | `LoginView`, `BaseLayout`, `ClientController` roles; server `requireRole` in `GCMServer`. Log in as `admin`, `content_mgr`, `editor1`, `customer1`. |
| 2.1 | Search by city (no login) | OK | Catalog **without login**: scope **“City / map / tour text only”**, search string. `SearchRepository` mode `CITY`, `CatalogBrowseView`. |
| 2.2 | Search by POI (no login) | OK | Scope **“Place of interest only”**. Mode `POI`. |
| 2.3 | Search city + POI | OK | Scope **“City + maps + tours + places (both)”**. Mode `BOTH`. |
| 3.1 | Create city with first map | OK | **Create city** screen: fill **first map description**; hero/first map raster (same or separate file). One DB transaction: `CityRepository.createCity(..., firstMap...)`. |
| 3.2 | Add map to existing city | OK | City hub **+ Add Map**; external/OSM/file. `ADD_MAP`. |
| 3.3–3.4 | Add / edit / delete POI | OK | `MapEditorView`; POIs on map. |
| 3.5–3.6 | Tours + POIs on route | OK | `AddTourView` / `EditTourView`. |
| 4.1 | Submit version for approval | OK | City: **Submit Version**; `SUBMIT_VERSION`. |
| 4.2 | Notify purchased customers | OK | On approve: `VersionController` + in-app notifications; `TopNotificationBanner`. |
| 5.1 | Register + payment terms | OK | `RegistrationView`; `payment_terms` required. |
| 6.1 | One-time purchase + download | OK | `PurchaseView`, `DOWNLOAD_MAP`, `MapViewerView`. |
| 6.2 | Subscription + view | OK | Active subscription gates `VIEW_MAP` / city access. |
|  | Discount after expiry | OK | `PurchaseRepository` (e.g. 10% logic). |
| 7.1 | Customer profile / history | OK | `ProfileView`, purchase history. |
| 7.2 | Managers see customer purchases | OK | `UserManagementView` — **company manager** loads user purchase history. |
| 8 | Subscription expiry notifications | OK | `ServerMain` scheduler + notifications (verify test dates). |
| 9.1–9.2 | Content manager prices + CM approve/reject | OK | `SetPricesView` pending; **Approve** / **Deny** on home dashboard calls `APPROVE_PRICE` / `REJECT_PENDING_PRICE`. |
| 10.1–10.3 | Support / bot / human | OK | `CustomerServiceView`, `CustomerServiceController`, `ServiceInboxView`. |
| 11.1–11.3 | Reports period / city / all | OK | `DashboardView`, `CityReportView`, `StatisticsRepository` / `ActivityReport`. |
| NFR | Client-server JARs, LAN | OK | `pom.xml`, `RUN.txt` (1 PC, 2 PC, 3 PC, many clients). |
| NFR | Concurrent users | OK | Per-client `ConnectionToClient` threads; `AbstractServer.receiveMessageFromClient` **not** globally synchronized. |
| NFR | Single session per user | OK | `AuthController`: new login closes previous TCP session; console log `[AUTH] Single-session policy`. |
| NFR | Session-bound support | OK | `SUBMIT_REQUEST` / `GET_MY_REQUESTS` use server session user id. |
| NFR | Test data | OK | `gcm_full_dump.sql`, `USERS.txt`, bootstrap/seed docs in README. |
| NFR | Web readiness / flexibility | OK | `GcmConnectionSettings` Stages A/B; THICK client today — document “future HTTP API” in README. |
| UX | Manager action center + grouped alerts | OK | `HomeView` action center; `TopNotificationBanner` groups pending version/price alerts. |
| UX | Auto-refresh while logged in | OK | `ClientController` ~75s refresh (notifications, pending work, catalog). |
| UX | Approve clears stale notifications | OK | `NotificationRepository.markReadByTypeAndRef` on version/price approve. |
| Demo | Subscription maintenance on demand | OK | `RUN_DAILY_MAINTENANCE` (company manager); `DailyMaintenanceTasks`. |

## Demo script (short)

Full step-by-step: **[DEMO_SCRIPT.md](DEMO_SCRIPT.md)**.

1. **No login**: Catalog → set search scope → search.  
2. **Customer**: register/login → purchase → view map → download.  
3. **Editor**: create city + first map → add POI → tour → submit version.  
4. **Content manager**: approve version (company flow) / set pending prices.  
5. **Company manager**: pending prices **Approve** vs **Deny**; reports; user purchases.  
6. **LAN**: Server + DB on one PC; client `java ... client.jar <host> 5555` from another.
