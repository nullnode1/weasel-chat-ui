from pathlib import Path
import tempfile, json,sys
base=Path(__file__).resolve().parents[1]/'app/src/main'
sys.path.insert(0,str(base/'python'))
import mobile as m
from tools import web_search
with tempfile.TemporaryDirectory() as d:
    m.configure((base/'assets/sites.json').read_text(),d)
    assert len(m.sites.load_sites())==152
    assert 'Report saved' in m.execute("save_report",'{"content":"Hello"}')
    assert '127.0.0.1' not in str(m.common.safe_get("https://127.0.0.1/"))
    web_search.search_registry.search_many=lambda *a: [dict(engine="fixture",results=[dict(title="Sample",url="https://example.org",snippet="Sample website")])]
    print(m.execute("web_search",'{"query":"Sample"}'))
    print("OK",len(m.TOOLS))
    assert "Hello" in m.render("save_report",'{"content":"Hello"}')
    from tools import page_snapshot
    page_snapshot.fetch_text=lambda url: ("<html><head><title>Title</title></head><body><article>"+"Kotlin sample text. "*80+"</article></body></html>",None)
    assert "Kotlin sample" in m.render("snapshot_page",'{"url":"https://example.org"}')
    assert "example.org" in m.execute("smart_search",'{"query":"Sample"}')
    assert "example.org" in m.execute("search_site",'{"query":"Sample","site":"example.org"}')
    assert not m.security.is_safe_url("http://example.org/")[0]
    assert not m.security.is_safe_url("https://127.0.0.1/")[0]
    print("report, snapshot, site, smart and public URL checks OK")
    assert not {"list_sites","site_url"}.intersection(m.TOOLS)
    from tools import page_reader
    assert not m.security.is_safe_url("https://user:pass@example.org/x")[0]
    assert not m.security.is_safe_url("https://example.org:8081/")[0]
    article = {"@graph":[{"headline":"Article test", "articleBody":"Article text. "*1700+"unique-last-line", "datePublished":"2026-12-26"}]}
    page_reader.fetch_text=lambda url: ('<script type="application/ld+json">'+json.dumps(article)+'</script><p>Enable JS</p>',None)
    out=m.execute("read_page",json.dumps({"url":"https://example.org/story","max_chars":48000}))
    assert "unique-last-line" in out and "2026-12-26" in out
    print("Long JSON-LD article and URL checks OK")
    rows="<main><table>"+"".join(f"<tr><td>City {i}</td><td>{i}</td></tr>" for i in range(60))+"</table></main>"
    page_reader.fetch_text=lambda url: (rows,None)
    assert "City 42 | 42" in m.execute("read_page",json.dumps({"url":"https://example.org/table"}))
    data={"props":{"pageProps":{"article":{"headline":"Testing","articleBody":"text "*25000+"latekeyword"+"data "*11000}}}}
    page_reader.fetch_text=lambda url: ('<script id="__NEXT_DATA__">'+json.dumps(data)+'</script>',None)
    result=m.execute("read_page",json.dumps({"url":"https://example.org/long","focus":"latekeyword","max_chars":48000}))
    assert "latekeyword" in result and len(result)<=50000
    providers=json.loads((base/'assets/providers.json').read_text())["providers"]
    assert [p for p in providers if p.startswith("ollama")]==["ollama"]
    assert all("qwen" not in p["name"].lower() for p in providers.values())
    from tools.search_engines import bing
    class Fixture:
        status_code=200
        text='<li class="b_algo"><h2><a href="https://example.org/t">Test <b>page</b> title</a></h2></li><div class="result"><a class="result__a" href="https://example.org/t">Test <b>page</b> title</a></div>'
    bing.safe_get=lambda *a,**kw:Fixture()
    for backend in [bing.Bing()]:
        assert backend.search("Test")[0]["title"]=="Test page title"
    print("Tables, long embedded text, provider names and result titles OK")

from tools.search_engines import bing
from types import SimpleNamespace
for invalid in ('https://127.0.0.1/a','https://user@host.com/a','https://test.local/a','https://test.org:99999/a'):
    assert not web_search._candidate_url(invalid)
assert web_search._candidate_url("https://example.org/path#heading")=="https://example.org/path"
bing.safe_get=lambda *a,**k:SimpleNamespace(status_code=200,text='<div id="b_captcha"></div>')
for engine in ("bing",):
    result=web_search.run(dict(query="sample",engine=engine))
    assert "anomaly" in result, result
print("Verification and link checks OK")

# Image previews accept public URLs and recognized image MIME types only.
assert m.markdown_image("https://127.0.0.1/photo.png")==b""
assert m.markdown_image("file:///tmp/image.png")==b""
from unittest.mock import patch, MagicMock
with patch.object(m.security, "is_safe_url", return_value=(True,"")), patch.object(m.common,"_request_following_safe_redirects") as fetch:
    response=MagicMock()
    fetch.return_value.__enter__.return_value=response
    response.status_code=200
    response.headers={"Content-Type":"image/png"}
    response.raw.read.return_value=b"PNG test bytes"
    assert m.markdown_image("https://example.org/photo.png")==b"PNG test bytes"
    response.headers={"Content-Type":"text/html"}
    assert m.markdown_image("https://example.org/photo.png")==b""
    response.headers={"Content-Type":"image/svg+xml"}
    response.raw.read.return_value=b"x"*160001
    assert m.markdown_image("https://example.org/chart.svg")==b""
print("Remote image policy, content type and size checks OK")
