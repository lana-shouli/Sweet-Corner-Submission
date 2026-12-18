$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
foreach ($command in @('psql', 'createdb')) {
    if (!(Get-Command $command -ErrorAction SilentlyContinue)) {
        throw "$command was not found. Add the PostgreSQL 18 bin directory to PATH."
    }
}
$secret = Read-Host 'Local PostgreSQL password for postgres' -AsSecureString
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
$previous = $env:PGPASSWORD
try {
    $env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    $exists = & psql -X -h localhost -U postgres -d postgres -tA -v ON_ERROR_STOP=1 -c "SELECT 1 FROM pg_database WHERE datname = 'Sweet_Corner';"
    if ($LASTEXITCODE -ne 0) { throw 'Could not connect to PostgreSQL.' }
    if (($exists -join '').Trim() -eq '1') {
        throw 'Sweet_Corner already exists. No changes were made. Use a new empty database or restore manually.'
    }
    & createdb -h localhost -U postgres 'Sweet_Corner'
    if ($LASTEXITCODE -ne 0) { throw 'Database creation failed.' }
    & psql -X -h localhost -U postgres -d 'Sweet_Corner' -v ON_ERROR_STOP=1 --single-transaction -f (Join-Path $project 'database\Sweet_Corner.sql')
    if ($LASTEXITCODE -ne 0) { throw 'Restore failed. The newly created database may still exist; inspect it before retrying.' }
    Write-Host 'Sweet_Corner restored successfully.'
} finally {
    $env:PGPASSWORD = $previous
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    $secret.Dispose()
}
