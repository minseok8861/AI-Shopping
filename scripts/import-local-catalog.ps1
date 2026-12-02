<#
.SYNOPSIS
Validate image hashes, back up the local DB and import the supplied catalog.
.DESCRIPTION
Uses libpq authentication, like initialize-local-database.ps1. Existing prices and
stock are preserved. Use -UpdateImageUrls to explicitly change existing image URLs.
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
    [string]$PythonExecutable = 'python',
    [string]$ImageBaseUrl = 'http://localhost:8080/catalog53',
    [switch]$UpdateImageUrls
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$workspaceRoot = Split-Path -Parent $PSScriptRoot
$outputDirectory = Join-Path $workspaceRoot ('.runtime/catalog-imports/' + [guid]::NewGuid().ToString('N'))
& $PythonExecutable (Join-Path $PSScriptRoot 'prepare_catalog.py') --image-base-url $ImageBaseUrl --output-dir $outputDirectory
if ($LASTEXITCODE -ne 0) { throw 'Catalog validation failed. No database changes were made.' }

& "$PSScriptRoot/initialize-local-database.ps1" -DatabaseHost $DatabaseHost -Port $Port -Database $Database -Username $Username -PostgresBin $PostgresBin
$psql = Join-Path $PostgresBin 'psql.exe'
$connection = @('--host', $DatabaseHost, '--port', "$Port", '--username', $Username, '--dbname', $Database, '--no-password', '--no-psqlrc', '--set=ON_ERROR_STOP=1')
$seedFile = Join-Path $outputDirectory '02_seed_with_urls.sql'
& $psql @connection --file=$seedFile
if ($LASTEXITCODE -ne 0) { throw 'Catalog import failed; seed changes were rolled back.' }
if ($UpdateImageUrls) {
    $updateFile = Join-Path $outputDirectory '04_update_existing_image_urls.sql'
    & $psql @connection --file=$updateFile
    if ($LASTEXITCODE -ne 0) { throw 'URL update failed; URL changes were rolled back. The seed transaction completed earlier.' }
}
& $psql @connection --command='SELECT (SELECT count(*) FROM public.product) AS products, count(*) AS variants, sum(stock_quantity) AS total_stock, count(image_url) AS image_urls FROM public.product_variant;'
if ($LASTEXITCODE -ne 0) { throw 'Catalog count query failed.' }
Write-Host "Catalog import finished. Generated files: $outputDirectory"
