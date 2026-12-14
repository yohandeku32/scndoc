#!/usr/bin/env bash
set -euo pipefail
umask 077
repo=yohandeku32/scndoc
for tool in gh keytool openssl base64; do
  command -v "$tool" >/dev/null || { echo "Perlu $tool"; exit 1; }
done
gh auth status --hostname github.com
names=$(gh secret list -R "$repo" --json name --jq '.[].name')
if grep -qx SCNDOC_SIGNING <<< "$names"; then
  echo "Kunci sudah ada. Tidak ada perubahan."
  exit 0
fi
dir="$HOME/.local/share/scndoc-signing"
mkdir -p "$dir"
cd "$dir"
if [[ ! -f app.p12 && ! -f password ]]; then
  openssl rand -hex 32 > password
  keytool -genkeypair -alias scndoc -keystore app.p12 -storetype PKCS12 \
    -keyalg RSA -keysize 3072 -validity 15000 -storepass:file password -dname 'CN=scndoc'
fi
keytool -list -alias scndoc -keystore app.p12 -storepass:file password >/dev/null
{ printf '%s:' "$(cat password)"; base64 -w0 app.p12; } | gh secret set SCNDOC_SIGNING -R "$repo"
echo "Simpan cadangan terenkripsi dari $dir. Jangan bagikan isinya."
gh workflow run android.yml --ref main -R "$repo"
