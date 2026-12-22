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
