$bl = Invoke-RestMethod "http://localhost:8080/api/public/blocklist"
Write-Host "Version: $($bl.version)"
Write-Host "Total domains: $($bl.domains.Count)"
$bl.domains | Format-Table -AutoSize