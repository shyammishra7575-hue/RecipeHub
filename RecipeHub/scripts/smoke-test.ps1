# End-to-end smoke test against a running RecipeHub (Windows PowerShell 5.1+ / PowerShell 7).
# Usage: .\scripts\smoke-test.ps1 [-BaseUrl http://localhost:3000]
# Creates one throwaway user and recipe (the recipe is deleted at the end).
param([string]$BaseUrl = 'http://localhost:3000')
$ErrorActionPreference = 'Stop'
$Api = "$BaseUrl/api/v1"
$script:pass = 0; $script:fail = 0
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$anon = New-Object Microsoft.PowerShell.Commands.WebRequestSession

function Check([bool]$cond, [string]$label, [string]$detail = '') {
  if ($cond) { $script:pass++; Write-Host "  PASS $label" -ForegroundColor Green }
  else { $script:fail++; Write-Host "  FAIL $label $detail" -ForegroundColor Red }
}
function Xsrf($s) { ($s.Cookies.GetCookies($BaseUrl) | Where-Object Name -eq 'XSRF-TOKEN').Value }
function Call($s, [string]$method, [string]$url, $body = $null) {
  $headers = @{}
  if ($method -ne 'GET') { $t = Xsrf $s; if ($t) { $headers['X-XSRF-TOKEN'] = $t } }
  $args = @{ Uri = $url; Method = $method; WebSession = $s; Headers = $headers; UseBasicParsing = $true }
  if ($null -ne $body) { $args.Body = ($body | ConvertTo-Json -Depth 6 -Compress); $args.ContentType = 'application/json' }
  try { $r = Invoke-WebRequest @args; return @{ Code = [int]$r.StatusCode; Body = $r.Content; Headers = $r.Headers } }
  catch {
    $resp = $_.Exception.Response
    if ($null -eq $resp) { throw }
    $text = ''
    if ($_.ErrorDetails -and $_.ErrorDetails.Message) { $text = $_.ErrorDetails.Message }
    return @{ Code = [int]$resp.StatusCode; Body = $text; Headers = @{} }
  }
}

Write-Host "RecipeHub smoke test -> $BaseUrl"
$r = Call $anon GET "$BaseUrl/healthz"; Check ($r.Code -eq 200) 'Nginx health endpoint'
$r = Call $anon GET "$BaseUrl/"; Check ($r.Code -eq 200 -and $r.Body -match 'id="root"') 'SPA shell served'
Check ([bool]$r.Headers['Content-Security-Policy']) 'Content-Security-Policy header'
$r = Call $anon GET "$BaseUrl/recipes/some/deep-link"; Check ($r.Code -eq 200) 'Deep links fall back to the SPA'
$r = Call $anon GET "$Api/recipes?size=1"; Check ($r.Code -eq 200) 'Recipe search'
$total = ($r.Body | ConvertFrom-Json).totalElements; Check ($total -ge 1) "Search returns data ($total recipes)"
$r = Call $anon GET "$Api/recipes?sort=NOT_A_SORT"; Check ($r.Code -eq 400) 'Invalid filter rejected'
$r = Call $anon GET "$Api/auth/me"; Check ($r.Code -eq 401) 'Anonymous /auth/me is 401'
$bare = New-Object Microsoft.PowerShell.Commands.WebRequestSession  # no cookies, so no CSRF header is sent
$r = Call $bare POST "$Api/auth/login" @{ email = 'x@y.z'; password = 'x' }; Check ($r.Code -eq 403) 'POST without CSRF token rejected'

$null = Call $session GET "$Api/auth/csrf"; Check ([bool](Xsrf $session)) 'CSRF cookie issued'
$email = "smoke-$([DateTimeOffset]::UtcNow.ToUnixTimeSeconds())-$(Get-Random)@example.com"
$r = Call $session POST "$Api/auth/register" @{ email = $email; displayName = 'Smoke Tester'; password = 'SmokeTest123!'; confirmPassword = 'SmokeTest123!' }
Check ($r.Code -eq 201) 'Register a new user' $r.Body
Check ($r.Body -notmatch 'rh_access|rh_refresh') 'Tokens are not in the response body'
$r = Call $session GET "$Api/auth/me"; Check ($r.Code -eq 200) 'Session works after register'

$recipe = @{ title = 'Smoke Test Soup PS'; description = 'A recipe created by the PowerShell smoke test.'; cuisine = 'OTHER'; category = 'SOUP'
  prepMinutes = 5; cookMinutes = 10; difficulty = 'EASY'; servings = 2; dietaryTags = @('VEGAN')
  ingredients = @(@{ name = 'water'; quantity = 1; unit = 'l' }); instructions = @('Boil the water.', 'Serve hot.'); status = 'DRAFT' }
$r = Call $session POST "$Api/recipes" $recipe; Check ($r.Code -eq 201) 'Create a draft recipe' $r.Body
$rid = ($r.Body | ConvertFrom-Json).id
$r = Call $anon GET "$Api/recipes/$rid"; Check ($r.Code -eq 404) 'Drafts are hidden from others'
$r = Call $session POST "$Api/recipes/$rid/publish"; Check ($r.Code -eq 200) 'Publish the recipe'
$r = Call $session PUT "$Api/recipes/$rid/favorite"; Check ($r.Code -eq 200 -and $r.Body -match '"favorited":true') 'Favorite a recipe'
$r = Call $session POST "$Api/ai/suggestions" @{ mode = 'INGREDIENTS'; ingredients = @('tomato', 'pasta'); engine = 'RULE_BASED' }
Check ($r.Code -eq 200 -and $r.Body -match '"engine":"RULE_BASED"') 'Rule-based AI suggestions are labelled'
$r = Call $session GET "$Api/admin/stats"; Check ($r.Code -eq 403) 'Regular user cannot reach admin API'
$r = Call $session DELETE "$Api/recipes/$rid"; Check ($r.Code -eq 204) 'Delete own recipe'
$r = Call $session POST "$Api/auth/logout"; Check ($r.Code -eq 204) 'Logout'
$r = Call $session GET "$Api/auth/me"; Check ($r.Code -eq 401) 'Session ended after logout'

Write-Host "`nPassed: $script:pass   Failed: $script:fail"
if ($script:fail -gt 0) { exit 1 }
