# DOZ SEO Orbit v1.0.0
Android local-first module `in.doz.seoorbit`, Android API 26+. No real client data is prepopulated.
- Agency project workspaces, public HTTPS single-page read-only audit of raw HTML, offline pasted HTML audits, title/description/H1/alt/canonical/robots/viewport/structured-data/link checks, robots.txt and sitemap availability, checklist score, actionable fix tasks.
- Backlink placement/prospect tracking, CSV/XLSX bulk import, sequential verification (up to 10 per action), exact HTTP(S) anchor-match evidence. No automated backlink creation or form submission.
- Search Console CSV/XLSX snapshots; impression-weighted position and CTR; separate snapshots prevent cross-dimension double-counting.
- Project reports CSV/XLSX, system print/PDF, manual share, JSON backup/restore.
- Live audit Internet only, no accounts/credentials; HTTPS, bounded reads and redirects, public-destination DNS checks, isolated local WebView with a hashed bundled script. Native checks do not prove indexing, JavaScript-rendered content, full-site crawl or Core Web Vitals.
- Cloud auth, live Search Console OAuth, Client Orbit synchronization and distribution-grade signing are pending. Debug-signed APK intended for development/personal testing.
- `npm test`, `npm run build`, browser test over local HTTP, Android assembleDebug via Gradle and emulator QA. Native app uses a packaged single-file HTML asset with explicit origin; no external JS.
