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

Status: step 3 adds login. Google sign-in is optional; see "Google sign-in" below.

## Google sign-in (optional)
1. In Google Cloud Console create an OAuth client ID of type "Web application".
2. Add the redirect URI: `<site address>/login/oauth2/code/google`
3. Start the backend with these set (never commit the secret):

       export APP_URL=https://$CODESPACE_NAME-3000.app.github.dev   # Codespaces only
       export GOOGLE_CLIENT_ID=...
       export GOOGLE_CLIENT_SECRET=...
       export SPRING_PROFILES_ACTIVE=google
       mvn spring-boot:run
