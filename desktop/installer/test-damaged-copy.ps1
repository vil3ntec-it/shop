# Run only in a disposable Windows test VM without any existing installation.
# Test damaged copies against an isolated sandbox in the current user's TEMP.
param([Parameter(Mandatory)][string]$Installer)
$ErrorActionPreference='Stop'
$source=(Resolve-Path -LiteralPath $Installer).Path
$t=Join-Path $env:TEMP ("karmod-copy-"+[Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory $t | Out-Null
function Invoke-TestInstall($exe,$dir){
  $argsList='/VERYSILENT /SUPPRESSMSGBOXES /NORESTART /NOLAUNCH /DIR="{0}" /LOG="{0}.log"' -f $dir
  $process=Start-Process -FilePath $exe -ArgumentList $argsList -PassThru -WindowStyle Hidden
  if(!$process.WaitForExit(120000)){ $process.Kill(); throw "Installer timed out" }
  return $process.ExitCode
}
$copy = "$t\Transfer copy.exe"
$target = "$t\existing"
New-Item -ItemType Directory -Force "$target\app" | Out-Null
Set-Content "$target\app\marker" 'untouched'
foreach ($damage in 'short','corrupt') {
  Copy-Item $source $copy -Force
  $stream = [IO.File]::OpenWrite($copy)
  try {
    if ($damage -eq 'short') { $stream.SetLength([long]($stream.Length * 0.7)) }
    else {
      $stream.Position = [long]($stream.Length / 2)
      $stream.Write([byte[]]::new(4096), 0, 4096)
    }
  } finally { $stream.Dispose() }
  if ((Invoke-TestInstall $copy $target) -eq 0 -or (Get-Content "$target\app\marker") -ne 'untouched') {
    throw "unsafe install from $damage copy"
  }
}
Remove-Item -LiteralPath $copy
Write-Host "Both damaged copies rejected."
