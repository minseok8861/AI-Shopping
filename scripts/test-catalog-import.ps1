<#
.SYNOPSIS
Verify repeat imports, explicit URL updates and transactional identity checks.
.DESCRIPTION
Requires a local PostgreSQL role with CREATEDB permission and libpq authentication.
Uses only a new temporary database and drops it after verification.
#>
[CmdletBinding()]
param(
    [ValidateSet('localhost', '127.0.0.1', '::1')]
    [string]$DatabaseHost = 'localhost',
    [ValidateRange(1, 65535)]
    [int]$Port = 5432,
    [string]$Username = 'postgres',
    [string]$PostgresBin = 'C:\Program Files\PostgreSQL\17\bin',
    [string]$PythonExecutable = 'python'
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$workspaceRoot = Split-Path -Parent $PSScriptRoot
$psql = Join-Path $PostgresBin 'psql.exe'
$testDatabase = 'ai_shopping_local_import_' + [guid]::NewGuid().ToString('N').Substring(0, 12)
$testDirectory = Join-Path $workspaceRoot ".runtime/catalog-tests/$testDatabase"
[System.IO.Directory]::CreateDirectory($testDirectory) | Out-Null
$queryFile = Join-Path $testDirectory 'query.sql'
$created = $false
$importArguments = @{
    DatabaseHost = $DatabaseHost; Port = $Port; Username = $Username
    PostgresBin = $PostgresBin; PythonExecutable = $PythonExecutable; Database = $testDatabase
}

function Invoke-CatalogSql([string]$TargetDatabase, [string]$Sql) {
    [System.IO.File]::WriteAllText($queryFile, $Sql, [System.Text.UTF8Encoding]::new($false))
    $output = & $psql --host=$DatabaseHost --port=$Port --username=$Username --dbname=$TargetDatabase --no-password --no-psqlrc --quiet --tuples-only --no-align --set=ON_ERROR_STOP=1 --file=$queryFile
    if ($LASTEXITCODE -ne 0) { throw 'Catalog SQL verification failed.' }
    return ($output -join "`n").Trim()
}

function Assert-Catalog([string]$Expected, [string]$Sql) {
    if ((Invoke-CatalogSql $testDatabase $Sql) -ne $Expected) { throw 'Catalog database assertion failed.' }
}

try {
    Invoke-CatalogSql 'postgres' "CREATE DATABASE $testDatabase;" | Out-Null
    $created = $true
    & "$PSScriptRoot/import-local-catalog.ps1" @importArguments | Out-Host
    Assert-Catalog '50:53:530:53' "SELECT (SELECT count(*) FROM product)||':'||count(*)||':'||sum(stock_quantity)||':'||count(image_url) FROM product_variant;"
    Write-Host 'PASS: initial import creates 50 products, 53 options, stock 530 and 53 image URLs'

    Invoke-CatalogSql $testDatabase @'
INSERT INTO member(name,password,email) VALUES ('catalog-preserved','existing-hash','catalog@example.com');
UPDATE product SET price=12345 WHERE product_code='PRD-OUT001';
UPDATE product_variant SET stock_quantity=7 WHERE sku='OUT001';
'@ | Out-Null
    & "$PSScriptRoot/import-local-catalog.ps1" @importArguments -ImageBaseUrl 'http://localhost:18080/catalog53' | Out-Host
    Assert-Catalog '12345:7:http://localhost:8080/catalog53/OUT001.png' "SELECT p.price||':'||v.stock_quantity||':'||v.image_url FROM product p JOIN product_variant v ON v.product_id=p.id WHERE v.sku='OUT001';"
    Assert-Catalog '50:53' "SELECT (SELECT count(*) FROM product)||':'||count(*) FROM product_variant;"
    Assert-Catalog 'existing-hash' "SELECT password FROM member WHERE name='catalog-preserved';"
    Write-Host 'PASS: repeated import preserves modified prices, stock, URLs, members and row counts'

    & "$PSScriptRoot/import-local-catalog.ps1" @importArguments -ImageBaseUrl 'http://localhost:18080/catalog53' -UpdateImageUrls | Out-Host
    Assert-Catalog '53' "SELECT count(*) FROM product_variant WHERE image_url LIKE 'http://localhost:18080/catalog53/%';"
    Assert-Catalog '12345:7' "SELECT p.price||':'||v.stock_quantity FROM product p JOIN product_variant v ON v.product_id=p.id WHERE v.sku='OUT001';"
    Write-Host 'PASS: explicit URL update changes all 53 URLs without changing price or stock'

    Invoke-CatalogSql $testDatabase @'
UPDATE product_variant SET image_sha256=repeat('b',64) WHERE sku='OUT001';
DELETE FROM product_variant WHERE sku='OUT002';
DELETE FROM product WHERE product_code='PRD-OUT002';
'@ | Out-Null
    $failed = $false
    try {
        & "$PSScriptRoot/import-local-catalog.ps1" @importArguments | Out-Host
    } catch {
        $failed = $true
        Write-Host "Expected identity rejection: $($_.Exception.Message)"
    }
    if (-not $failed) { throw 'An identity mismatch must reject the import.' }
    Assert-Catalog '49:52:0' "SELECT (SELECT count(*) FROM product)||':'||count(*)||':'||(SELECT count(*) FROM product WHERE product_code='PRD-OUT002') FROM product_variant;"
    Assert-Catalog 'existing-hash' "SELECT password FROM member WHERE name='catalog-preserved';"
    Write-Host 'PASS: identity mismatch rolls back newly inserted catalog rows and preserves members'
} finally {
    if ($created) {
        if ($testDatabase -notmatch '^ai_shopping_local_import_[a-f0-9]{12}$') { throw 'Unexpected cleanup database name.' }
        Invoke-CatalogSql 'postgres' "DROP DATABASE $testDatabase;" | Out-Null
    }
}
