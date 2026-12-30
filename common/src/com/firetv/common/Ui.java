package com.firetv.common;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

public final class Ui {
 public static final int BG=0xff0b1424, PANEL=0xff14243a, CARD=0xff20334d, BLUE=0xff176bdd, FOCUS=0xff8fc5ff, WHITE=0xfff7faff, MUTED=0xffbecde1;
 private Ui(){}
 public static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 public static GradientDrawable box(int col,int radius,int stroke,int sw,Context c){GradientDrawable d=new GradientDrawable();d.setColor(col);d.setCornerRadius(dp(c,radius));if(sw>0)d.setStroke(dp(c,sw),stroke);return d;}
 public static StateListDrawable focus(Context c,int normal,int chosen){StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},box(BLUE,8,FOCUS,3,c));d.addState(new int[]{android.R.attr.state_pressed},box(BLUE,8,WHITE,2,c));d.addState(new int[]{android.R.attr.state_selected},box(chosen,8,FOCUS,2,c));d.addState(new int[]{},box(normal,8,0,0,c));return d;}
 public static TextView text(Context c,String s,float size,boolean bold){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(WHITE);t.setTypeface(Typeface.DEFAULT,bold?Typeface.BOLD:Typeface.NORMAL);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
 public static TextView button(Context c,String s,float sp,Runnable action){TextView b=text(c,s,sp,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(c,10),dp(c,6),dp(c,10),dp(c,6));b.setMinHeight(dp(c,44));b.setBackground(focus(c,CARD,BLUE));b.setFocusable(true);b.setFocusableInTouchMode(false);b.setClickable(true);b.setOnClickListener(v->action.run());b.setContentDescription(s);b.setId(View.generateViewId());return b;}
 public static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 public static LinearLayout col(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
 public static LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
 public static LinearLayout.LayoutParams weight(int w,int h,float weight){return new LinearLayout.LayoutParams(w,h,weight);}
 public static void gap(LinearLayout p,int n,boolean horizontal){View v=new View(p.getContext());p.addView(v,horizontal?lp(dp(p.getContext(),n),1):lp(1,dp(p.getContext(),n)));}
 public static void pad(View v,int n){int s=dp(v.getContext(),n);v.setPadding(s,s,s,s);}
 public static void setup(Activity a){a.getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);a.getWindow().setBackgroundDrawableResource(android.R.color.black);}
 public static void toast(Context c,String m){Toast.makeText(c,m,Toast.LENGTH_LONG).show();}
 public static String norm(String s){if(s==null)return "";return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(java.util.Locale.ROOT).trim();}
}
