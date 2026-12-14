# Windows PowerShell 5.1 and PowerShell 7. Only reads the original PKCS12.
[CmdletBinding()]
param(
    [string]$KeyPath = (Join-Path $HOME 'key\key'),
    [switch]$SelfTest
)
$ErrorActionPreference = 'Stop'
$repo = 'yohandeku32/scndoc'
$expected = 'AB964693445E24791FDA2628EFAA3EB9B5DEEB2D9C8195A1C8224FAB9D5E88D1'
$tool = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\keytool.exe'
if (!(Test-Path $tool) -and $env:JAVA_HOME) { $tool = Join-Path $env:JAVA_HOME 'bin\keytool.exe' }
if (!(Test-Path $tool)) { $tool = (Get-Command keytool.exe).Source }
if (!$SelfTest) {
    if (!(Test-Path -LiteralPath $KeyPath -PathType Leaf)) { throw "Keystore tidak ditemukan: $KeyPath" }
    $gh = Join-Path $env:ProgramFiles 'GitHub CLI\gh.exe'
    if (!(Test-Path $gh)) { $gh = (Get-Command gh.exe -ErrorAction SilentlyContinue).Source }
    if (!$gh) { throw 'Instal GitHub CLI: winget install -e --id GitHub.cli --source winget' }
    & $gh auth status --hostname github.com
    if ($LASTEXITCODE -ne 0) {
        & $gh auth login --hostname github.com --web --git-protocol https
        if ($LASTEXITCODE -ne 0) { throw 'Login GitHub gagal.' }
    }
    $login = & $gh api user --hostname github.com --jq '.login'
    if ($LASTEXITCODE -ne 0 -or $login -ne 'yohandeku32') { throw 'Pilih akun yohandeku32 di GitHub CLI.' }
}
$tempDir = Join-Path $env:TEMP ("scndoc test " + [guid]::NewGuid().ToString())
[void][IO.Directory]::CreateDirectory($tempDir)
$copy = Join-Path $tempDir 'release.p12'
$cert = Join-Path $tempDir 'release.der'
try {
    if ($SelfTest) {
        $KeyPath = Join-Path $tempDir 'key'
        $env:SCNDOC_TEST_PASS = 'Dummy:local!2026'
        & $tool -genkeypair -alias scndoc -keystore $KeyPath -storetype PKCS12 -keyalg RSA -validity 2 '-storepass:env' SCNDOC_TEST_PASS -dname 'CN=Test'
        if ($LASTEXITCODE -ne 0) { throw 'Test fixture failed.' }
        $srcCert = Join-Path $tempDir 'source.der'
        & $tool -exportcert -alias scndoc -keystore $KeyPath '-storepass:env' SCNDOC_TEST_PASS -file $srcCert
        if ($LASTEXITCODE -ne 0) { throw 'Test certificate failed.' }
        $expected = (Get-FileHash -Algorithm SHA256 -LiteralPath $srcCert).Hash
    }
    $fingerprint = (Get-FileHash -LiteralPath $KeyPath -Algorithm SHA256).Hash
    $random = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($random) } finally { $rng.Dispose() }
    $env:SCNDOC_COPY_PASS = [BitConverter]::ToString($random).Replace('-','')
    $params = @('-importkeystore','-srckeystore',$KeyPath,'-srcstoretype','PKCS12','-srcalias','scndoc','-destkeystore',$copy,'-deststoretype','PKCS12','-deststorepass:env','SCNDOC_COPY_PASS','-destkeypass:env','SCNDOC_COPY_PASS','-noprompt')
    if ($SelfTest) { $params += @('-srcstorepass:env','SCNDOC_TEST_PASS') }
    else { Write-Host 'Masukkan password keystore asli saat keytool meminta source keystore password.' }
    & $tool @params
    if ($LASTEXITCODE -ne 0) { throw 'Gagal membuka kunci scndoc. Secret belum diubah.' }
    & $tool -exportcert -keystore $copy -storetype PKCS12 '-storepass:env' SCNDOC_COPY_PASS -alias scndoc -file $cert
    if ($LASTEXITCODE -ne 0 -or (Get-FileHash -LiteralPath $cert -Algorithm SHA256).Hash -ne $expected) { throw 'Sertifikat berbeda. Secret belum diubah.' }
    if ((Get-FileHash -LiteralPath $KeyPath -Algorithm SHA256).Hash -ne $fingerprint) { throw 'Berkas asli berubah.' }
    $payload = $env:SCNDOC_COPY_PASS + ':' + [Convert]::ToBase64String([IO.File]::ReadAllBytes($copy))
    if ($payload -notmatch '^[A-F0-9]{64}:[A-Za-z0-9+/=]+$' -or $payload.Length -gt 48000) { throw 'Format salinan tidak valid.' }
    Remove-Item Env:SCNDOC_COPY_PASS
    if ($SelfTest) { Write-Host 'Signing copy verified'; return }
    Write-Host 'Sertifikat cocok. Mengganti SCNDOC_SIGNING pada yohandeku32/scndoc.'
    $payload | & $gh secret set SCNDOC_SIGNING -R $repo
    if ($LASTEXITCODE -ne 0) { throw 'GitHub gagal menyimpan Secret.' }
    & $gh workflow run android.yml --ref main -R $repo
    if ($LASTEXITCODE -ne 0) { throw 'Secret tersimpan. Jalankan Android debug dari Actions.' }
    Write-Host 'Build dimulai. Periksa https://github.com/yohandeku32/scndoc/actions'
} finally {
    $payload = $null
    Remove-Item Env:SCNDOC_COPY_PASS -ErrorAction SilentlyContinue
    if ($SelfTest) { Remove-Item Env:SCNDOC_TEST_PASS -ErrorAction SilentlyContinue }
    Remove-Item -LiteralPath $tempDir -Recurse -Force
}
