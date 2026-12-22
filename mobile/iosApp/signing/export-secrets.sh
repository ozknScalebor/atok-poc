#!/usr/bin/env bash
# Step 3 – stores the signing material as GitHub Actions secrets with the GitHub CLI.
# Needs: distribution.p12, the Ad Hoc provisioning profile (.mobileprovision), your Team ID
# and the App ID (bundle id) you registered, e.g. dev.atok.field.
# Usage: ./export-secrets.sh ios-signing/distribution.p12 ATOK_AdHoc.mobileprovision TEAMID dev.atok.field
set -euo pipefail
P12="${1:?p12}"; PROFILE="${2:?mobileprovision}"; TEAM="${3:?team id}"; BUNDLE="${4:?bundle id}"
read -r -s -p "Password of the .p12: " P12_PASSWORD; echo
b64() { base64 < "$1" | tr -d '\n'; }
gh secret set IOS_P12_BASE64 --body "$(b64 "$P12")"
gh secret set IOS_P12_PASSWORD --body "$P12_PASSWORD"
gh secret set IOS_PROFILE_BASE64 --body "$(b64 "$PROFILE")"
gh secret set IOS_TEAM_ID --body "$TEAM"
gh secret set IOS_BUNDLE_ID --body "$BUNDLE"
echo "Secrets saved. The next run of the 'ios' workflow builds a signed Ad Hoc IPA and publishes the install page."
