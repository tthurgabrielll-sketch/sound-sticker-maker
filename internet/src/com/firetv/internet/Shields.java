package com.firetv.internet;
import java.util.*;import java.net.URI;
final class Shields {
 private static final Set<String> BLOCK=new HashSet<>(Arrays.asList(
  "doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com","adnxs.com","adsrvr.org","rubiconproject.com","pubmatic.com","openx.net","criteo.com","criteo.net","taboola.com","outbrain.com","adform.net","advertising.com","amazon-adsystem.com","scorecardresearch.com","popads.net","popcash.net","propellerads.com","adsterra.com","exoclick.com","onclickads.net","monetag.com","trafficjunky.net","adroll.com","bidswitch.net","smartadserver.com","moatads.com","quantserve.com","yieldmo.com","contextweb.com","adsafeprotected.com","casalemedia.com","demdex.net","zedo.com","mgid.com","ad-maven.com","tradedoubler.com","flashtalking.com","teads.tv","undertone.com","33across.com","sharethrough.com","smaato.net","mediavine.com","adskeeper.co.uk","google-analytics.com","hotjar.com","clarity.ms","googletagservices.com","adservice.google.com.br","adtrafficquality.google","adkernel.com","adformdsp.net","adgrx.com","adsymptotic.com","hilltopads.net","popunder.net","richpush.com","pushground.com","trafficstars.com","juicyads.com","clickadu.com","evadav.com","adexchangegate.com","adnami.io","adition.com","richaudience.com"));
 static String host(String url){try{String x=new URI(url).getHost();return x==null?"":x.toLowerCase(Locale.ROOT).replaceFirst("\\.$","");}catch(Exception e){return "";}}
 static boolean allowed(String u){try{URI x=new URI(u);return ("https".equalsIgnoreCase(x.getScheme())||"http".equalsIgnoreCase(x.getScheme()))&&x.getHost()!=null&&x.getUserInfo()==null;}catch(Exception ex){return false;}}
 static boolean suffix(String h,String d){return h.equals(d)||h.endsWith("."+d);}
 static boolean isYouTube(String url){String h=host(url);return suffix(h,"youtube.com")||suffix(h,"youtube-nocookie.com");}
 static boolean block(String url){String h=host(url);if(h.isEmpty())return false;for(String d:BLOCK)if(suffix(h,d))return true;try{String p=new URI(url).getPath();p=p==null?"":p.toLowerCase(Locale.ROOT);
   // Explicitly avoid blocking googlevideo.com: its media requests carry legitimate videos.
   if((suffix(h,"youtube.com")||suffix(h,"youtube-nocookie.com"))&&(p.startsWith("/pagead/")||p.equals("/api/stats/ads")||p.startsWith("/api/stats/ads/")||p.startsWith("/get_midroll_")||p.startsWith("/youtubei/v1/ads")||p.startsWith("/api/stats/ad")))return true;
   if((suffix(h,"google.com")||suffix(h,"googlevideo.com"))&&(p.startsWith("/pagead/")||p.startsWith("/gampad/")))return true;
   if(suffix(h,"googlevideo.com")&&p.equals("/videoplayback")&&adFlag(new URI(url)))return true;
 }catch(Exception ignored){}return false;}
 static boolean adFlag(URI u){String q=u.getRawQuery();if(q==null)return false;for(String part:q.split("&")){int x=part.indexOf('=');if(x<0)continue;try{if("oad".equals(java.net.URLDecoder.decode(part.substring(0,x),"UTF-8"))&&"1".equals(java.net.URLDecoder.decode(part.substring(x+1),"UTF-8")))return true;}catch(Exception ignored){}}return false;}
 static boolean sameSite(String a,String b){String x=host(a),y=host(b);if(x.isEmpty()||y.isEmpty())return false;if(x.equals(y)||suffix(x,y)||suffix(y,x))return true;String[] xa=x.split("\\."),ya=y.split("\\.");if(xa.length<2||ya.length<2)return false;
  String xp=xa[xa.length-2]+"."+xa[xa.length-1],yp=ya[ya.length-2]+"."+ya[ya.length-1];if(!xp.equals(yp))return false;
  Set<String> publicSuffix=new HashSet<>(Arrays.asList("com.br","net.br","org.br","gov.br","co.uk","org.uk","com.au","net.au","co.jp","co.nz","com.mx","co.in","com.ar","com.co"));if(!publicSuffix.contains(xp))return true;return xa.length>=3&&ya.length>=3&&xa[xa.length-3].equals(ya[ya.length-3]);
 }
 static boolean auth(String url){String h=host(url);return h.equals("accounts.google.com")||h.equals("login.microsoftonline.com")||h.equals("login.live.com")||h.equals("appleid.apple.com")||h.equals("account.apple.com");}
 static String css(){return "(function(){if(document.getElementById('firetv-shields'))return;var s=document.createElement('style');s.id='firetv-shields';s.textContent='ins.adsbygoogle,iframe[src*=\"doubleclick.net\"],iframe[src*=\"googlesyndication.com\"],#google_ads_iframe,ytm-promoted-sparkles-web-renderer,ytd-promoted-sparkles-web-renderer,ytd-display-ad-renderer,ytd-in-feed-ad-layout-renderer,ytd-ad-slot-renderer,ytd-companion-slot-renderer { display:none !important; }';(document.head||document.documentElement).appendChild(s);})();";}
}
