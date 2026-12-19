#requires -Version 7.0
<#
Copies one beta owner phrase to the Windows clipboard. The phrase is never printed.
Use the universal or any split APK from the same beta artifact.
#>
param(
    [string]$Apk,
    [ValidateSet('Pro', 'Free')][string]$Role,
    [switch]$Clear
)

$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'This utility requires Windows DPAPI.' }
if ($Clear) { Set-Clipboard -Value ' '; return }
if (-not $Apk -or -not $Role) { throw 'Specify -Apk and -Role, or use -Clear.' }
$keyPath = Join-Path $env:LOCALAPPDATA 'FinoraBetaOwner/private-key.dpapi'
if (-not (Test-Path -LiteralPath $keyPath)) { throw 'The Windows-protected owner key is unavailable for this user.' }
$zip = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Apk).Path)
$envelope = $null
try {
    foreach ($entry in $zip.Entries) {
        if ($entry.FullName -notmatch '^classes[0-9]*\.dex$') { continue }
        $inputStream = $entry.Open()
        $memory = [System.IO.MemoryStream]::new()
        try {
            $inputStream.CopyTo($memory)
            $contents = [System.Text.Encoding]::Latin1.GetString($memory.ToArray())
            $match = [regex]::Match($contents, 'FINORA_OWNER_V1:([A-Za-z0-9+/]{512})')
            if ($match.Success) { $envelope = $match.Groups[1].Value; break }
        } finally { $inputStream.Dispose(); $memory.Dispose() }
    }
} finally { $zip.Dispose() }
if (-not $envelope) { throw 'No beta owner envelope was found in this APK.' }
$privateBytes = [System.Security.Cryptography.ProtectedData]::Unprotect(
    [System.IO.File]::ReadAllBytes($keyPath), $null,
    [System.Security.Cryptography.DataProtectionScope]::CurrentUser
)
$rsa = [System.Security.Cryptography.RSA]::Create()
try {
    $bytesRead = 0
    $rsa.ImportPkcs8PrivateKey($privateBytes, [ref]$bytesRead)
    $plain = $rsa.Decrypt([Convert]::FromBase64String($envelope), [System.Security.Cryptography.RSAEncryptionPadding]::OaepSHA256)
    try {
        $lines = [System.Text.Encoding]::UTF8.GetString($plain).Split("`n")
        if ($lines.Length -ne 2) { throw 'Invalid owner envelope.' }
        Set-Clipboard -Value $lines[($(if ($Role -eq 'Pro') { 0 } else { 1 }))]
    } finally { [Array]::Clear($plain, 0, $plain.Length) }
} finally {
    [Array]::Clear($privateBytes, 0, $privateBytes.Length)
    $rsa.Dispose()
}
Write-Host "Owner $Role phrase copied to clipboard. Clear it after use."
