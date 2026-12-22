# Registering iPhones for Ad Hoc installs

Ad Hoc builds only install on devices whose UDID is in the provisioning profile.

1. Get the UDID: connect the iPhone to a Mac → Finder → click the device name until the UDID shows,
   or open the device-registration page your team uses (any UDID profile tool works).
2. developer.apple.com → Certificates, Identifiers & Profiles → Devices → "+" → add name and UDID.
   (Bulk: upload a `.txt` with `Device ID<TAB>Device Name` per line.)
3. Profiles → your Ad Hoc profile for `dev.atok.field` → Edit → tick the new devices → Save → Download.
4. Run `./export-secrets.sh …` again with the new `.mobileprovision` and re-run the `ios` workflow.
