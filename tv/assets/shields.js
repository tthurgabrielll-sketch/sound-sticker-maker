(function() {
 const css = 'ins.adsbygoogle,[data-ad-slot],iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"],iframe[src*="popads.net"],iframe[src*="adsterra.com"]{display:none!important}';
 function install() {
   if (!document.documentElement || document.getElementById("firetv-tv-shields")) return;
   const s = document.createElement("style"); s.id="firetv-tv-shields"; s.textContent=css;
   (document.head || document.documentElement).appendChild(s);
 }
 install();
 if (!document.documentElement) document.addEventListener('DOMContentLoaded',install,{once:true});
})();
