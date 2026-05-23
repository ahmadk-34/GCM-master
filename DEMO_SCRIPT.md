# GCM — 5-minute lecturer demo script

Accounts: [USERS.txt](USERS.txt). Run server then client: [RUN.txt](RUN.txt).

## 1. Public catalog (no login) — §2 search

1. Open client → **Browse Catalog (no login needed)**.
2. Set scope to **Place of interest only**, search `museum` (or a city name with scope **both**).
3. Point out: no account required for catalog search.

## 2. Customer journey — §5–§6–§7

1. Login: `customer1` / `1234`.
2. Home: **welcome panel**, city cards, **Help** chat (subscriptions, cancel → **My Purchases**).
3. Purchase a city (one-time or subscription).
4. Open city → view map → download (one-time: per-map limit).
5. **My Purchases** → **Renew** or **Cancel** on subscription.
6. **Support** → submit question; show **My Requests** (bot answer or OPEN for staff).

## 3. Editorial workflow — §3–§4

1. Login: `editor1` / `1234` → **+ New City** (with first map) or edit existing city → POIs, tour.
2. **Submit Version** on city hub.
3. Login: `content_mgr` / `1234` → Home **Action center** → **Version approval** → approve (notifications clear from top banner).
4. Login: `content_mgr` → **Set Prices** (pending prices).
5. Login: `admin` / `1234` → Home **Action center** → **Approve prices** (Approve/Deny on cards).
6. **Service Inbox** → reply to OPEN customer request.

## 4. Manager tools — §8–§9–§11

1. `admin`: **Dashboard** / **Reports**, **Users** + customer purchase history.
2. **Run maintenance now** (company manager) → subscription expiry reminders for demo.
3. Top **grouped notifications** (not one strip per city).

## 5. Technical points (if asked)

- TCP port **5555**, client `java -jar …client.jar <host> 5555`.
- **Single session per user** (second login drops first).
- Session-bound support requests; role checks on server.
- Auto-refresh ~75s while logged in (multi-user demo without restart).
