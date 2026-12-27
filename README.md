# Store, step 1: project setup

Install: Java 21, Maven, Node.js 22, Docker Desktop.

Open three terminals in this folder. Run one line at a time (works in PowerShell and Linux).

Terminal 1 (PostgreSQL and Redis):

    docker compose up -d

Terminal 2 (API on http://localhost:8080):

    cd backend
    mvn spring-boot:run

Terminal 3 (site on http://localhost:3000):

    cd frontend
    npm ci
    npm run dev

The page at http://localhost:3000 should say "connected".
On first start, Flyway creates the database tables.

Status: step 5 adds checkout and orders. Online payment arrives in step 6, so orders stay "waiting for payment" for now.

## Google sign-in (optional)
1. In Google Cloud Console create an OAuth client ID of type "Web application".
2. Add the redirect URI: `<site address>/login/oauth2/code/google`
3. Start the backend with these set (never commit the secret):

       export APP_URL=https://$CODESPACE_NAME-3000.app.github.dev   # Codespaces only
       export GOOGLE_CLIENT_ID=...
       export GOOGLE_CLIENT_SECRET=...
       export SPRING_PROFILES_ACTIVE=google
       mvn spring-boot:run

## Notes
- Sample coupons for testing: `WELCOME10` (10% off, minimum ₹499, up to ₹150) and `FLAT100` (₹100 off, minimum ₹999).
- Free delivery threshold: `shop.free-shipping-above` in `backend/src/main/resources/application.yml` (default 1499).
- For a production build of the frontend, set `API_URL` before `npm run build` (it is read at build time).
- Checkout settings (also in `application.yml`): `shipping-fee`, `allowed-states` (courier only to these states until GST registration; clear the list to ship everywhere), `cod.min-prepaid-percent`, `cod.max-order`, `pickup.address`. The numbers are placeholders; set your own policy.
- Orders unpaid after 30 minutes are cancelled and their stock is put back (job runs every 5 minutes).

## Cookies and browser storage
| Where | What | Notes |
|---|---|---|
| Cookie `SESSION` (`__Host-session` in production) | Login | HttpOnly, SameSite=Lax, Secure in production. Scripts cannot read it. Kept in Redis for 7 days. |
| Cookie `cart_token` | Guest cart id | HttpOnly, SameSite=Lax, 30 days. Merged into the account cart at sign-in. |
| Cookie `XSRF-TOKEN` | CSRF protection | Readable by the page on purpose; it is sent back as a header on every change. |
| sessionStorage | Checkout draft, duplicate-order key | This tab only. Removed after the order is placed. |
| localStorage | Last delivery and payment choice | Harmless preference, expires after 90 days. No login data, tokens or addresses. |
| Order link `?t=` | Guest access to their own order | Signed with `ORDER_SECRET`. Set `ORDER_SECRET` in production (the server refuses to start without it). |

All of these are essential cookies. Analytics or advertising cookies would need a consent banner first.
Security headers are set in `frontend/next.config.mjs`. A Content-Security-Policy is added with the payment step.

## Sample catalogue (development only)

`python3 tools/gen_sample.py` regenerates the placeholder products, season banners and illustrations
(`frontend/public/sample`) and `backend/src/main/resources/db/sample/R__sample_data.sql`. Brand names are placeholders for
realism. Replace them with your real, authorised stock before selling. The prod profile never loads this data.

## Admin panel

Open `/admin`. It needs a password account with the OWNER or STAFF role (Google sign-in does not give admin access).

1. Create your account on the shop's `/account` page ("Create account").
2. Make it the owner, from the repo folder (change the email):

   ```
   docker compose exec postgres psql -U shop -d shop -c "update app_user set role='OWNER' where lower(email)=lower('you@example.com');"
   ```
3. Sign out and in again, then open `/admin`.

There is deliberately no screen or setting that grants the owner role, so nobody can promote themselves.
Product pictures uploaded in the admin are stored in `backend/uploads` (set `UPLOAD_DIR` to change it). Before going live,
move them to object storage such as Cloudflare R2 so they survive a redeploy.

## Emails (development)
`docker compose up -d` also starts **Mailpit**. Every email the shop sends (order confirmed, shipped, password reset, verify email) is caught there. Open http://localhost:8025 (in Codespaces, forward port 8025).
For real customers set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USER`, `MAIL_PASSWORD`, `MAIL_AUTH=true`, `MAIL_STARTTLS=true`, `MAIL_FROM` and `SUPPORT_EMAIL` with a provider such as Brevo, Amazon SES or Zoho. Use a sending domain with SPF and DKIM set up, or mail goes to spam.

## Before you go live: public details and SEO
Set these environment variables for the **frontend** when you deploy:
`SITE_URL` (for example https://yourshop.in), `SHOP_NAME`, `SHOP_EMAIL`, `SHOP_PHONE`, `SHOP_ADDRESS`, `GRIEVANCE_OFFICER`.
They appear in the policy pages (`/policies/terms`, `privacy`, `returns`, `shipping`, `contact`, `grievance`), the sitemap and the product feed. Until you set them, the pages show "[add your ...]". Have a lawyer or CA read the policy text in `frontend/lib/policies.js` before you sell.

- Sitemap: `/sitemap.xml`. Robots: `/robots.txt`. Submit the sitemap in Google Search Console.
- Google Merchant Center feed: `/feed/google`. Add it under Products, Feeds. Products without a GTIN are marked `identifier_exists: no`.
- Each product page has structured data (schema.org Product) for Google.
- Changing a product's handle in the admin saves the old link, which then redirects to the new one.
