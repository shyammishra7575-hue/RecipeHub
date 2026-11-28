#!/usr/bin/env bash
# End-to-end smoke test against a running RecipeHub (default http://localhost:3000).
# Exercises the real stack through Nginx: SPA, security headers, CSRF, auth cookies, recipes,
# ownership/visibility rules, favorites, AI fallback, admin protection and logout.
# Usage: ./scripts/smoke-test.sh [base-url]        Requires: bash, curl.
# It creates one throwaway user and recipe (the recipe is deleted at the end).
set -uo pipefail
BASE="${1:-${BASE_URL:-http://localhost:3000}}"
API="$BASE/api/v1"
JAR="$(mktemp)"; ANON="$(mktemp)"; BODY="$(mktemp)"; HDRS="$(mktemp)"
trap 'rm -f "$JAR" "$ANON" "$BODY" "$HDRS"' EXIT
pass=0; fail=0

ok()   { pass=$((pass+1)); printf '  \033[32mPASS\033[0m %s\n' "$1"; }
bad()  { fail=$((fail+1)); printf '  \033[31mFAIL\033[0m %s\n' "$1"; [ -n "${2:-}" ] && printf '       %s\n' "$2"; }
xsrf() { awk '$6=="XSRF-TOKEN"{print $7}' "$1" | tail -1; }
# req <jar> <method> <path> [json-body] -> sets $code, body in $BODY, headers in $HDRS
req() {
  local jar="$1" method="$2" url="$3" data="${4:-}"; local args=(-s -o "$BODY" -D "$HDRS" -w '%{http_code}' -b "$jar" -c "$jar" -X "$method")
  if [ "$method" != GET ]; then args+=(-H "X-XSRF-TOKEN: $(xsrf "$jar")"); fi
  if [ -n "$data" ]; then args+=(-H 'Content-Type: application/json' --data "$data"); fi
  code="$(curl "${args[@]}" "$url")"
}
expect() { # expect <code> <label>
  if [ "$code" = "$1" ]; then ok "$2"; else bad "$2" "expected HTTP $1, got $code: $(head -c 200 "$BODY")"; fi
}

echo "RecipeHub smoke test -> $BASE"

echo "Frontend"
req "$ANON" GET "$BASE/healthz"; expect 200 "Nginx health endpoint"
req "$ANON" GET "$BASE/"; expect 200 "Home page served"
grep -qi '<div id="root">' "$BODY" && ok "SPA shell present" || bad "SPA shell present"
grep -qi 'content-security-policy' "$HDRS" && ok "Content-Security-Policy header" || bad "Content-Security-Policy header"
grep -qi 'x-frame-options: DENY' "$HDRS" && ok "X-Frame-Options header" || bad "X-Frame-Options header"
req "$ANON" GET "$BASE/recipes/some/deep-link"; expect 200 "Deep links fall back to the SPA"
req "$ANON" GET "$BASE/images/seed/pasta.svg"; expect 200 "Bundled seed image served"

echo "Public API"
req "$ANON" GET "$BASE/actuator/health"; grep -q '"status"' "$BODY" && bad "Actuator is not exposed through Nginx" "$(head -c 120 "$BODY")" || ok "Actuator is not exposed through Nginx"
req "$ANON" GET "$API/recipes?size=1"; expect 200 "Recipe search"
total="$(grep -o '"totalElements":[0-9]*' "$BODY" | cut -d: -f2)"
[ "${total:-0}" -ge 1 ] && ok "Search returns data ($total published recipes)" || bad "Search returns data" "totalElements=${total:-?} (is APP_SEED_ENABLED=true?)"
req "$ANON" GET "$API/recipes?q=pasta&diet=VEGETARIAN&maxMinutes=60&sort=RATING"; expect 200 "Combined filters accepted"
req "$ANON" GET "$API/recipes?sort=NOT_A_SORT"; expect 400 "Invalid filter value rejected"
req "$ANON" GET "$API/meta/categories"; expect 200 "Category counts"
req "$ANON" GET "$API/ai/status"; expect 200 "AI status is public"
req "$ANON" GET "$API/auth/me"; expect 401 "Anonymous /auth/me is 401"
grep -q 'Exception\|at com\.' "$BODY" && bad "Errors do not leak stack traces" || ok "Errors do not leak stack traces"

