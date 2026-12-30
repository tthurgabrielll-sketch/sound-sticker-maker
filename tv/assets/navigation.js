/* Remote adapter for the user's existing SeeYou page. No additional navigation UI. */
(function(){
  'use strict';
  if(window.__tvRemote) return;
  const SELECTOR='button,a[href],input:not([type=hidden]),select,textarea,[role=button],[role=tab],[role=menuitem],[tabindex]:not([tabindex="-1"]),video[controls]';
  let focused=null, cssReady=false, cache=null, cacheTime=0;
  const v=()=>({w:window.innerWidth,h:window.innerHeight});
  function rect(e){return e.getBoundingClientRect()}
  function enabled(e){
    if(!e||!e.isConnected||e.disabled||e.getAttribute('aria-disabled')==='true'||e.closest('[hidden],[inert],[aria-hidden="true"]'))return false;
    const r=rect(e),s=getComputedStyle(e);
    return r.width>=8&&r.height>=8&&s.display!=='none'&&s.visibility!=='hidden'&&Number(s.opacity)>0.05;
  }
  function scrollParent(e,axis){
    for(let p=e&&e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
      const s=getComputedStyle(p);
      if(axis==='y'&&/(auto|scroll)/.test(s.overflowY)&&p.scrollHeight>p.clientHeight+4)return p;
      if(axis==='x'&&/(auto|scroll)/.test(s.overflowX)&&p.scrollWidth>p.clientWidth+4)return p;
    }
    return document.scrollingElement||document.documentElement;
  }
  function clipped(e){
    const a=rect(e),{w,h}=v();
    let l=Math.max(0,a.left),t=Math.max(0,a.top),r=Math.min(w,a.right),b=Math.min(h,a.bottom);
    for(let p=e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
      const s=getComputedStyle(p),q=rect(p);
      if(/(hidden|auto|scroll|clip)/.test(s.overflowX)){l=Math.max(l,q.left);r=Math.min(r,q.right)}
      if(/(hidden|auto|scroll|clip)/.test(s.overflowY)){t=Math.max(t,q.top);b=Math.min(b,q.bottom)}
      if(r<=l||b<=t)return null;
    }
    return r-l>=5&&b-t>=5?{left:l,top:t,right:r,bottom:b,w:r-l,h:b-t}:null;
  }
  function setup(){
    if(!document.documentElement||cssReady)return;
    cssReady=true;
    const s=document.createElement('style');s.id='tv-remote-focus';
    s.textContent='[data-firetv-focus="true"]{outline:3px solid #f8fbff!important;outline-offset:-3px!important;box-shadow:inset 0 0 0 2px #408aff!important} input[type=search][data-firetv-focus="true"]{outline-offset:1px!important}';
    document.documentElement.appendChild(s);
    // Avoid observers over the entire media catalog on each mutation. Rebuild candidate list only on key presses.
  }
  function candidates(){
    const modal=document.querySelector('[role=dialog][aria-modal=true],[role=alertdialog][aria-modal=true],dialog[open]');
    const time=Date.now();
    if(!cache||time-cacheTime>300||modal){cache=Array.from((modal||document).querySelectorAll(SELECTOR));cacheTime=time;}
    return cache.filter(e=>e.isConnected&&!e.disabled);
  }
  function center(r){return {x:(r.left+r.right)/2,y:(r.top+r.bottom)/2}}
  function score(a,b,dir){
    const p=center(a),q=center(b),dx=q.x-p.x,dy=q.y-p.y;
    const vertical=dir==='up'||dir==='down';
    const primary=vertical?(dir==='up'?-dy:dy):(dir==='left'?-dx:dx);
    const perp=vertical?Math.abs(dx):Math.abs(dy);
    if(primary<5)return Infinity;
    const overlap=vertical?Math.min(a.right,b.right)-Math.max(a.left,b.left):Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top);
    return primary+perp*(overlap>5?0.35:2.8)+(overlap<=0?100:0);
  }
  function mark(e){
    if(focused&&focused!==e)focused.removeAttribute('data-firetv-focus');
    focused=e;e.setAttribute('data-firetv-focus','true');
    // Browser performs nested scroll instead of scrolling only the WebView root.
    try{e.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'});}catch(_){e.scrollIntoView(false)}
    try{e.focus({preventScroll:true});}catch(_){try{e.focus()}catch(__){}}
    return true;
  }
  function current(){
    const active=document.activeElement;
    if(active&&active!==document.body&&active!==document.documentElement&&active.matches(SELECTOR)&&enabled(active))return active;
    return enabled(focused)?focused:null;
  }
  function first(){
    const list=candidates();let best=null, distance=Infinity;
    for(const e of list){if(!enabled(e))continue;const r=clipped(e);if(!r)continue;const q=r.top*2+r.left;if(q<distance){distance=q;best=e}}
    return best&&mark(best);
  }
  function scroll(dir,from){
    const vertical=dir==='up'||dir==='down',axis=vertical?'y':'x',p=scrollParent(from||document.activeElement,axis);
    const sign=dir==='up'||dir==='left'?-1:1;
    const prev=vertical?p.scrollTop:p.scrollLeft,step=Math.max(72,Math.round((vertical?p.clientHeight:p.clientWidth)*0.55));
    if(vertical)p.scrollTop+=sign*step;else p.scrollLeft+=sign*step;
    return prev!==(vertical?p.scrollTop:p.scrollLeft);
  }
  function move(dir){
    setup();let from=current();if(!from)return !!first();
    const a=rect(from),vertical=dir==='up'||dir==='down',axis=vertical?'y':'x',parent=scrollParent(from,axis);
    let best=null,lowest=Infinity;
    for(const e of candidates()){
      if(e===from||from.contains(e)||e.contains(from)||!enabled(e))continue;
      const b=rect(e),same=scrollParent(e,axis)===parent,vis=clipped(e);
      // Permit the next item just beyond the viewport only in the same scroll panel.
      if(!vis&&(!same||Math.abs(center(b)[vertical?'y':'x']-center(a)[vertical?'y':'x'])>(vertical?v().h:v().w)*1.25))continue;
      let cost=score(a,b,dir);
      if(vertical&&!same)cost+=350;
      if(!vis)cost+=40;
      if(cost<lowest){lowest=cost;best=e}
    }
    // At a panel boundary, scroll that panel before jumping to a different column.
    if(best&&vertical&&scrollParent(best,axis)!==parent&&scroll(dir,from))return true;
    if(best)return mark(best);
    return scroll(dir,from);
  }
  function target(){
    setup();let e=current();if(!e){first();e=current();}
    if(!e)return null;
    const r=clipped(e);if(!r){mark(e);return null}
    const {w,h}=v(), p=center(r);
    // Native Android touch activation preserves original site handlers and user gesture semantics.
    return {x:p.x/w,y:p.y/h,editable:e.matches('input,textarea,[contenteditable=true]')};
  }
  function clear(){if(focused)focused.removeAttribute('data-firetv-focus');focused=null;cache=null;}
  document.addEventListener('focusin',ev=>{if(ev.target.matches&&ev.target.matches(SELECTOR)&&enabled(ev.target)){if(focused&&focused!==ev.target)focused.removeAttribute('data-firetv-focus');focused=ev.target;focused.setAttribute('data-firetv-focus','true')}},true);
  window.addEventListener('popstate',clear);
  window.__tvRemote={move,target,clear,score};
  setup();
})();
