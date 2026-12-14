# Windows PowerShell 5.1 / PowerShell 7
[CmdletBinding()]
param([switch]$SelfTest)
$ErrorActionPreference = 'Stop'
$repo = 'yohandeku32/scndoc'
$dir = Join-Path $env:LOCALAPPDATA 'scndoc-signing'
if ($SelfTest) {
    $dir = Join-Path $env:TEMP ([guid]::NewGuid().ToString())
} else {
    if (!(Get-Command gh.exe -ErrorAction SilentlyContinue)) {
        throw 'Instal GitHub CLI dengan winget install -e --id GitHub.cli lalu buka PowerShell baru.'
    }
    gh.exe auth status --hostname github.com
    if ($LASTEXITCODE -ne 0) {
        gh.exe auth login --hostname github.com --web --git-protocol https --skip-ssh-key
        if ($LASTEXITCODE -ne 0) { throw 'Login GitHub gagal.' }
    }
    $names = gh.exe secret list -R $repo --json name --jq '.[].name'
    if ($LASTEXITCODE -ne 0) { throw 'Tidak dapat memeriksa izin GitHub Secrets.' }
    if ($names -contains 'SCNDOC_SIGNING') {
        Write-Host 'Kunci sudah terpasang. Tidak ada perubahan.'
        return
    }
    $tags = gh.exe release list -R $repo --limit 1 --json tagName --jq '.[].tagName'
    if ($LASTEXITCODE -ne 0) { throw 'Gagal memeriksa rilis sebelumnya.' }
    if ($tags -and !(Test-Path (Join-Path $dir 'app.p12'))) {
        throw 'Rilis sudah ada. Pulihkan kunci asli sebelum melanjutkan.'
    }
}
$tool = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\keytool.exe'
if (!(Test-Path $tool) -and $env:JAVA_HOME) {
    $tool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
}
if (!(Test-Path $tool)) {
    $tool = (Get-Command keytool.exe -ErrorAction SilentlyContinue).Source
    if (!$tool) { throw 'Instal JDK 17 dengan winget install -e --id Microsoft.OpenJDK.17 lalu buka PowerShell baru.' }
}
try {
    [void][IO.Directory]::CreateDirectory($dir)
    $key = Join-Path $dir 'app.p12'
    $passFile = Join-Path $dir 'password'
    if (!(Test-Path $key) -and !(Test-Path $passFile)) {
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        [IO.File]::WriteAllText($passFile, [BitConverter]::ToString($bytes).Replace('-',''), [Text.Encoding]::ASCII)
        & $tool -genkeypair -alias scndoc -keystore $key -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 15000 '-storepass:file' $passFile -dname 'CN=scndoc'
        if ($LASTEXITCODE -ne 0) { throw 'Gagal membuat kunci.' }
    }
    if (!(Test-Path $key) -or !(Test-Path $passFile)) { throw "Berkas kunci tidak lengkap di $dir. Pulihkan cadangan." }
    & $tool -list -alias scndoc -keystore $key '-storepass:file' $passFile | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Kunci tidak valid.' }
    $payload = [IO.File]::ReadAllText($passFile).Trim() + ':' + [Convert]::ToBase64String([IO.File]::ReadAllBytes($key))
    if ($SelfTest) {
        if ($payload -notmatch '^[A-F0-9]{64}:[A-Za-z0-9+/=]+$') { throw 'Format tidak valid.' }
        Write-Host 'Self-test OK'
        return
    }
    $payload | gh.exe secret set SCNDOC_SIGNING -R $repo
    if ($LASTEXITCODE -ne 0) { throw 'Gagal menyimpan GitHub Secret.' }
    Write-Host "Cadangkan folder ini secara terenkripsi dan jangan bagikan isinya: $dir"
    gh.exe workflow run android.yml --ref main -R $repo
    if ($LASTEXITCODE -ne 0) { throw 'Kunci tersimpan. Jalankan Android debug melalui Actions > Run workflow.' }
    Write-Host 'Rilis sedang dibangun. Buka https://github.com/yohandeku32/scndoc/releases/latest'
} finally {
    $payload = $null
    if ($SelfTest -and (Test-Path $dir)) { Remove-Item -LiteralPath $dir -Recurse -Force }
}
