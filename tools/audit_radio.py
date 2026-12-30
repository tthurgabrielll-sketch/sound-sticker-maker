#!/usr/bin/env python3
"""Metadata and HEAD only. Never requests the body of a broadcast or a playlist."""
import concurrent.futures as cf, datetime as dt, json, re, subprocess, sys, unicodedata, urllib.request, urllib.parse
from pathlib import Path
ROOT=Path(__file__).resolve().parent.parent
CAT=ROOT/'radio/src/com/firetv/radio/Catalog.java'
OUT=ROOT/'radio/assets/catalog-health.json'
REPORT=ROOT/'dist/radio-audit.json'
SRC=CAT.read_text()
SEEDS=[dict(id='portal-corinto',name='Portal FM',city='Corinto • MG',url=re.search(r'PORTAL_STREAM="([^"]+)"',SRC)[1])]
for m in re.finditer(r'seed\("([^"]+)","([^"]+)","([^"]+)","([^"]+)",(?:"([^"]+)"|stw\("([^"]+)"\))\)',SRC):
    id_,name,city,cat,url,mount=m.groups()
    SEEDS.append(dict(id=id_,name=name,city=city,category=cat,url=url or f'https://playerservices.streamtheworld.com/api/livestream-redirect/{mount}.aac'))
def norm(s):return ''.join(c for c in unicodedata.normalize('NFD',s.lower()) if not unicodedata.combining(c))
def https(u):
    try:
        p=urllib.parse.urlsplit(u);return p.scheme=='https' and bool(p.hostname) and not p.username and not p.password
    except Exception:return False
def head(u):
    if not https(u):return {'status':'invalid'}
    try:
        r=subprocess.run(['curl','--head','--location','--proto','=https','--proto-redir','=https','--max-redirs','4','--connect-timeout','5','--max-time','10','--silent','--show-error','--output','/dev/null','--user-agent','RadioFireTV/0.4 audit','--write-out','%{http_code}|%{content_type}',u],capture_output=True,text=True,timeout=13)
        code,_,ctype=r.stdout.strip().partition('|');ct=ctype.lower()
        audio=(ct.startswith('audio/') or 'mpegurl' in ct or 'application/ogg' in ct)
        good=code.startswith('2') and audio
        return {'status':'audio_headers' if good else 'responded_unconfirmed' if code.startswith('2') else 'unknown' if code in ('000','405','403','') else 'http_error','http':code,'type':ctype,'exit':r.returncode}
    except Exception as e:return {'status':'unknown','error':type(e).__name__}
def meta():
    servers=['https://de1.api.radio-browser.info','https://nl1.api.radio-browser.info','https://all.api.radio-browser.info']
    q='/json/stations/search?countrycode=BR&hidebroken=true&order=clickcount&reverse=true&limit=1000'
    for server in servers:
        try:
            req=urllib.request.Request(server+q,headers={'User-Agent':'RadioFireTV/0.4 audit','Accept':'application/json'})
            with urllib.request.urlopen(req,timeout=12) as r:
                if not r.geturl().startswith('https://'):continue
                data=json.loads(r.read(4_000_000))
            if isinstance(data,list) and data:return [j for j in data if j.get('countrycode')=='BR' and j.get('lastcheckok')==1 and https(j.get('url_resolved',''))]
        except Exception:pass
    return []
def match(seed,j):
    n=norm(j.get('name',''));b=norm(seed['name'])
    if seed['id']=='portal-corinto':
        return 'portal' in n and urllib.parse.urlsplit(j.get('homepage','')).hostname in ('portalfmcorinto.com.br','www.portalfmcorinto.com.br')
    if j.get('url_resolved')==seed['url'] or j.get('url')==seed['url']:return True
    city=norm(seed['city'].split('•')[0].strip())
    # Do not substitute an affiliate from a different city solely because names match.
    return b in n and city in n
