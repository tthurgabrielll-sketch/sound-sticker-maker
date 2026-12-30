package com.firetv.radio;
import android.content.Context;
import com.firetv.common.Ui;
import java.net.*;import java.io.*;import java.util.*;import org.json.*;
final class Catalog {
 static final String PORTAL_STREAM="https://stm1.matutos.com.br:10918/;";
 static final String BACKUP="Fonte recuperada do backup de 23/12/2026; confirmar disponibilidade";
 static final String PORTAL_HOME="https://www.portalfmcorinto.com.br/";
 static final String[] SERVERS={"https://de1.api.radio-browser.info","https://nl1.api.radio-browser.info","https://all.api.radio-browser.info"};
 static final String QUERY="/json/stations/search?countrycode=BR&hidebroken=true&order=clickcount&reverse=true&limit=1000";
 static final String[] CATS={"Evangélicas","Músicas","Esportes","Notícias","Regionais"};
 static final String[] PRIORITY={"melodia","93 fm","novo tempo","trans mundial","gospel","aleluia","feliz fm","radio globo","jovem pan","mix fm","antena 1","alpha fm","transamerica","metropolitana","98 fm","bh fm","itatiaia","bandeirantes","gaucha","grenal","tupi","cnn","cbn","bandnews","tmc"};
 static Station portal(String url,String logo,String source){return new Station("portal-corinto","Portal FM","Corinto • MG • 100,5 FM","Regionais",url,PORTAL_HOME,logo,source);}
 static String frequency(String id){switch(id){case "seed-itatiaia":return "95,7";case "seed-alpha":return "101,7";case "seed-nativa":return "95,3";case "seed-bhfm":return "102,1";case "seed-jovempan":return "99,1";case "seed-bandnews":return "89,5";case "seed-antena1":return "94,7";case "seed-bandfm":return "96,1";case "seed-cbn":return "90,5";case "seed-liberdade":return "101,1";case "seed-mixfm":return "107,1";case "seed-107":return "107,5";case "seed-melodia":return "97,5";case "seed-93":return "93,3";case "seed-gospel":return "90,1";case "seed-aleluia":return "99,5";case "seed-sara":return "99,7";case "seed-melodiagospel":return "96,7";default:return "";}}
 static Station defaultPortal(){return portal(PORTAL_STREAM,"",BACKUP);}
 static Station seed(String id,String name,String city,String cat,String url){return new Station(id,name,city,cat,url,"","",BACKUP);}
 static String stw(String mount){return "https://playerservices.streamtheworld.com/api/livestream-redirect/"+mount+".aac";}
 // Identidades e endpoints HTTPS recuperados da cópia do usuário. Sem afirmar disponibilidade atual.
 static List<Station> seeds(){return new ArrayList<>(Arrays.asList(defaultPortal(),
   seed("seed-itatiaia","Itatiaia","Belo Horizonte • MG","Esportes","https://8903.brasilstream.com.br/stream"),
   seed("seed-alpha","Alpha FM","São Paulo • SP","Músicas",stw("RADIO_ALPHAFM_ADP")),
   seed("seed-nativa","Nativa FM","São Paulo • SP","Músicas",stw("NATIVA_SPAAC")),
   seed("seed-bhfm","BH FM","Belo Horizonte • MG","Músicas",stw("BHFMAAC")),
   seed("seed-jovempan","Jovem Pan","Belo Horizonte • MG","Músicas","https://8062.brasilstream.com.br/stream"),
   seed("seed-bandnews","BandNews","Belo Horizonte • MG","Notícias",stw("BANDNEWSFM_BHAAC")),
   seed("seed-antena1","Antena 1","São Paulo • SP","Músicas","https://antenaone.crossradio.com.br/stream/1"),
   seed("seed-bandfm","Band FM","São Paulo • SP","Músicas",stw("BANDFM_SPAAC")),
   seed("seed-cbn","CBN","São Paulo • SP","Notícias",stw("CBN_SPAAC")),
   seed("seed-liberdade","Liberdade","Patos de Minas • MG","Regionais","https://8148.brasilstream.com.br/stream"),
   seed("seed-mixfm","Mix FM","Porto Alegre • RS","Músicas",stw("MIXFM_POAAAC")),
   seed("seed-107","107 FM","Belo Horizonte • MG","Evangélicas","https://stm3.srvif.com:8304/;"),
   seed("seed-melodia","Melodia FM","Rio de Janeiro • RJ","Evangélicas","https://server01.ouvir.radio.br:8033/stream"),
   seed("seed-93","93 FM","Rio de Janeiro • RJ","Evangélicas","https://8136.brasilstream.com.br/stream"),
   seed("seed-gospel","Gospel FM","São Paulo • SP","Evangélicas","https://shoutcast2.s12.com.br:16002/;stream.nsv&type=mp3"),
   seed("seed-aleluia","Rede Aleluia","São Paulo • SP","Evangélicas","https://azrmcsoftbroadcast.com.br/listen/rd99fm/rd99fm.aac"),
   seed("seed-sara","Sara Brasil","Brasília • DF","Evangélicas","https://hts07.brascast.com:13482/live"),
   seed("seed-melodiagospel","Melodia Gospel","Foz do Iguaçu • PR","Evangélicas","https://srv2.braudio.com.br/7598")
 ));}

