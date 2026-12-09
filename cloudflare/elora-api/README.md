# ELORA Update Panel (Cloudflare Workers + D1)

Persian admin panel and Android version-check API.

## Architecture

- Cloudflare Worker serves the admin panel and API.
- D1 binding variable: DB
- D1 database name: elora-db
- APK files remain in public GitHub Releases; D1 stores only the direct asset URL.
- No R2 bucket is required.

## D1 schema

The expected tables are releases, blocked_versions, app_settings, and admin_logs. The SQL is in schema.sql. Since these tables were already created manually, do not run a duplicate or differently named schema.

## Cloudflare setup

1. In D1, open elora-db and copy its Database ID.
2. Replace REPLACE_WITH_YOUR_D1_DATABASE_ID in wrangler.toml with that ID.
3. Confirm the Worker has a D1 binding named DB pointing to elora-db.
4. Configure the GitHub-connected Worker build:
   - Root directory: cloudflare/elora-api
   - Build command: leave empty
   - Deploy command: npx wrangler deploy
5. Add these Worker secrets in Settings > Variables and Secrets:
   - ADMIN_PASSWORD: a long, unique admin password. Never commit it to GitHub.
   - SESSION_SECRET: a separate random secret, at least 32 characters.
6. Deploy the Worker. The panel is served at the Worker root URL.

Only these Telegram usernames are allowlisted for admin login: @alrznsb and @ALRZNSB3. Both the web panel and the in-app Admin Center require the configured ADMIN_PASSWORD; the Worker also signs a 12-hour session token. Never expose or commit either Worker secret.

If the GitHub integration cannot use a nested root directory, set the build/deploy working directory to cloudflare/elora-api. Do not move the Android source folders.

## GitHub release asset URL

Upload the signed APK to a public GitHub Release and paste its direct asset URL into the panel. Expected shape:

https://github.com/OWNER/REPO/releases/download/TAG/ELORA.apk

Do not paste the release web page URL. The APK must be signed with the same release signing key as the installed app, and its Android versionCode must be higher than the previous release.

## API

- GET /api/health
- GET /api/update?versionCode=7407
- POST /api/admin/login
- POST /api/admin/logout
- GET /api/admin/me
- GET /api/admin/releases
- POST /api/admin/releases
- GET /api/admin/blocked
- POST /api/admin/blocked
- DELETE /api/admin/blocked/:versionCode
- GET/POST /api/admin/announcement
- GET /api/admin/stats
- GET/POST /api/admin/settings
- GET /api/announcement

The update endpoint checks an exact blocked versionCode and the configured minimum supported version. If the installed version is not blocked, it returns the latest published release and whether an update is available. A forced update is still dismissible; after dismissing it, the Android app shows a separate floating glass download bubble beside the bottom navigation. Blocking a version is the non-dismissible gate.

The Android app includes a native Admin Center entry in Settings for the two allowlisted usernames. It supports release publishing, forced/optional update selection, block/unblock, global announcements, release statistics, and minimum supported version control. New global announcements are displayed in the app.

## Deployment refresh

A repository update under this directory is intended to trigger the connected Cloudflare Worker deployment. After each deployment, verify GET /api/health and GET /api/update?versionCode=7407 before connecting the Android client.
