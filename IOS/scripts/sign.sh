#!/bin/bash
# Run only on an ephemeral GitHub-hosted macOS runner.
set -euo pipefail
: "${P12_BASE64:?Missing certificate}" "${P12_PASSWORD:?Missing certificate password}"
: "${PROFILE_BASE64:?Missing Ad Hoc profile}" "${BUNDLE_ID:?Missing bundle identifier}"
umask 077
work=$(mktemp -d "$RUNNER_TEMP/moeshare.XXXXXXXX")
keychain="$work/build.keychain-db"
password=$(openssl rand -hex 24)
profile=''
cleanup() {
  security delete-keychain "$keychain" >/dev/null 2>&1 || true
  if [[ -n $profile ]]; then rm -f "$profile"; fi
  rm -rf "$work"
}
trap cleanup EXIT
printf %s "$P12_BASE64" | base64 -D > "$work/dist.p12"
printf %s "$PROFILE_BASE64" | base64 -D > "$work/profile.mobileprovision"
unset P12_BASE64 PROFILE_BASE64
security create-keychain -p "$password" "$keychain"
security set-keychain-settings -lut 3600 "$keychain"
security unlock-keychain -p "$password" "$keychain"
security import "$work/dist.p12" -k "$keychain" -P "$P12_PASSWORD" -T /usr/bin/codesign -T /usr/bin/security
unset P12_PASSWORD
security set-key-partition-list -S apple-tool:,apple:,codesign: -s -k "$password" "$keychain" >/dev/null
security list-keychains -d user -s "$keychain"
security cms -D -i "$work/profile.mobileprovision" > "$work/profile.plist"
python3 - "$work" <<'PY'
import os, plistlib, sys, pathlib, uuid
root = pathlib.Path(sys.argv[1])
p = plistlib.loads((root/'profile.plist').read_bytes())
bundle = os.environ['BUNDLE_ID']
team = p['TeamIdentifier'][0]
if not p.get('ProvisionedDevices') or p['Entitlements'].get('get-task-allow'):
    raise SystemExit('Expected an Ad Hoc distribution profile')
if p['Entitlements']['application-identifier'] != p['ApplicationIdentifierPrefix'][0] + '.' + bundle:
    raise SystemExit('Profile does not match IOS_BUNDLE_ID')
uuid.UUID(p['UUID'])
options = dict(method='release-testing', signingStyle='manual', teamID=team,
               signingCertificate='Apple Distribution', provisioningProfiles={bundle:p['UUID']})
(root/'ExportOptions.plist').write_bytes(plistlib.dumps(options))
PY
uid=$(/usr/libexec/PlistBuddy -c 'Print :UUID' "$work/profile.plist")
team=$(/usr/libexec/PlistBuddy -c 'Print :TeamIdentifier:0' "$work/profile.plist")
dir="$HOME/Library/Developer/Xcode/UserData/Provisioning Profiles"
mkdir -p "$dir"
[[ ! -e "$dir/$uid.mobileprovision" ]] || exit 1
profile="$dir/$uid.mobileprovision"
cp "$work/profile.mobileprovision" "$profile"
xcodebuild -project MoeShare.xcodeproj -scheme MoeShare -configuration Release \
  -destination 'generic/platform=iOS' -archivePath "$work/MoeShare.xcarchive" \
  CODE_SIGN_STYLE=Manual CODE_SIGN_IDENTITY='Apple Distribution' DEVELOPMENT_TEAM="$team" \
  PROVISIONING_PROFILE_SPECIFIER="$uid" PRODUCT_BUNDLE_IDENTIFIER="$BUNDLE_ID" \
  CURRENT_PROJECT_VERSION="$GITHUB_RUN_NUMBER" archive
xcodebuild -exportArchive -archivePath "$work/MoeShare.xcarchive" \
  -exportOptionsPlist "$work/ExportOptions.plist" -exportPath "$work/export"
cp "$work/export/MoeShare.ipa" build/MoeShare-adhoc.ipa
unzip -q build/MoeShare-adhoc.ipa -d "$work/check"
codesign --verify --deep --strict "$work/check/Payload/MoeShare.app"
