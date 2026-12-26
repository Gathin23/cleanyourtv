# Shared by install.ps1 and restore.ps1: finds the TV and talks to it through tools\tv.py. Changes nothing.
$OutputEncoding = New-Object System.Text.UTF8Encoding $false
$py = Join-Path $repo 'tools\venv\Scripts\python.exe'
if (-not (Test-Path -LiteralPath $py)) { throw 'run: py -3 -m venv tools\venv; tools\venv\Scripts\pip install -r tools\requirements.txt' }
if (-not $TvHost) { $TvHost = (Read-Host 'TV IP address (TV Settings > Network)').Trim() }
if (-not $TvHost) { throw 'No TV address. Nothing was changed.' }
$env:TV_HOST = $TvHost

function Invoke-Tv([string]$Command) {
    # Windows PowerShell turns redirected stderr into an error that 'Stop' would throw.
    $ErrorActionPreference = 'Continue'
    $out = @(& $py -I (Join-Path $repo 'tools\tv.py') $Command 2>$null)
    if ($LASTEXITCODE -ne 0) { throw 'The TV did not answer. Is it on, on this network, and is USB debugging on?' }
    $out
}

function Get-TvHome {
    "$(Invoke-Tv 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' | Select-Object -Last 1)".Trim()
}

$model = "$(Invoke-Tv 'getprop ro.product.model')".Trim()
Write-Host "TV: $model at $TvHost"
