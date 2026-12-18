$ErrorActionPreference = 'Stop'
$secret = Read-Host 'Local PostgreSQL password for postgres' -AsSecureString
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
$previous = $env:DB_PASSWORD
Push-Location $PSScriptRoot
try {
    $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    & (Join-Path $PSScriptRoot 'mvnw.cmd') 'javafx:run'
    if ($LASTEXITCODE -ne 0) { throw 'The application failed to start. Check the Maven output.' }
} finally {
    $env:DB_PASSWORD = $previous
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    $secret.Dispose()
    Pop-Location
}
