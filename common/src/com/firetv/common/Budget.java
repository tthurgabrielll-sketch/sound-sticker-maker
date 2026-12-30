package com.firetv.common;
import android.content.Context;import java.io.File;
public final class Budget {
 private Budget(){}
 public static long bytes(File f){try{if(!f.exists()||!f.getCanonicalFile().getParentFile().equals(f.getParentFile().getCanonicalFile())) return 0; if(f.isFile())return f.length();long n=0;File[] a=f.listFiles();if(a!=null)for(File x:a)n+=bytes(x);return n;}catch(Exception e){return 0;}}
 public static void clear(File dir){File[] list=dir.listFiles();if(list==null)return;for(File f:list)try{if(!f.getCanonicalFile().getParentFile().equals(f.getParentFile().getCanonicalFile())){f.delete();continue;}if(f.isDirectory())clear(f);f.delete();}catch(Exception ignored){}}
 public static long used(Context c){return bytes(new File(c.getApplicationInfo().sourceDir))+bytes(c.getFilesDir())+bytes(c.getCacheDir())+bytes(c.getCodeCacheDir());}
 public static long cache(Context c){return bytes(c.getCacheDir())+bytes(c.getCodeCacheDir());}
 public static void trim(Context c,int cacheMB){if(cache(c)>cacheMB*1024L*1024L){clear(c.getCacheDir());}}
 public static String mb(long n){return String.format(java.util.Locale.ROOT,"%.1f MB",n/1048576.0);}
}
