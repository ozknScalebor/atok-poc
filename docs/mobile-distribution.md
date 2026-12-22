# Installing the mobile apps without a store

The `distribute` workflow publishes an install page on GitHub Pages: `https://<owner>.github.io/<repo>/`.
One-time setup: repository **Settings → Pages → Source: GitHub Actions**.

## Android

The page links the APK. On the phone: open the link, allow "install unknown apps" for the browser, install.

Release signing (optional but recommended – updates need the same key):

```bash
cd mobile/androidApp/signing && ./create-keystore.sh   # creates the keystore and saves 2 GitHub secrets
```

Without the secrets the APK is signed with the debug key (fine for a PoC, but every CI runner has a different
debug key, so uninstall before installing a newer build).

## iOS – what is needed

Apple only lets an app install outside the App Store when it is signed with a certificate from a **paid Apple
developer account**. Options (pick one):

| Option | Account | Limits | Install |
|---|---|---|---|
| **Ad Hoc** (recommended for the PoC) | Apple Developer Program (individual or organization) | devices must be registered (100 iPhones per year) | link on the install page (Safari → Install) |
| Enterprise (in-house) | Apple Developer Enterprise Program (organizations only, approval needed) | institution's own staff only, no device list | same link |
| TestFlight | Apple Developer Program | 90-day builds, Apple beta review for external testers | TestFlight app + invite link |
| Free Apple ID + sideloading tool | none | re-sign every 7 days, 3 apps per device | use the unsigned IPA from the page |

### Ad Hoc setup (once, ~20 minutes)

All files are in `mobile/iosApp/signing/`.

1. **Certificate** – `./create-csr.sh "Your Name" you@example.org` creates a key and CSR. At
   developer.apple.com → Certificates → "+" → **Apple Distribution**, upload the CSR, download the `.cer`.
   Then `./make-p12.sh ios-signing/distribution.cer` → `distribution.p12`.
2. **App ID** – Identifiers → "+" → App IDs → bundle id `dev.atok.field` (or your own).
3. **Devices** – register each iPhone's UDID (`register-devices.md`).
4. **Profile** – Profiles → "+" → **Ad Hoc** → choose the App ID, the certificate and the devices → download
   the `.mobileprovision`.
5. **Secrets** – `./export-secrets.sh ios-signing/distribution.p12 ATOK_AdHoc.mobileprovision <TEAM_ID> dev.atok.field`
   (needs the GitHub CLI; or add the 5 secrets by hand: `IOS_P12_BASE64`, `IOS_P12_PASSWORD`,
   `IOS_PROFILE_BASE64`, `IOS_TEAM_ID`, `IOS_BUNDLE_ID`).
6. Run the **distribute** workflow. The `ios` job archives, signs and exports the IPA together with
   `manifest.plist`; the page shows **Install on iPhone** (`itms-services://` link, HTTPS is required and
   GitHub Pages provides it).

The workflow detects an enterprise profile automatically and uses `ExportOptions-enterprise.plist`.
Never commit `.p12`, `.key` or `.mobileprovision` files (they are in `.gitignore`).

### Building locally (Mac)

```bash
brew install xcodegen
cd mobile/iosApp && ATOK_TEAM_ID=XXXXXXXXXX ATOK_BUNDLE_ID=dev.atok.field xcodegen generate
open ATOK.xcodeproj   # run on a simulator or a device
```

The simulator reaches a local server at `http://localhost:8080`. Background location needs "Always" permission;
iOS shows the blue location indicator while the app shares the position.
