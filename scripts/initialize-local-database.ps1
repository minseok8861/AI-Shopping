<#
.SYNOPSIS
Back up and initialize the schema of an existing local PostgreSQL database.
.DESCRIPTION
Uses libpq authentication (PGPASSFILE, pgpass.conf or PGPASSWORD). The database and
role must already exist. Only -ReplaceCatalog removes product data. Members remain.
#>
[CmdletBinding()]
param(
    [ValidateSet('localhost', '127.0.0.1', '::1')]
    [string]$DatabaseHost = 'localhost',
    [ValidateRange(1, 65535)]
    [int]$Port = 5432,
    [ValidatePattern('^ai_shopping_local(_[a-z0-9_]+)?$')]
    [string]$Database = 'ai_shopping_local',
    [string]$Username = 'ai_shopping_local',
    [string]$PostgresBin = 'C:\Program Files\PostgreSQL\17\bin',
    [switch]$ReplaceCatalog
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$workspaceRoot = Split-Path -Parent $PSScriptRoot
$psql = Join-Path $PostgresBin 'psql.exe'
$pgDump = Join-Path $PostgresBin 'pg_dump.exe'
$pgRestore = Join-Path $PostgresBin 'pg_restore.exe'
foreach ($executable in @($psql, $pgDump, $pgRestore)) {
    if (-not (Test-Path -LiteralPath $executable -PathType Leaf)) {
        throw "PostgreSQL executable not found: $executable. Set -PostgresBin to your installation's bin directory."
    }
}

$connection = @('--host', $DatabaseHost, '--port', "$Port", '--username', $Username, '--dbname', $Database, '--no-password')
Write-Host "Initializing ${DatabaseHost}:${Port}/$Database as $Username"
& $psql @connection --no-psqlrc --set=ON_ERROR_STOP=1 --command='SELECT current_database(), current_user;'
if ($LASTEXITCODE -ne 0) { throw 'Connection failed. Check the existing database, role and libpq password settings.' }

$backupDirectory = Join-Path $workspaceRoot '.runtime/backups'
[System.IO.Directory]::CreateDirectory($backupDirectory) | Out-Null
$backupName = '{0}-{1}-{2}.dump' -f $Database, (Get-Date -Format 'yyyyMMdd-HHmmss'), ([guid]::NewGuid().ToString('N').Substring(0, 8))
$backupPath = Join-Path $backupDirectory $backupName
& $pgDump @connection --format=custom --no-owner --no-acl --file=$backupPath
if ($LASTEXITCODE -ne 0) { throw 'Backup failed. No schema changes were made.' }
& $pgRestore --list $backupPath | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Backup archive validation failed. No schema changes were made.' }
Write-Host "Backup: $backupPath"

$replaceValue = if ($ReplaceCatalog) { 'true' } else { 'false' }
$schemaPath = Join-Path $workspaceRoot 'sql/initialize_local.sql'
& $psql @connection --no-psqlrc --set=ON_ERROR_STOP=1 "--set=replace_catalog=$replaceValue" --single-transaction --file=$schemaPath
if ($LASTEXITCODE -ne 0) { throw "Schema initialization failed and was rolled back. Backup: $backupPath" }

Write-Host 'Schema ready. Member data is preserved. Catalog seed data and images are added in step 4.'
