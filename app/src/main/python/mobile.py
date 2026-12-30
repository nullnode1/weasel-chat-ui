"""Android adapter for Weasel's research registry. All actions run off the UI thread."""
import json, ipaddress, socket, os
from pathlib import Path
from tools import registry, common
from core import security, sites

# Data in APK assets need not have ordinary filesystem paths.
def configure(catalog, reports):
    records = json.loads(catalog)
    sites._CACHE = {entry["_file"][:-5]:entry for entry in records}
    sites._LOADED = True
    security.REPORTS_DIR = Path(reports)

security.ALLOWED_SCHEMES = ("https",)
common.TIMEOUT = 7
# Check the address actually used by the Python HTTP client after DNS resolution.
_connect = socket.socket.connect
def guarded(self, addr):
    if self.family in (socket.AF_INET, socket.AF_INET6):
        ip = ipaddress.ip_address(addr[0].split("%")[0])
        if addr[1] != 443 or not security._is_public_ip(ip):
            raise OSError("Only public HTTPS addresses are allowed")
    return _connect(self, addr)
socket.socket.connect = guarded

TOOLS = ("web_search", "smart_search", "read_page", "search_site",
         "wikipedia", "extract_links", "archive_lookup", "file_search",
         "forum_search", "topic_hunt", "sitemap", "snapshot_page", "save_report")
def execute(name, payload):
    if name not in TOOLS:
        raise ValueError("Unavailable")
    args = json.loads(payload)
    if name == "smart_search":
        args["try_browser"] = False
    if name == "forum_search":
        args["max_forums"] = min(int(args.get("max_forums",3)),4)
    if name == "sitemap":
        args["max_sitemaps"] = 2
    if name in ("web_search","smart_search","search_site"):
        args["count"] = max(1,min(int(args.get("count",6)),10))
    if name == "wikipedia" and args.get("lang") not in ('tr', 'en', 'de', 'fr', 'es', 'it', 'pt', 'nl', 'pl', 'ru', 'uk', 'ar', 'fa', 'hi', 'ja', 'zh', 'ko', 'az', 'sv', 'id'):
        args["lang"]="tr"
    if name == "save_report":
        return registry.execute(name,args)
    return security.sanitize_tool_result(registry.execute(name,args),50000 if name=="read_page" else 6500)

# Android Storage Access Framework handles user-approved report destinations.
# Keep generated Markdown in memory until the native picker returns.
def render(name,payload):
    from tools import page_snapshot, save_report
    module={"save_report":save_report,"snapshot_page":page_snapshot}[name]
    previous=module.safe_write_report
    content=[]
    def collect(filename,body):
        content.append(body)
        return "Weasel.md"
    try:
        module.safe_write_report=collect
        module.run(json.loads(payload))
    finally:
        module.safe_write_report=previous
    return content[0] if content else ""

def markdown_image(url):
    """Fetch only bounded public HTTPS images, without chat credentials."""
    if len(url) > 2048 or not url.startswith("https://") or not security.is_safe_url(url)[0]:
        return b""
    result = common._request_following_safe_redirects("GET", url, {
            "User-Agent": "WeaselUI/1.0.2", "Accept": "image/*"
    }, None, 7, max_hops=3)
    if result is None:
        return b""
    with result as response:
        if response.status_code != 200:
            return b""
        mime = response.headers.get("Content-Type", "").split(";")[0].lower().strip()
        if mime not in ("image/png", "image/jpeg", "image/webp", "image/gif", "image/svg+xml", "image/bmp"):
            return b""
        limit = 160000 if mime == "image/svg+xml" else 6 * 1024 * 1024
        data = response.raw.read(limit + 1, decode_content=True)
        return data if len(data) <= limit else b""