 static List<Station> auditedSeeds(Context c){
   List<Station> base=seeds();Map<String,JSONObject> audit=new HashMap<>();
   try(InputStream in=c.getAssets().open("catalog-health.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);JSONArray a=new JSONObject(out.toString("UTF-8")).getJSONArray("seeds");for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);audit.put(j.optString("id"),j);}}catch(Exception ignored){}
   ArrayList<Station> result=new ArrayList<>();for(Station seed:base){JSONObject j=audit.get(seed.id);if(j==null){result.add(seed);continue;}String preferred=j.optString("preferred"),backup=j.optString("fallback");String source="audio_headers".equals(j.optString("health"))?"Servidor respondeu com cabeçalho de áudio (teste na compilação)":"Fonte pendente de reprodução";
     result.add(new Station(seed.id,seed.name,seed.city,seed.category,https(preferred)?preferred:seed.url,seed.home,seed.logo,source,https(backup)?backup:""));}
   return result;
 }
 static boolean identity(Station seed,JSONObject j){
   if(seed.id.equals("portal-corinto"))return portalMatch(j);
   String n=Ui.norm(j.optString("name"));String city=Ui.norm(seed.city.split("•")[0]);
   return j.optString("url_resolved").equals(seed.url)||j.optString("url").equals(seed.url)||(n.contains(Ui.norm(seed.name))&&city.length()>2&&n.contains(city));
 }
 static boolean recent(JSONObject j){
   if(j.optInt("lastcheckok")!=1||j.optInt("ssl_error")!=0)return false;
   String stamp=j.optString("lastcheckoktime_iso8601");if(stamp.isEmpty())return true;
   try{java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss",Locale.ROOT);f.setTimeZone(TimeZone.getTimeZone("UTC"));return System.currentTimeMillis()-f.parse(stamp).getTime()<3L*86400000;}catch(Exception e){return true;}
 }
 static Station repair(Station seed,JSONArray data,Station old){
   if(old!=null&&old.id.equals(seed.id)&&old.source.contains("usuário"))return old;
   Station best=seed;
   if(old!=null&&old.id.equals(seed.id)&&https(old.url)&&!old.url.equals(seed.url)&&old.source.startsWith("Diretório"))best=old;
   for(int i=0;i<data.length();i++){JSONObject j=data.optJSONObject(i);if(j==null||!recent(j)||!identity(seed,j))continue;String u=j.optString("url_resolved");if(!https(u))continue;
      String fallback=u.equals(best.url)?best.backup:best.url;
      return new Station(seed.id,seed.name,seed.city,seed.category,u,seed.home.isEmpty()?j.optString("homepage"):seed.home,seed.logo,"Diretório Radio Browser • verificação recente",https(fallback)?fallback:"");
   }
   return best;
 }
 static boolean https(String u){try{URI x=new URI(u);return "https".equalsIgnoreCase(x.getScheme())&&x.getHost()!=null&&x.getUserInfo()==null;}catch(Exception e){return false;}}
 static String host(String u){try{String s=new URI(u).getHost();return s==null?"":s.toLowerCase(Locale.ROOT).replaceFirst("^www\\.","");}catch(Exception e){return "";}}
 static boolean portalMatch(JSONObject j){String n=Ui.norm(j.optString("name")),h=host(j.optString("homepage"));return n.contains("portal")&&h.equals("portalfmcorinto.com.br");}
 static String get(String url,int max)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(6500);c.setReadTimeout(7500);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","RadioFireTV/0.1 (catalogo de radio)");try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n,t=0;while((n=in.read(b))!=-1){if((t+=n)>max)throw new IOException("Resposta excessiva");o.write(b,0,n);}return o.toString("UTF-8");}}finally{c.disconnect();}}
 static JSONArray query(String path)throws Exception{Exception last=null;for(String s:SERVERS)try{return new JSONArray(get(s+path,4_000_000));}catch(Exception ex){last=ex;}throw last==null?new IOException("Sem catálogo"):last;}
 static String category(String name,String tags,String state){String n=Ui.norm(name+" "+tags);if(n.matches(".*(gospel|evangel|cristo|crista|christian|adoracao|novo tempo|melodia|trans mundial|aleluia|feliz fm|93 fm).*"))return "Evangélicas";if(n.matches(".*(esport|sport|futebol|itatiaia|grenal|gaucha|bandeirantes|tupi).*"))return "Esportes";if(n.matches(".*(noticia|news|jornal|cbn|cnn|bandnews|talk|tmc).*"))return "Notícias";if(Ui.norm(state).contains("minas gerais"))return "Regionais";return "Músicas";}
 static int score(String n){String x=Ui.norm(n);for(int i=0;i<PRIORITY.length;i++)if(x.contains(PRIORITY[i]))return 100-i;return 0;}
 static List<Station> refresh(Context c,List<Station> previous)throws Exception{
  List<Station> base=auditedSeeds(c);Station old=previous.isEmpty()?base.get(0):previous.get(0);Station primary=https(old.url)?old:base.get(0);
  try{JSONArray pa=query("/json/stations/search?countrycode=BR&name=portal&hidebroken=true&limit=100");for(int i=0;i<pa.length();i++){JSONObject j=pa.getJSONObject(i);String u=j.optString("url_resolved");if(!old.source.contains("usuário")&&portalMatch(j)&&https(u)&&recent(j)){primary=new Station("portal-corinto","Portal FM","Corinto • MG • 100,5 FM","Regionais",u,PORTAL_HOME,j.optString("favicon"),"Diretório Radio Browser • site oficial identificado",u.equals(old.url)?old.backup:old.url);break;}}}catch(Exception ignored){}
  // Never infer another Portal FM if the exact official homepage is absent.
  JSONArray data;try{data=query(QUERY);}catch(Exception e){if(!primary.url.isEmpty()){ArrayList<Station> backup=new ArrayList<>(previous);if(backup.isEmpty())backup.add(primary);else backup.set(0,primary);save(c,backup);return backup;}throw e;}ArrayList<Station> candidates=new ArrayList<>();Set<String> names=new HashSet<>(),urls=new HashSet<>(),ids=new HashSet<>(); Map<String,Station> oldById=new HashMap<>();for(Station s:previous)oldById.put(s.id,s);
  List<Station> repaired=new ArrayList<>();for(Station seed:base){if(seed.id.equals("portal-corinto"))continue;Station s=repair(seed,data,oldById.get(seed.id));repaired.add(s);candidates.add(s);names.add(Ui.norm(s.name));urls.add(s.url);ids.add(s.id);}
  for(int i=0;i<data.length();i++){JSONObject j=data.optJSONObject(i);if(j==null||!recent(j)||!j.optString("countrycode").equals("BR"))continue;
    String u=j.optString("url_resolved"),home=j.optString("homepage"),name=j.optString("name").trim(),id=j.optString("stationuuid"),state=j.optString("state");
    if(portalMatch(j)&&https(u)){if(!old.source.contains("usuário"))primary=new Station("portal-corinto","Portal FM","Corinto • MG • 100,5 FM","Regionais",u,PORTAL_HOME,j.optString("favicon"),"Diretório Radio Browser • site oficial identificado",u.equals(old.url)?old.backup:old.url);continue;}
    if(!https(u)||!https(home)||name.length()<2||id.isEmpty()||Ui.norm(name).contains("portal fm")||!names.add(Ui.norm(name))||!urls.add(u)||!ids.add(id))continue;
    String cat=category(name,j.optString("tags"),state);candidates.add(new Station(id,name,state.isEmpty()?"Brasil":state,cat,u,home,j.optString("favicon"),"Diretório Radio Browser • disponibilidade indicada"));
  }
  Collections.sort(candidates,(a,b)->Integer.compare(score(b.name),score(a.name)));
  ArrayList<Station> result=new ArrayList<>();result.add(primary);
  int[] desired={25,25,18,17,14};Set<String> selected=new HashSet<>();for(Station s:repaired)if(selected.add(s.id))result.add(s);for(int k=0;k<CATS.length;k++){int count=0;for(Station s:candidates)if(result.size()<100&&s.category.equals(CATS[k])&&count<desired[k]&&selected.add(s.id)){result.add(s);count++;}}
  for(Station s:candidates)if(result.size()<100&&selected.add(s.id))result.add(s);
  if(result.size()<2&&previous.size()>1)return previous;
  save(c,result);return result;
 }
 static List<Station> load(Context c){ArrayList<Station> result=new ArrayList<>();try{String raw=c.getSharedPreferences("catalog",0).getString("data","");JSONArray a=new JSONArray(raw);for(int i=0;i<a.length();i++){Station s=Station.from(a.getJSONObject(i));if(i==0&&s.id.equals("portal-corinto"))result.add(s);else if(https(s.url)&&!s.id.isEmpty())result.add(s);}}catch(Exception ignored){}List<Station> base=auditedSeeds(c);if(result.isEmpty()||!result.get(0).id.equals("portal-corinto"))result.add(0,base.get(0));else if(!https(result.get(0).url))result.set(0,base.get(0));for(int i=0;i<result.size();i++){Station prior=result.get(i);if(prior.source.equals(BACKUP))for(Station seed:base)if(seed.id.equals(prior.id)){result.set(i,seed);break;}}Set<String> known=new HashSet<>();for(Station s:result)known.add(Ui.norm(s.name));for(Station s:auditedSeeds(c))if(known.add(Ui.norm(s.name))&&result.size()<100)result.add(s);ArrayList<Station> ordered=new ArrayList<>();Set<String> used=new HashSet<>();for(Station seed:seeds())for(Station s:result)if(s.id.equals(seed.id)&&used.add(s.id)){ordered.add(s);break;}for(Station s:result)if(used.add(s.id)&&ordered.size()<100)ordered.add(s);return ordered;}
 static void save(Context c,List<Station> stations){JSONArray a=new JSONArray();for(Station s:stations)a.put(s.json());c.getSharedPreferences("catalog",0).edit().putString("data",a.toString()).putLong("refreshed",System.currentTimeMillis()).apply();}
}
