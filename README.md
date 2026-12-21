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

Status: step 1 runs in Codespaces. Step 2 adds the catalog API and mobile home and product pages.
