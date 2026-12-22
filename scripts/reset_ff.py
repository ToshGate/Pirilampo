"""Recreates the demo Firefly III: empty SQLite, user demo@exemplo.pt, new token in /tmp/fftoken, seed.py data."""
import http.cookiejar, json, os, re, subprocess, sys, time, urllib.parse, urllib.request

URL = "http://localhost:8080"
subprocess.run(["docker", "stop", "ff"], check=True, capture_output=True)
open(os.environ.get("FF_DB", "/tmp/ffdb/database.sqlite"), "wb").close()
subprocess.run(["docker", "start", "ff"], check=True, capture_output=True)
time.sleep(5)
subprocess.run(["docker", "exec", "-u", "0", "ff", "sh", "-c",
                'grep -rln "\\[::\\]" /etc/nginx 2>/dev/null | xargs -r sed -i "/listen \\[::\\]/d"; nginx -s reload 2>/dev/null'])

jar = http.cookiejar.CookieJar()
web = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
for _ in range(60):
    try:
        page = web.open(URL + "/register", timeout=10).read().decode()
        if "_token" in page: break
    except Exception: pass
    time.sleep(3)
# A fresh database has no Passport client for personal access tokens.
subprocess.run(["docker", "exec", "ff", "php", "artisan", "passport:client", "--personal", "--name=Personal", "--provider=users", "--no-interaction"], check=True, capture_output=True)
csrf = re.search(r'name="_token" value="([^"]+)"', page).group(1)
form = urllib.parse.urlencode({"_token": csrf, "email": "demo@exemplo.pt", "password": "Pirilampo-demo-2026!", "password_confirmation": "Pirilampo-demo-2026!"}).encode()
web.open(URL + "/register", form, timeout=60).read()

page = web.open(URL + "/profile", timeout=30).read().decode()
csrf = re.search(r'<meta name="csrf-token" content="([^"]+)"', page).group(1)
xsrf = urllib.parse.unquote(next(c.value for c in jar if c.name == "XSRF-TOKEN"))
req = urllib.request.Request(URL + "/oauth/personal-access-tokens", json.dumps({"name": "testes", "scopes": []}).encode(),
                             {"Content-Type": "application/json", "Accept": "application/json", "X-CSRF-TOKEN": csrf, "X-XSRF-TOKEN": xsrf, "X-Requested-With": "XMLHttpRequest"})
token = json.loads(web.open(req, timeout=60).read())["accessToken"]
open("/tmp/fftoken", "w").write(token)
subprocess.run([sys.executable, os.path.join(os.path.dirname(os.path.abspath(__file__)), "seed.py"), URL, token], check=True)
print("pronto")