echo "CSRF and auth"
code="$(curl -s -o "$BODY" -w '%{http_code}' -X POST -H 'Content-Type: application/json' --data '{"email":"x@y.z","password":"x"}' "$API/auth/login")"
expect 403 "POST without CSRF token is rejected"
req "$JAR" GET "$API/auth/csrf"; [ -n "$(xsrf "$JAR")" ] && ok "CSRF cookie issued" || bad "CSRF cookie issued"
email="smoke-$(date +%s)-$RANDOM@example.com"
req "$JAR" POST "$API/auth/register" "{\"email\":\"$email\",\"displayName\":\"Smoke Tester\",\"password\":\"SmokeTest123!\",\"confirmPassword\":\"SmokeTest123!\"}"
expect 201 "Register a new user"
grep -i 'set-cookie: rh_access=' "$HDRS" | grep -qi 'httponly' && ok "Access cookie is HttpOnly" || bad "Access cookie is HttpOnly"
grep -qi 'rh_access\|rh_refresh' "$BODY" && bad "Tokens are not in the response body" || ok "Tokens are not in the response body"
req "$JAR" GET "$API/auth/me"; expect 200 "Session works after register"
req "$JAR" POST "$API/auth/refresh"; expect 200 "Refresh token rotates"

echo "Recipes and ownership"
recipe='{"title":"Smoke Test Soup","description":"A recipe created by the smoke test.","cuisine":"OTHER","category":"SOUP","prepMinutes":5,"cookMinutes":10,"difficulty":"EASY","servings":2,"dietaryTags":["VEGAN"],"ingredients":[{"name":"water","quantity":1,"unit":"l"},{"name":"carrot","quantity":2}],"instructions":["Chop the carrots.","Simmer for 10 minutes."],"status":"DRAFT"}'
req "$JAR" POST "$API/recipes" "$recipe"; expect 201 "Create a draft recipe"
rid="$(sed -E 's/^\{"id":([0-9]+).*/\1/' "$BODY")"
case "$rid" in ''|*[!0-9]*) bad "Recipe id returned" "$(head -c 120 "$BODY")"; rid=0;; *) ok "Recipe id returned ($rid)";; esac
req "$ANON" GET "$API/recipes/$rid"; expect 404 "Drafts are hidden from other users"
req "$JAR" POST "$API/recipes/$rid/publish"; expect 200 "Publish the recipe"
req "$ANON" GET "$API/recipes/$rid"; expect 200 "Published recipe is public"
req "$JAR" PUT "$API/recipes/$rid/favorite"; expect 200 "Favorite a recipe"
grep -q '"favorited":true' "$BODY" && ok "Favorite state saved" || bad "Favorite state saved"
req "$JAR" GET "$API/recipes/1"; seed_owner_check="$code"
req "$JAR" DELETE "$API/recipes/1"
if [ "$seed_owner_check" = 200 ]; then expect 403 "Cannot delete someone else's recipe"; fi

echo "AI assistant"
req "$JAR" POST "$API/ai/suggestions" '{"mode":"INGREDIENTS","ingredients":["tomato","pasta"],"engine":"RULE_BASED"}'
expect 200 "Rule-based suggestions"
grep -q '"engine":"RULE_BASED"' "$BODY" && ok "Response is labelled RULE_BASED" || bad "Response is labelled RULE_BASED"
grep -q '"disclaimer"' "$BODY" && ok "Response carries a disclaimer" || bad "Response carries a disclaimer"

echo "Admin protection"
req "$JAR" GET "$API/admin/stats"; expect 403 "Regular user cannot reach admin API"
req "$ANON" GET "$API/admin/stats"; expect 401 "Anonymous user cannot reach admin API"

echo "Cleanup"
req "$JAR" DELETE "$API/recipes/$rid"; expect 204 "Delete own recipe"
req "$JAR" POST "$API/auth/logout"; expect 204 "Logout"
req "$JAR" GET "$API/auth/me"; expect 401 "Session ended after logout"

echo
echo "Passed: $pass   Failed: $fail"
[ "$fail" -eq 0 ]
