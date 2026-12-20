# Deploy CAMPUSNEST

Students open one HTTPS link. Vercel serves the Next.js app and forwards `/api/*` requests to Spring Boot on Render. Spring Boot stores account and listing data in PostgreSQL and uploaded images on disk. Only the frontend URL goes to students.

## 1. Prepare the repository

1. Create a private GitHub repository or use your existing one. Review your working changes before committing. Include the latest frontend and backend, the npm lockfile, Maven wrapper, migrations and sample photos. Include new files as well as changes to existing files.
2. Keep real `.env` files, passwords, database exports, uploads and build folders out of Git. The two tracked `.env.example` files contain examples only. Push the reviewed changes to GitHub.
3. Sign in to [Render](https://dashboard.render.com/) and [Vercel](https://vercel.com/new) and allow access to this repository. Check plan terms and pricing before choosing resources. A Vercel Hobby project can provide a free link for a personal, non-commercial project.

## Quick setup for a classroom demo

Use this path for a new deployment. It replaces the manual database and API setup in sections 2 and 3. The [Render Blueprint](../render.yaml) requests a free web service and a free Postgres database in Singapore. Render limits workspaces to one active free database. If you already have a database, use the manual instructions instead.

1. After step 1, open [Render](https://dashboard.render.com/) and choose **New → Blueprint**. Connect the GitHub repository, select `codex/campusnest-deploy` and leave the path as `render.yaml`. The service is pinned to that branch. Use a new database because the other branch has different migration versions.
2. Set `ADMIN_EMAIL` to an address you control. Render generates separate private admin and sample account passwords. Keep these in your account. Use `https://pending.invalid` for `FRONTEND_ORIGIN` until you have the actual Vercel domain. Sign-in will be blocked until you complete step 5.
3. Review the plan and region for both resources before applying. The API reads its private database address and credentials from Render automatically. It uses the host's port, runs migrations and sets HTTPS session cookies.
4. Open the deployed web service and visit its HTTPS URL with `/api/v1/health` appended. Both status and database should show `UP`. Copy the service URL without this path and follow steps **4 and 5** below.
5. Open the homepage and follow **Find a room** to check that the listing search loads. The Blueprint seeds fictional listings. Reserve this database for demos and use the manual configuration below with a fresh database for real users.

**Storage limits** — [Free Render databases expire after 30 days](https://render.com/docs/free) and uploaded files can disappear when the free API restarts. For real listings, use a durable database and persistent storage as described below. Review the launch checklist before collecting real student data.

## 2. Create PostgreSQL manually

1. In Render choose **New → Postgres**. Name it `campusnest-db`, select a region and create the database. Keep this region for the API.
2. In the database's **Info** tab find the internal hostname, port, database name, username and password. Keep the credentials private. Restrict external database access if it isn't required.
3. Use durable storage for a real launch. [Free Render databases expire after 30 days](https://render.com/docs/free). A new database starts with the schema and reference data created by Flyway. Your laptop's accounts, uploaded files and listings do not transfer automatically. Back up and migrate them separately if you need them.

## 3. Deploy the API manually

1. In Render select **New → Web Service**, connect the repo, choose the branch you pushed and set **Root Directory** to `backend`. Choose **Docker** with `./Dockerfile` relative to that root. Use the database region. Keep one instance because sessions are stored in memory.
2. For persistent uploads, attach a [persistent disk](https://render.com/docs/disks) at `/var/data` with write access for container user 10001. This requires a paid service. A free web service is suitable for a short demo only. It sleeps when idle, and files saved on its temporary filesystem can disappear on restart or redeploy. The packaged sample images are part of the build.
3. Under **Environment** enter the values below. Replace the uppercase placeholders with your database details. The container activates the production profile, enables HTTPS-only session cookies and reads the port supplied by Render.

| Variable | Value |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://INTERNAL_HOST:5432/DATABASE_NAME?sslmode=require` |
| `POSTGRES_USER` | Database username |
| `POSTGRES_PASSWORD` | Database password |
| `FRONTEND_ORIGIN` | Use `https://pending.invalid` until step 5, or your exact confirmed site origin |
| `STORAGE_DIR` | `/var/data/uploads` |
| `ADMIN_EMAIL` | Email for your initial administrator |
| `ADMIN_PASSWORD` | A unique password of at least 12 characters |
| `ADMIN_DISPLAY_NAME` | Your preferred admin display name |
| `DEMO_DATA` | `false` for public use |

Use the [internal connection fields](https://render.com/docs/postgresql-creating-connecting) to build the JDBC URL. Keep the username and password in their own fields. The admin settings create the first administrator on startup. Once you have verified access, remove the bootstrap password from the host. Changing it later does not reset an existing account.

For a separate demo database only, you can set `DEMO_DATA=true` and a private `DEMO_PASSWORD` of at least 12 characters to populate fictional listings. Turning the setting off later leaves existing demo records in place.

Set **Health Check Path** to `/api/v1/health`. Deploy. Copy the assigned HTTPS service URL and open it with `/api/v1/health` appended. Check that both status and database are `UP`.

## 4. Deploy the frontend

1. In Vercel choose **Add New → Project**, import the same repository, and set **Root Directory** to `frontend`. Select **Next.js**. Try the project name `campusnest-mumbai`. Set the production branch to `codex/campusnest-deploy` in Settings → Environments → Production → Branch Tracking and deploy that branch. Check the deployment's source branch before sharing the link.
2. Add `BACKEND_URL` with your Render HTTPS origin, for example `https://your-api.onrender.com`. Omit `/api`. This must be the Java service, never the frontend itself. Use a separate API for previews or disable previews. Do not share production credentials with untrusted branches.
3. Leave `NEXT_PUBLIC_APP_URL` unset for the first deployment. The app uses the Vercel production domain by default. If system variables are disabled, set it explicitly after you know the address. The optional `NEXT_PUBLIC_MAP_TILE_URL` controls map tiles. Never put secrets in public variables.
4. Click **Deploy**. Use the production domain shown in **Settings → Domains**. A particular subdomain is not guaranteed. No static export or catch-all rewrite is needed. The [Next.js integration](https://vercel.com/docs/frameworks/full-stack/nextjs) serves nested pages, and `next.config.ts` proxies only the API.

## 5. Enable sign-in and verify

1. In Render replace `FRONTEND_ORIGIN` with the exact assigned website address including `https://`, without a trailing slash or path. Save and redeploy the API. A mismatch can produce a 403 during sign-in. Never use a wildcard. If you change Vercel build variables, redeploy the frontend too.
2. On the Vercel address open `/api/v1/health`, then `/listings`. Hard-refresh a listing detail page. Check the tab icon and `/manifest.webmanifest`.
3. Test login and logout on a phone with mobile data. Test a saved listing, messages and the owner upload flow using test accounts. Confirm a photo remains after an API redeploy. Sign back in after restarts because sessions are in memory.
4. For a 502 or timeout, check the Render logs and health URL, then verify `BACKEND_URL` and rebuild the frontend. For 403, check the actual browser origin against `FRONTEND_ORIGIN`.

## 6. Connect a domain later

Once you own the name, open **Vercel → Project → Settings → Domains**. Add `campusnest.in` and optionally `www.campusnest.in`. At your registrar enter the exact DNS records Vercel provides. Usually the root uses an A record and www uses a CNAME. Preserve unrelated records such as email settings. Wait for DNS verification and HTTPS, then redirect alternate domains to your chosen primary domain.

Set `NEXT_PUBLIC_APP_URL` on Vercel to the primary HTTPS origin and redeploy. Update `FRONTEND_ORIGIN` on Render and redeploy there too. During transition you can allow two exact origins separated by a comma, then remove the unused one. Test sign-in again. [Vercel domain instructions](https://vercel.com/docs/domains/working-with-domains/add-a-domain)

## Checklist before a public deployment

- [ ] HTTPS on both services with `SESSION_COOKIE_SECURE=true`.
- [ ] `DEMO_DATA=false`; database started empty; Flyway applies migrations automatically.
- [ ] Backups of the PostgreSQL database **and** the photo folder (`STORAGE_DIR`), and a tested restore.
- [ ] Hide or protect the developer `/status` page.
- [ ] Login and request limits are per server, in memory (T8): run one backend instance, or move counters to the
      database/Redis before scaling out.
- [ ] Map tiles: the public OpenStreetMap server is for light use only; switch `NEXT_PUBLIC_MAP_TILE_URL` to a
      provider whose terms fit the expected traffic. Keep the attribution visible.
- [ ] Enter verified local-train pass fares at `/admin/fares` (T21) or explain to users why train costs are missing.
- [ ] Privacy policy and terms of use (contact sharing, reviews, reports, data deletion requests).
- [ ] Log monitoring and disk-space alerts for the photo folder.

## Local (development and demonstration)

See the [README](../README.md): `docker compose up -d`, `.\mvnw.cmd spring-boot:run`, `npm run dev`.
Requirements: JDK 25, Node.js 24, Docker Desktop. No paid service, API key or credit card is needed.

## Building release artefacts from the repository root

```powershell
# Backend: a single runnable jar (tests run first)
cd backend
.\mvnw.cmd clean package
java -jar target\campusnest-backend-0.0.1-SNAPSHOT.jar      # reads ../.env or real environment variables

# Frontend in another terminal at the repository root
cd frontend
npm ci
npm run build
npm run start            # serves on port 3000; BACKEND_URL must point at the backend
```
