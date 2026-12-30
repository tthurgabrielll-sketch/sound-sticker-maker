package com.firetv.internet;
public class ShieldCheck {
 static int count=0;static void check(boolean v,String name){if(!v)throw new AssertionError(name);count++;}
 public static void main(String[] a){
  check(Shields.block("https://ads.doubleclick.net/x"),"ad subdomain");
  check(Shields.block("https://ads.adnxs.com/x"),"ad network");
  check(Shields.block("https://www.youtube.com/api/stats/ads"),"youtube stats ads");
  check(Shields.block("https://www.youtube-nocookie.com/pagead/x"),"embedded ads");
  check(Shields.block("https://rr.googlevideo.com/videoplayback?oad=1"),"explicit ad");
  check(Shields.block("https://rr.googlevideo.com/videoplayback?%6fad=1"),"encoded explicit ad");
  check(!Shields.block("https://rr.googlevideo.com/videoplayback?id=legitimate"),"do not block video");
  check(!Shields.block("https://www.youtube.com/youtubei/v1/player"),"do not block player metadata");
  check(!Shields.block("https://www.google.com/search?q=ads"),"do not block search");
  check(!Shields.block("https://doubleclick.net.example.com/"),"domain boundary");
  check(!Shields.allowed("intent://app"),"external intent");
  check(!Shields.sameSite("https://example.com.br","https://other.com.br"),"public suffix");
  check(Shields.sameSite("https://www.example.com.br","https://player.example.com.br"),"same site");
  System.out.println("PASS "+count+" checks");
 }
}
