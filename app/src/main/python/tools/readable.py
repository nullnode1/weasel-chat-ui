"""Extract structured text and sampled passages without executing web scripts."""
import json
import re
from bs4 import BeautifulSoup

def field(obj,key):
    val=obj.get(key)
    return val.strip() if isinstance(val,str) else ""

def embedded(soup):
    best=("", "", "")
    for tag in soup.select('script[type="application/ld+json"],script#__NEXT_DATA__')[:24]:
        data=tag.string or ""
        if len(data)>1500000:
            continue
        try:
            root=json.loads(data)
        except (ValueError,RecursionError):
            continue
        stack=[root]
        for _ in range(180):
            if not stack:
                break
            obj=stack.pop()
            if isinstance(obj,list):
                stack.extend(reversed(obj[:100]))
            if not isinstance(obj,dict):
                continue
            for key in ("@graph","mainEntity","props","pageProps","article","post","story","data","news"):
                if key in obj:
                    stack.append(obj[key])
            body=field(obj,"articleBody")
            title=field(obj,"headline") or field(obj,"title")
            if not body and title:
                body=field(obj,"contentHtml") or field(obj,"body")
            if len(body)>max(100,len(best[1])):
                if re.search(r"<(?:p|div|br|li|h[1-6])\b",body,re.I):
                    doc=BeautifulSoup(body,"html.parser")
                    for n in doc.select("script,style"):
                        n.decompose()
                    body=doc.get_text(" ",strip=True)
                best=(title,body,field(obj,"datePublished") or field(obj,"publishedAt"))
    return best

def structured(soup):
    for n in soup.select('nav,aside,footer,form,script,style,svg,template,[hidden],[aria-hidden=true],[role=navigation],.advertisement,.related-posts,.cookie-banner'):
        n.decompose()
    root=soup.select_one('main,[role=main]') or soup.body or soup
    articles=root.select('article,[itemprop=articleBody]')
    if articles:
        longest=max(articles,key=lambda t:len(t.get_text()))
        if len(longest.get_text())>len(root.get_text())*.45:
            root=longest
    lines=[]
    seen=set()
    for n in root.select("h1,h2,h3,h4,p,li,pre,dt,dd,blockquote,tr,figcaption"):
        if n.find_parent(["pre","tr"]) or (n.name in ("li","dd","blockquote") and n.find(["li","p","pre","tr"])):
            continue
        if n.name=="tr":
            line=" | ".join(c.get_text(" ",strip=True) for c in n.find_all(["th","td"],recursive=False))
        elif n.name=="pre":
            line=n.get_text().strip()
        else:
            line=" ".join(n.get_text(" ",strip=True).split())
        if line and line not in seen:
            lines.append(line)
            seen.add(line)
    return "\n".join(lines)

def select_text(text,query,cap):
    if len(text)<=cap or cap<4000:
        return text[:cap]
    terms=set(re.findall(r"[^\W_]{3,}",query.casefold())) if isinstance(query,str) else set()
    terms=sorted(terms,key=len,reverse=True)[:24]
    size=1400
    chunks=[text[i:i+size] for i in range(0,len(text),size)]
    count=max(2,cap//(size+10))
    ids={round(i*(len(chunks)-1)/(count//2-1)) for i in range(count//2)} if count>=4 else {0,len(chunks)-1}
    def score(i):
        value=chunks[i].casefold()
        return sum(min(3,value.count(word)) for word in terms)
    for i in sorted(range(len(chunks)),key=score,reverse=True):
        if len(ids)>=count:
            break
        ids.add(i)
    return "\n[…]\n".join(chunks[i] for i in sorted(ids))[:cap]
