# Ventus website

Static Firebase Hosting site for the public Ventus landing page and App Clip domain association.

## Automatic deployment

GitHub Actions (`.github/workflows/website.yml`) deploys this site:

- **Live** when changes under `Website/` are merged into `dev` (or when the workflow is run by hand).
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

3. Deploy the site:

   ```sh
   firebase deploy --only hosting --project ventus-weather
   ```

Firebase publishes this project at `https://ventus-52c5b.web.app`.

## Enable the App Clip card

After Ventus has an App Store ID, replace `YOUR_APP_STORE_ID` in `public/index.html` and uncomment the `apple-itunes-app` meta tag. Then add the deployed host to the Associated Domains entitlement in both the full iOS app and App Clip:

```
appclips:ventus-weather.web.app
```

The `public/.well-known/apple-app-site-association` file identifies the current Ventus App Clip application identifier and permits both `/forecast/*` and `/account/autologin/*` universal links.

## App Clip auto-login test link

Use this URL shape for an invocation test, replacing the placeholders with the real values:

```
https://ventus-52c5b.web.app/account/autologin/?binding_key=<token>&flow_type=<flow>
```

Register the URL prefix `https://ventus-52c5b.web.app/account/autologin` as an App Clip experience in App Store Connect. App Store Connect requires this prefix without a trailing slash.

## Demo login

`/account/login/` is a local-only App Clip test flow. Any non-empty email and password are accepted, but never sent or persisted. Each submission generates a new random `binding_key` and redirects to `/account/autologin/?binding_key=…&flow_type=demo_login`.
