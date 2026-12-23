# Run from a clean, reviewed checkout of the exact merged revision. The key
# and its passwords must be supplied by the owner's local signing environment.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidatePattern('^\d+\.\d+\.\d+$')][string]$Version,
    [Parameter(Mandatory)][ValidatePattern('^[a-f0-9]{40}$')][string]$Revision,
    [Parameter(Mandatory)][string]$OutputDirectory,
    [string]$Gradle = 'gradle',
    [switch]$Offline,
    [switch]$CheckOnly
)
$ErrorActionPreference = 'Stop'
$repo = 'vil3ntec-it/shop'
function Assert-ReviewedMain {
    $remote = gh api "repos/$repo/commits/main" --jq '.sha'
    $head = git rev-parse HEAD
    $dirty = git status --porcelain | Where-Object { $_ -notmatch '^\?\? android-native/(\.gradle|app/build|build)/$' }
    if ($LASTEXITCODE -ne 0 -or $dirty -or $head -ne $Revision -or $remote -ne $Revision) {
        throw 'Use the clean, reviewed main revision only.'
    }
}
Push-Location (Join-Path $PSScriptRoot '../..')
try {
    Assert-ReviewedMain
    $runs = gh api "repos/$repo/actions/runs?event=push&branch=main&head_sha=$Revision&per_page=100" | ConvertFrom-Json
    $env:SHOP_VERSION = $Version
    $env:TOHID_UPDATE_PUBLIC_KEY = gh variable get TOHID_UPDATE_PUBLIC_KEY -R $repo
    if (!$env:TOHID_UPDATE_PUBLIC_KEY) { throw 'Missing update verification pin' }
    $targets = foreach ($variant in @('preview', 'release')) {
        $preview = $variant -eq 'preview'
        $workflow = if ($preview) { 'tohid-native-preview' } else { 'tohid-native' }
        $run = @($runs.workflow_runs | Where-Object { $_.path -eq ".github/workflows/$workflow.yml" -and $_.head_sha -eq $Revision })
        if ($run.Count -ne 1 -or !$run[0].run_number) { throw "Expected one main build for $workflow" }
        $build = $run[0].run_number
        [pscustomobject]@{
            Variant = $variant
            Channel = if ($preview) { 'preview' } else { 'beta' }
            Tag = if ($preview) { 'tohid-native-preview' } else { 'tohid-native-beta' }
            Task = if ($preview) { 'assemblePreview' } else { 'assembleRelease' }
            Number = $build
            Asset = "pending-$variant-$Revision-$build.signed"
        }
    }
    if ($CheckOnly) { $targets; return }
    if (!$env:TOHID_KEYSTORE -or !$env:TOHID_KEYSTORE_PASSWORD -or !$env:TOHID_KEY_ALIAS) { throw 'Local distribution credentials required' }
    $out = (New-Item -ItemType Directory -Force -Path $OutputDirectory).FullName
    $options = @('--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx4608m -XX:MaxMetaspaceSize=900m -Dfile.encoding=UTF-8','-Pkotlin.compiler.execution.strategy=in-process')
    if ($Offline) { $options += '--offline' }
    foreach ($t in $targets) {
        Assert-ReviewedMain
        $env:SHOP_WORKSPACE_CHANNEL = $t.Channel
        $variant = $t.Variant
        $path = Join-Path $out $t.Asset
        Push-Location android-native
        try { & $Gradle @options $t.Task "-PbuildNumber=$($t.Number)" } finally { Pop-Location }
        if ($LASTEXITCODE -ne 0) { throw "Failed building $variant" }
        $apk = "android-native/app/build/outputs/apk/$variant/app-$variant.apk"
        $bt = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0'
        $cert = & "$bt/apksigner.bat" verify --print-certs $apk
        $identities = @($cert -match 'certificate SHA-256 digest:')
        if ($LASTEXITCODE -ne 0 -or $identities.Count -ne 1 -or $identities[0] -notmatch '^(?:Signer #1|V3\.0 Signer:) certificate SHA-256 digest: 031ccac4ec8477c50ba3168b1c5e08f00557c2110f88cbec79ae5ecc74aa3c0c$') { throw 'Unexpected signing certificate' }
        Assert-ReviewedMain
        Copy-Item -LiteralPath $apk -Destination $path
        gh release upload $t.Tag $path -R $repo
        if ($LASTEXITCODE -ne 0) { throw 'Staging failed. Never overwrite a pending APK without reviewing it.' }
        Write-Output "Staged $variant $Version ($Revision), awaiting the common publication gate."
    }
} finally { Pop-Location }
