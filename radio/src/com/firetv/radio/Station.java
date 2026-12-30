package com.firetv.radio;
import org.json.JSONObject;
final class Station {
 final String id,name,city,category,url,home,logo,source,backup;
 Station(String id,String name,String city,String category,String url,String home,String logo,String source){this(id,name,city,category,url,home,logo,source,"");}
 Station(String id,String name,String city,String category,String url,String home,String logo,String source,String backup){this.backup=backup;this.id=id;this.name=name;this.city=city;this.category=category;this.url=url;this.home=home;this.logo=logo;this.source=source;}
 JSONObject json(){JSONObject j=new JSONObject();try{j.put("id",id).put("name",name).put("city",city).put("category",category).put("url",url).put("home",home).put("logo",logo).put("source",source).put("backup",backup);}catch(Exception ignored){}return j;}
 static Station from(JSONObject j){return new Station(j.optString("id"),j.optString("name"),j.optString("city"),j.optString("category"),j.optString("url"),j.optString("home"),j.optString("logo"),j.optString("source"),j.optString("backup"));}
}