def check_seed(seed,data):
    a=head(seed['url']);options=[j for j in data if match(seed,j) and j['url_resolved']!=seed['url']]
    other=options[0]['url_resolved'] if options else ''
    b=head(other) if other else {}
    preferred=seed['url'];fallback=''
    if other and b.get('status')=='audio_headers':
        if a['status']!='audio_headers':preferred,fallback=other,seed['url']
        else:fallback=other
    elif other and a['status']!='audio_headers':fallback=other
    return dict(seed,original=a,alternate=other,alternate_check=b,preferred=preferred,fallback=fallback,
                health='audio_headers' if a['status']=='audio_headers' or b.get('status')=='audio_headers' else 'unconfirmed')
def main():
    data=meta();print('Directory metadata:',len(data),flush=True)
    with cf.ThreadPoolExecutor(max_workers=10) as pool:seeds=list(pool.map(lambda s:check_seed(s,data),SEEDS))
    for s in seeds:print(f"{s['name']}: {s['original']} alternate={s['alternate_check']} health={s['health']}",flush=True)
    # Sample the same public directory of stations the app uses, without fetching media.
    seen={norm(s['name']) for s in seeds};selected=[]
    priority=['melodia','93 fm','novo tempo','trans mundial','gospel','aleluia','feliz fm','radio globo','jovem pan','mix fm','antena 1','alpha fm','transamerica','metropolitana','98 fm','bh fm','itatiaia','bandeirantes','gaucha','grenal','tupi','cnn','cbn','bandnews','tmc']
    data.sort(key=lambda j:next((i for i,p in enumerate(priority) if p in norm(j.get('name',''))),1000))
    pool_rows=[]
    for j in data:
        n=norm(j.get('name',''))
        if n in seen or 'portal fm' in n:continue
        if not https(j.get('homepage','')):continue
        seen.add(n);pool_rows.append(j)
    def category(j):
        n=norm(j.get('name','')+' '+j.get('tags',''))
        if re.search(r'gospel|evangel|cristo|crista|christian|adoracao|novo tempo|melodia|trans mundial|aleluia|feliz fm|93 fm',n):return 'Evangélicas'
        if re.search(r'esport|sport|futebol|itatiaia|grenal|gaucha|bandeirantes|tupi',n):return 'Esportes'
        if re.search(r'noticia|news|jornal|cbn|cnn|bandnews|talk|tmc',n):return 'Notícias'
        return 'Regionais' if 'minas gerais' in norm(j.get('state','')) else 'Músicas'
    used=set();cap=100-len(seeds)
    for cat,num in zip(['Evangélicas','Músicas','Esportes','Notícias','Regionais'],[25,25,18,17,14]):
        for j in [x for x in pool_rows if category(x)==cat][:num]:
            if len(selected)>=cap:break
            selected.append(j);used.add(j.get('stationuuid'))
    for j in pool_rows:
        if len(selected)>=cap:break
        if j.get('stationuuid') not in used:selected.append(j);used.add(j.get('stationuuid'))
    with cf.ThreadPoolExecutor(max_workers=12) as pool:
        checks=list(pool.map(lambda j:dict(name=j['name'],url=j['url_resolved'],lastcheck=j.get('lastcheckoktime_iso8601'),head=head(j['url_resolved'])),selected))
    now=dt.datetime.now(dt.timezone.utc).isoformat()
    report={'time':now,'method':'HTTPS HEAD only. Audio-like response headers are not proof of playback. Directory lastcheckok is reported separately.','directory_entries':len(data),'seeds':seeds,'directory_sample':checks}
    OUT.parent.mkdir(parents=True,exist_ok=True);REPORT.parent.mkdir(parents=True,exist_ok=True)
    OUT.write_text(json.dumps({'method':report['method'],'seeds':seeds,'time':now},ensure_ascii=False))
    REPORT.write_text(json.dumps(report,ensure_ascii=False,indent=2))
    print('Summary:',len(seeds),'seed checks;',sum(s['health']=='audio_headers' for s in seeds),'audio headers;',len(checks),'directory stations;',sum(s['head']['status']=='audio_headers' for s in checks),'audio headers',flush=True)
if __name__=='__main__':main()
