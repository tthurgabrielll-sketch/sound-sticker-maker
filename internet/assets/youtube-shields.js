/* Local privacy/advertising filter for public YouTube pages. It never rewrites media bytes or bypasses DRM. */
(function(){
  'use strict';
  if(window.__firetvShieldsInstalled) return;
  window.__firetvShieldsInstalled=true;
  const adKeys=new Set(['adPlacements','playerAds','adSlots','adBreakHeartbeatParams','adBreakParams','adTrackingParams','adBreakServiceParams','adBreakServiceConfig','adSignalsInfo']);
  function stripAds(value,depth=0,seen=new WeakSet()){
    if(!value||typeof value!=='object'||depth>14||seen.has(value))return value;
    seen.add(value);
    for(const key of Object.keys(value)){
      if(adKeys.has(key)){try{delete value[key]}catch(_){}continue}
      try{stripAds(value[key],depth+1,seen)}catch(_){}
    }
    return value;
  }
  const origParse=JSON.parse;
  JSON.parse=function(text,reviver){
    const value=origParse.call(this,text,reviver);
    if(typeof text==='string'&&/"(?:adPlacements|playerAds|adSlots|adBreakHeartbeatParams)"\s*:/.test(text)){try{stripAds(value)}catch(_){}}
    return value;
  };
  function guardGlobal(key){
    try{
      let value=window[key];const desc=Object.getOwnPropertyDescriptor(window,key);
      if(desc&&!desc.configurable){stripAds(value);return;}
      Object.defineProperty(window,key,{configurable:true,enumerable:true,get(){return value},set(v){value=stripAds(v)}});
    }catch(_){}
  }
  guardGlobal('ytInitialPlayerResponse');
  guardGlobal('ytInitialData');
  function adRequest(url){
    try{
      const u=new URL(url,location.href);
      return (/(?:^|\.)(?:youtube\.com|youtube-nocookie\.com)$/.test(u.hostname)&&(/^(?:\/pagead\/|\/api\/stats\/ads(?:\/|$)|\/get_midroll_|\/youtubei\/v1\/ads(?:\/|$))/.test(u.pathname))) ||
             /(?:^|\.)(?:doubleclick\.net|googlesyndication\.com|googleadservices\.com)$/.test(u.hostname) ||
             (/(?:^|\.)googlevideo\.com$/.test(u.hostname)&&u.pathname==='/videoplayback'&&u.searchParams.get('oad')==='1');
    }catch(_){return false;}
  }
  function playerResponse(url){try{const u=new URL(url,location.href);return /(?:^|\.)(?:youtube\.com|youtube-nocookie\.com)$/.test(u.hostname)&&u.pathname==='/youtubei/v1/player'}catch(_){return false}}
  if(typeof window.fetch==='function'){
    const original=window.fetch;
    window.fetch=function(input,options){
      const url=typeof input==='string'?input:input&&input.url||String(input);
      if(adRequest(url))return Promise.resolve(new Response(null,{status:204}));
      return original.call(this,input,options).then(response=>{
        // Only advertising metadata in the player response is stripped. Video payloads are not touched.
        if(!playerResponse(url)||!response.ok)return response;
        return response.clone().text().then(raw=>{
          try{
            if(!/"(?:adPlacements|playerAds|adSlots|adBreakHeartbeatParams)"\s*:/.test(raw))return response;
            const body=JSON.stringify(stripAds(origParse(raw)));
            const headers=new Headers(response.headers);headers.delete('content-length');headers.delete('content-encoding');
            return new Response(body,{status:response.status,statusText:response.statusText,headers});
          }catch(_){return response}
        }).catch(()=>response)
      });
    };
  }
  // XHR player JSON may be read directly as an object instead of through JSON.parse.
  if(typeof XMLHttpRequest==='function'){
    const proto=XMLHttpRequest.prototype, open=proto.open, urls=new WeakMap(), cached=new WeakMap();
    proto.open=function(method,url,...rest){urls.set(this,String(url));cached.delete(this);return open.call(this,method,url,...rest)};
    for(const key of ['responseText','response']){
      const d=Object.getOwnPropertyDescriptor(proto,key);if(!d||!d.get||!d.configurable)continue;
      try{Object.defineProperty(proto,key,{...d,get(){
        const val=d.get.call(this);if(this.readyState!==4||!playerResponse(urls.get(this)||''))return val;
        if(val&&typeof val==='object'&&this.responseType==='json')return stripAds(val);
        if(typeof val!=='string'||!/"(?:adPlacements|playerAds|adSlots|adBreakHeartbeatParams)"\s*:/.test(val))return val;
        const c=cached.get(this);if(c&&c.raw===val)return c.clean;
        try{const clean=JSON.stringify(stripAds(origParse(val)));cached.set(this,{raw:val,clean});return clean}catch(_){return val}
      }})}catch(_){}
    }
  }
  // Hide identified ad units and stop any remaining visibly identified ad playback.
  const css='ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytd-promoted-sparkles-web-renderer,ytd-display-ad-renderer,ytd-in-feed-ad-layout-renderer,ytd-companion-slot-renderer,ytm-ad-slot-renderer,ytm-in-feed-ad-layout-renderer,.ytp-ad-overlay-container,.ytp-ad-player-overlay,.ytp-ad-module {display:none!important}.ad-showing video,.ad-interrupting video{visibility:hidden!important}';
  function style(){
    if(!document.documentElement||document.getElementById('firetv-yt-filter'))return;
    const el=document.createElement('style');el.id='firetv-yt-filter';el.textContent=css;document.documentElement.appendChild(el);
  }
  const guarded=new WeakMap();
  function guardPlayback(){
    style();
    const players=document.querySelectorAll('.ad-showing,.ad-interrupting');
    for(const p of players){
      const v=p.querySelector('video');if(!v)continue;
      if(!guarded.has(v))guarded.set(v,{muted:v.muted,paused:v.paused});
      const skip=p.querySelector('button.ytp-ad-skip-button,button.ytp-ad-skip-button-modern,.ytp-skip-ad-button');
      if(skip&&!skip.disabled&&skip.getClientRects().length){skip.click();continue;}
      if(!v.muted)v.muted=true;if(!v.paused)v.pause();
      if(!p.querySelector('.firetv-ad-guard')){
        const note=document.createElement('button');note.type='button';note.className='firetv-ad-guard';
        note.textContent='Publicidade interrompida · recarregar';
        note.style.cssText='position:absolute;top:50%;left:50%;transform:translate(-50%,-50%);z-index:2147483647;background:#172537;color:white;font:600 15px sans-serif;border:2px solid #90cdf4;border-radius:12px;padding:14px;cursor:pointer';
        note.addEventListener('click',()=>location.reload());
        p.appendChild(note);
      }
    }
    for(const v of document.querySelectorAll('video')){
      const state=guarded.get(v);
      if(state&&!v.closest('.ad-showing,.ad-interrupting')){
        guarded.delete(v);v.muted=state.muted;if(!state.paused&&v.paused)v.play().catch(()=>{});
      }
    }
    for(const note of document.querySelectorAll('.firetv-ad-guard'))if(!note.closest('.ad-showing,.ad-interrupting'))note.remove();
  }
  function start(){
    style();
    let pending=false;const schedule=()=>{if(pending)return;pending=true;setTimeout(()=>{pending=false;guardPlayback();},120);};
    if(document.documentElement)new MutationObserver(schedule).observe(document.documentElement,{subtree:true,childList:true,attributes:true,attributeFilter:['class']});
    document.addEventListener('play',guardPlayback,true);
    document.addEventListener('volumechange',guardPlayback,true);
    guardPlayback();
  }
  if(document.documentElement)start();
  else document.addEventListener('DOMContentLoaded',start,{once:true});
})();
