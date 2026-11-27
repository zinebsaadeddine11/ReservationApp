param(
    [string]$HostName = "localhost",
    [int]$Port = 5432,
    [string]$DatabaseUser = "postgres"
)

$ErrorActionPreference = "Stop"
$psql = Get-Command psql -ErrorAction SilentlyContinue
$createdb = Get-Command createdb -ErrorAction SilentlyContinue
if (-not $psql -or -not $createdb) {
    $defaultBin = "C:\Program Files\PostgreSQL\18\bin"
    if (Test-Path (Join-Path $defaultBin "psql.exe")) {
        $psql = Join-Path $defaultBin "psql.exe"
        $createdb = Join-Path $defaultBin "createdb.exe"
    } else {
        throw "psql et createdb sont introuvables. Installez PostgreSQL et ajoutez son dossier bin au PATH."
    }
}

$securePassword = Read-Host "Mot de passe PostgreSQL pour $DatabaseUser (aucun secret n'est stocké)" -AsSecureString
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    $exists = & $psql -h $HostName -p $Port -U $DatabaseUser -d postgres -w -tAc "SELECT 1 FROM pg_database WHERE datname = 'ReservationDB'"
    if ($LASTEXITCODE -ne 0) { throw "Connexion PostgreSQL impossible. Vérifiez le serveur, l'utilisateur et le mot de passe." }
    if (-not $exists.Trim()) {
        & $createdb -h $HostName -p $Port -U $DatabaseUser -w -T template0 ReservationDB
        if ($LASTEXITCODE -ne 0) { throw "La création de la base ReservationDB a échoué." }
    }
    & $psql -h $HostName -p $Port -U $DatabaseUser -d ReservationDB -w -1 -v ON_ERROR_STOP=1 -f (Join-Path $PSScriptRoot "..\db\schema.sql")
    if ($LASTEXITCODE -ne 0) { throw "L'initialisation du schéma PostgreSQL a échoué." }
    Write-Output "Base ReservationDB et tables initialisées."
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
}
