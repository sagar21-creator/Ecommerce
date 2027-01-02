# Putting the shop on the internet

This runs the whole shop on one rented Linux server (a VPS) with Docker. Caddy gets the HTTPS certificate for you.

## What you need first
- A domain name (for example from GoDaddy, Namecheap or BigRock).
- A VPS with at least 2 GB RAM and Ubuntu 24.04 (DigitalOcean, Hetzner, AWS Lightsail, Contabo and others all work).
- An email service for order emails (Brevo, Amazon SES, Zoho Mail). Gmail with an app password works for a start.
- Real product pictures and shop details (see the checklist at the end).

## 1. Point the domain at the server
In your domain's DNS settings add an **A record**: name `@` (or `shop`), value = the server's IP address. Wait a few minutes.

## 2. Prepare the server
```
ssh root@YOUR_SERVER_IP
apt update && apt install -y docker.io docker-compose-v2 git ufw
ufw allow OpenSSH && ufw allow 80 && ufw allow 443 && ufw --force enable
git clone https://github.com/sagar21-creator/ecommerce.git /opt/shop
cd /opt/shop
```
(If the repository is private, use a deploy key or a personal access token for the clone.)

## 3. Fill in the settings
```
cp .env.example .env
nano .env
```
Set `DOMAIN`, `ADMIN_DOMAIN`, the shop details, the mail settings, and two long random values:
```
openssl rand -base64 32      # use one for DB_PASSWORD, another for ORDER_SECRET
```
Never share or commit `.env`.

## 4. Start it
```
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml logs -f backend
```
The first build takes a few minutes. When the log shows the application started, open `https://YOUR_DOMAIN`. The live server starts with **no products**. Add yours in the admin panel.

## 5. Create your owner account
1. Open `https://YOUR_DOMAIN/account`, create an account with your email and verify it from the email you receive.
2. Make it the owner (one time, on the server):
```
docker compose -f docker-compose.prod.yml exec postgres psql -U shop -d shop -c "update app_user set role='OWNER' where lower(email)=lower('YOU@EXAMPLE.COM');"
```
3. Sign in at `https://ADMIN_DOMAIN/admin/login`. The admin panel does not exist on the customer address: `https://YOUR_DOMAIN/admin` answers "not found". Make a DNS record for `ADMIN_DOMAIN` pointing at the same server as `DOMAIN`. You can limit it to your own internet address with `ADMIN_ALLOW_IPS`. The admin site has its own login session, separate from the customer site. Add your products, banners and staff. Review **Settings** for delivery and cash-on-delivery rules.

## 6. Backups (do this on day one)
```
crontab -e
0 3 * * * cd /opt/shop && ./deploy/backup.sh >> /var/log/shop-backup.log 2>&1
```
This saves the database, product pictures and return evidence into `/var/backups/shop` and keeps 14 days. **Also copy the backups off the server.** A backup on the same server does not survive losing the server. The script does this for you when `OFFSITE_REMOTE` is set:

1. Install rclone (`sudo apt install rclone`) and run `rclone config` once to add a bucket (Backblaze B2, Cloudflare R2, Google Drive and others work).
2. The backups hold customer details and return photos, so make the remote an rclone `crypt` remote, which encrypts before upload.
3. Put `OFFSITE_REMOTE=mycrypt:shop` in the cron line: `0 3 * * * cd /opt/shop && OFFSITE_REMOTE=mycrypt:shop ./deploy/backup.sh >> /var/log/shop-backup.log 2>&1`

Copies older than 30 days are removed from the remote. If the copy fails, the script exits with an error and says so in the log.

To restore the database:
```
gunzip -c /var/backups/shop/db-YYYY-MM-DD.sql.gz | docker compose -f docker-compose.prod.yml exec -T postgres psql -U shop -d shop
```

## 7. Updating the shop later
```
cd /opt/shop && git pull
docker compose -f docker-compose.prod.yml up -d --build
```
Database changes apply by themselves when the backend starts.

## Before you take real orders
- [ ] Search engines: the site keeps itself hidden from Google until `SHOP_NAME`, `SHOP_EMAIL`, `SHOP_PHONE`, `SHOP_ADDRESS` and `GRIEVANCE_OFFICER` are filled in and `DOMAIN` is a real domain. Check the server log after starting: it lists anything still missing.
- [ ] Real shop name, address, phone, email and grievance officer in `.env`
- [ ] Policy pages read by a lawyer or CA
- [ ] Real products you are allowed to sell, with your own photos
- [ ] A test order, a test return and an order email, end to end
- [ ] Payments: the online payment gateway is not connected yet. Do not open to the public until it is.
- [ ] GST registration done before courier outside Maharashtra
- [ ] Backup tested once (restore into a spare database)
- [ ] The repository made private, or confirm nothing secret was ever committed

## Known limits
- Product pictures and return evidence live on the server's disk (Docker volumes). Back them up. Move to object storage when you grow.
- One server. If it goes down, the shop is down until it is back.

## Firewall and server safety

The shop has three layers of protection. The first one is on the server, and it is not part of the app code:

1. **Server firewall.** Run `sudo bash deploy/server-setup.sh` once on a new server. It opens only SSH, 80 and 443, adds fail2ban against repeated SSH guessing, and turns on automatic security updates. To allow SSH only from your own internet address, run it as `SSH_ALLOW_IP=1.2.3.4 sudo -E bash deploy/server-setup.sh`. Also set the same rules in your hosting provider's own firewall if it has one. Open a second SSH session to check you can still log in before closing the first.
2. **Private network.** In `docker-compose.prod.yml` only Caddy publishes ports. The database, Redis and the backend are not reachable from the internet.
3. **In the app.** Rate limits on login, registration, password reset, checkout and payment references, and a Content-Security-Policy on every page.

Log in to the server with an SSH key and then turn off password login (`PasswordAuthentication no` in `/etc/ssh/sshd_config`). Do this only after you have tested the key, or you can lock yourself out.

Not covered: a web application firewall (WAF) and protection against large floods of traffic. Putting the free Cloudflare plan in front of the domain adds both. If you do that, tell me first: the app and Caddy must then read the visitor's real address from Cloudflare, or the rate limits will count all customers as one.
