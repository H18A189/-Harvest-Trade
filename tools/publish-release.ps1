param([Parameter(Mandatory=$true)][string]$Artifacts,[string]$Gh='gh',[string]$Repository='')
$ErrorActionPreference='Stop'
function Assert-Exit([string]$Action) { if($LASTEXITCODE -ne 0){throw "$Action failed (exit $LASTEXITCODE). No force push or history replacement will be attempted."} }
$project=Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $project
if(git status --porcelain){throw 'Commit and review all project changes before publication.'}
& $Gh auth status
Assert-Exit 'GitHub authentication'
if(!$Repository){
    $login=& $Gh api user --jq .login
    Assert-Exit 'GitHub identity'
    $repoCandidates=@((& $Gh repo list --limit 1000 --json nameWithOwner,name,isPrivate | ConvertFrom-Json) | Where-Object {$_.name -ieq 'HarvestTrade'})
    Assert-Exit 'Repository inventory'
    if($repoCandidates.Count -gt 1){throw 'Several HarvestTrade repositories exist. Specify the intended -Repository owner/HarvestTrade.'}
    if($repoCandidates.Count -eq 1){$Repository=$repoCandidates[0].nameWithOwner}else{$Repository="$login/HarvestTrade"}
}
$existing=& $Gh repo view $Repository --json nameWithOwner,isPrivate,url 2>$null
if($LASTEXITCODE -ne 0){
    # Distinguish a genuine 404 from denied access or a network error before creating anything.
    $lookup=& $Gh api "repos/$Repository" --include 2>&1 | Out-String
    if($lookup -notmatch '404'){throw 'Cannot verify repository absence; publication stopped without creating a duplicate.'}
    & $Gh repo create $Repository --private --description 'Атмосферный фермерский, кулинарный и экономический мод для Minecraft'
    Assert-Exit 'Private repository creation'
    $existing=& $Gh repo view $Repository --json nameWithOwner,isPrivate,url
    Assert-Exit 'Repository verification'
}
$metadata=$existing | ConvertFrom-Json
if(!$metadata.isPrivate){throw 'Target repository is not private. Nothing will be pushed.'}
$remote=git remote get-url origin 2>$null
if($LASTEXITCODE -eq 0){if($remote -notin @("https://github.com/$Repository.git","git@github.com:$Repository.git")){throw 'Existing origin differs; manual reconciliation required.'}}else{git remote add origin "https://github.com/$Repository.git";Assert-Exit 'Configure origin'}
# Push is deliberately fast-forward-only. Existing unrelated histories require review.
git push --set-upstream origin main
Assert-Exit 'Push main'
foreach($version in @('0.2.7-alpha','0.2.8-alpha','0.2.9-alpha','0.2.10-alpha','0.2.11-alpha')){
    $tag="v$version"
    git rev-parse --verify $tag | Out-Null
    Assert-Exit "Verify $tag"
    $tagVersion=git show "${tag}:gradle.properties" | Select-String -SimpleMatch "mod_version=$version"
    if(!$tagVersion){throw "Tag $tag does not contain the matching source version."}
    $jar=Join-Path $Artifacts "harvesttrade-$version.jar"
    $notes=Join-Path $Artifacts "release-$version.md"
    $checksums=Join-Path $Artifacts "harvesttrade-$version.jar.sha256"
    foreach($file in @($jar,$notes,$checksums)){if(!(Test-Path -LiteralPath $file)){throw "Missing reviewed release artifact: $file"}}
    $expected=(Get-Content -LiteralPath $checksums -Raw).Split(' ')[0].Trim()
    if((Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash -ine $expected){throw "Checksum mismatch: $jar"}
    git push origin $tag
    Assert-Exit "Push $tag"
    & $Gh release view $tag --repo $Repository --json tagName > $null 2>&1
    if($LASTEXITCODE -eq 0){Write-Output "Release $tag already exists; it will not be modified or replaced.";continue}
    & $Gh release create $tag $jar $checksums --repo $Repository --verify-tag --prerelease --title "Harvest & Trade $version" --notes-file $notes
    Assert-Exit "Create alpha release $tag"
}
& $Gh repo edit $Repository --default-branch main --description 'Атмосферный фермерский, кулинарный и экономический мод для Minecraft' --add-topic minecraft --add-topic forge --add-topic farming --add-topic cooking --add-topic economy --add-topic farmers-delight --add-topic create
Assert-Exit 'Repository presentation'
& $Gh repo view $Repository --json url,isPrivate,defaultBranchRef
& $Gh release view v0.2.11-alpha --repo $Repository --json url,tagName,isPrerelease,assets
Assert-Exit 'Published release verification'
Write-Output 'Download release assets into a separate temporary folder and compare SHA-256 before reporting publication complete.'
