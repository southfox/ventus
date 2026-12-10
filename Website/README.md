# Ventus website

Static Firebase Hosting site for the public Ventus landing page and App Clip domain association.

## Automatic deployment

GitHub Actions (`.github/workflows/website.yml`) deploys this site:

- **dev.ventus.ar** (Firebase site `ventus-dev`) when changes under `Website/` are merged into `dev`. `scripts/build-dev.py` builds it from `public/` into `dev-public/` with a "Development site" banner, a `robots.txt` that blocks search engines and no `.well-known` files, so links to it never open the apps; Firebase also sends `X-Robots-Tag: noindex` there.
- **ventus.ar** (Firebase site `ventus-52c5b`) only when `Website/` changes reach `master`, by merging a `dev` → `master` pull request.
- Running the workflow by hand deploys the site for the branch it runs on: `dev` → dev.ventus.ar, `master` → ventus.ar.
- The **Website monitor** workflow (every 6 hours) checks certificates, security headers and page contents of both sites: ventus.ar and www.ventus.ar against `master`, dev.ventus.ar against the dev build of `dev`.
- Before each deploy, `scripts/stamp-build.py` writes the deployed commit's date (in each page's language) and short hash, linked to GitHub, into "Last update" on every About page. The files in the repository keep a "—" placeholder.
- **Preview** for each pull request that changes `Website/`: a temporary URL (7 days) is posted on the pull request.

It needs the repository secret `FIREBASE_SERVICE_ACCOUNT_VENTUS_52C5B` (a Firebase Hosting service-account key). The easiest way to create it is `firebase init hosting:github` from this folder, which creates the service account and stores the secret in GitHub. Without the secret the workflow skips the deploy with a warning.

## First deployment

1. Authenticate the Firebase CLI from this directory:

   ```sh
   firebase login
   ```

2. Create a Firebase project (the project ID must be globally unique):

   ```sh
   firebase projects:create ventus-weather --display-name Ventus
   ```

3. Point the deploy targets at that project's Hosting sites. `.firebaserc` sets them only for `ventus-52c5b`; for another project, create a second site for the dev copy and map both:

   ```sh
   firebase hosting:sites:create ventus-weather-dev --project ventus-weather
   firebase target:apply hosting live ventus-weather --project ventus-weather
   firebase target:apply hosting dev ventus-weather-dev --project ventus-weather
   ```

4. Stamp the commit you deploy on the About pages, deploy, then restore the placeholders:

   ```sh
   python3 scripts/stamp-build.py "$(git rev-parse HEAD)" "$(git log -1 --format=%cs)"
   firebase deploy --only hosting:live --project ventus-weather
   git checkout -- public
   ```

The website is at `https://ventus.ar` (and `https://www.ventus.ar`). Firebase also keeps serving it at `https://ventus-52c5b.web.app`.

## Custom domain: ventus.ar (#284)

`ventus.ar` is registered at NIC Argentina. nic.ar only delegates the domain; the DNS records live at a DNS provider.

1. When nic.ar approves the domain, choose a DNS provider (for example Cloudflare or Google Cloud DNS), create a zone for `ventus.ar`, and enter its name servers in nic.ar → *Delegaciones*.
2. Firebase Console → project ventus-52c5b → Hosting → *Add custom domain*: add `ventus.ar`. Copy the TXT and A records Firebase shows into the DNS zone. Then add `www.ventus.ar` as its own domain serving the same site (a CNAME to `ventus-52c5b.web.app`), not as a redirect: Apple doesn't follow redirects when it fetches `apple-app-site-association`, so universal links on `www` would stop working.
3. Wait until Firebase shows the domain as *Connected* and the certificate is issued (minutes to a day).
4. Check: `curl -sI https://ventus.ar/.well-known/apple-app-site-association` returns `200` with `Content-Type: application/json`.
5. Keep `ventus-52c5b.web.app` and `ventus-52c5b.firebaseapp.com` working: installed apps and links already shared use them.
6. Remote Config: set `links.website` to `https://ventus.ar`. The apps pick it up at the next launch.
7. App Store Connect: add the App Clip experience `https://ventus.ar/forecast`, and use `https://ventus.ar` for the marketing URL, `https://ventus.ar/support/` for support and `https://ventus.ar/privacy/` for privacy. Google Play: the same website and privacy policy URLs.
8. The README, these docs, `Android/docs/play-store.md` and the apps' built-in website link use `https://ventus.ar`.

The iOS app and App Clip already list `ventus.ar` (and `www.ventus.ar` for universal links) in their Associated Domains, and the app accepts links on those hosts, so builds made from now on work with the domain as soon as it is connected.

## Enable the App Clip card

After Ventus has an App Store ID, replace `YOUR_APP_STORE_ID` in `public/index.html` and uncomment the `apple-itunes-app` meta tag. Then add the deployed host to the Associated Domains entitlement in both the full iOS app and App Clip:

```
appclips:ventus-52c5b.web.app
appclips:ventus.ar
```

The `public/.well-known/apple-app-site-association` file identifies the current Ventus App Clip application identifier and permits `/forecast/*` universal links.
