from pathlib import Path
import sys, json, urllib.request, urllib.error
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'app/src/main/python'))
import preview
data={'index.html':'<p>Merhaba</p>', 'js/app.js':'console.log(42)', '.env':'TEST', 'file.py':'print(42)'}
url=preview.start(json.dumps(data),'index.html')
base=url.rsplit('/',1)[0]+'/'
try:
    for name in ['index.html','js/app.js']:
        with urllib.request.urlopen(base+name, timeout=3) as f:
            assert f.status==200 and f.read().decode()==data[name]
    for u in [base+'.env',base+'file.py',base+'../index.html',base+'%2e%2e/index.html',base.split('/',3)[0]+'//'+base.split('/')[2]+'/index.html']:
        try:urllib.request.urlopen(u)
        except urllib.error.HTTPError as e:assert e.code==404
        else:raise AssertionError(u)
    print('Python loopback HTTP content, assets, path isolation and access checks OK')
finally:preview.stop()
