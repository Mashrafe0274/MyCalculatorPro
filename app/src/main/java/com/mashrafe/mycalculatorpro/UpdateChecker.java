package com.mashrafe.mycalculatorpro;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** GitHub Releases update check. Release body holds only an encoded
 *  MSC1 changelog; readable text appears only in the update popup. */
public class UpdateChecker {
    public interface Callback{void onResult(String status,String message,String version,String changelog,String url);}
    public interface Msg{void show(String m);}
    static final String API="https://api.github.com/repos/Mashrafe0274/MyCalculatorPro/releases/latest";

    public static String[] fetchLatest()throws Exception{
        try{
            HttpURLConnection c=(HttpURLConnection)new URL(API).openConnection();
            c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("User-Agent","MyCalculatorPro");
            if(c.getResponseCode()==200){
                StringBuilder sb=new StringBuilder();
                try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)sb.append(line);}
                JSONObject o=new JSONObject(sb.toString());String tag=norm(o.optString("tag_name",""));String url="";
                JSONArray assets=o.optJSONArray("assets");
                if(assets!=null)for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);if(a.optString("name").endsWith(".apk"))url=a.optString("browser_download_url");}
                if(!tag.isEmpty())return new String[]{tag,decode(o.optString("body","")),url.isEmpty()?"https://github.com/Mashrafe0274/MyCalculatorPro/releases/download/v"+tag+"/MyCalculatorPro.apk":url};
            }
        }catch(Exception ignored){}
        // Fallback: releases/latest redirect (works when API rate-limited)
        HttpURLConnection c=(HttpURLConnection)new URL("https://github.com/Mashrafe0274/MyCalculatorPro/releases/latest").openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","MyCalculatorPro");
        String loc=c.getHeaderField("Location");if(loc==null)throw new java.io.IOException("no redirect");
        Matcher m=Pattern.compile("/releases/tag/v?([0-9]+(?:\\.[0-9]+)*)").matcher(loc);if(!m.find())throw new java.io.IOException("bad redirect");
        String tag=m.group(1);return new String[]{tag,"New version is ready.","https://github.com/Mashrafe0274/MyCalculatorPro/releases/download/v"+tag+"/MyCalculatorPro.apk"};
    }
    static String norm(String a){return a==null?"":a.trim().replaceFirst("^[vV]","");}
    public static void notifyOnce(Context ctx,String ver){
        SharedPreferences p=ctx.getSharedPreferences("calc",0);if(ver.equals(p.getString("upd_notified","")))return;
        NotificationManager nm=(NotificationManager)ctx.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return;
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("upd","Update",NotificationManager.IMPORTANCE_DEFAULT));
        Intent i=new Intent(ctx,MainActivity.class);i.putExtra("open_update",true);i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi=PendingIntent.getActivity(ctx,7,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(ctx,"upd").setSmallIcon(R.mipmap.ic_launcher).setContentTitle("My Calculator Pro update").setContentText("Version "+ver+" এসেছে").setContentIntent(pi).setAutoCancel(true).build();
        try{nm.notify(88,n);p.edit().putString("upd_notified",ver).apply();}catch(Exception ignored){}
    }
    public static void schedule(Context ctx){
        AlarmManager am=(AlarmManager)ctx.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
        Intent i=new Intent(ctx,UpdateReceiver.class);
        PendingIntent pi=PendingIntent.getBroadcast(ctx,9,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+900000,900000,pi);
    }
    public static String current(Context ctx){try{return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).versionName;}catch(Exception e){return "1.0";}}
    public static void check(Activity act,Callback cb){
        Handler h=new Handler(Looper.getMainLooper());
        new Thread(()->{
            try{
                String[] r=fetchLatest();String tag=r[0],current=current(act);
                if(cmp(tag,current)<=0){h.post(()->cb.onResult("latest","You have the latest version ("+current+").","","",""));return;}
                notifyOnce(act,tag);
                h.post(()->cb.onResult("update","",tag,r[1],r[2]));
            }catch(Exception e){h.post(()->cb.onResult("error","Could not check update (no internet?).","","",""));}
        }).start();
    }
    static int cmp(String a,String b){
        String[] x=norm(a).split("[^0-9]+"),y=norm(b).split("[^0-9]+");
        for(int i=0;i<Math.max(x.length,y.length);i++){
            int xi=i<x.length?parseInt(x[i]):0, yi=i<y.length?parseInt(y[i]):0;
            if(xi!=yi)return xi-yi;
        }
        return 0;
    }
    static int parseInt(String s){try{return Integer.parseInt(s.replaceAll("[^0-9].*",""));}catch(Exception e){return 0;}}
    static String decode(String body){
        Matcher m=Pattern.compile("MSC1:([A-Za-z0-9+/=]+)").matcher(body==null?"":body);
        if(!m.find())return "New version is ready.";
        try{return new String(Base64.decode(m.group(1),Base64.DEFAULT),StandardCharsets.UTF_8);}
        catch(Exception e){return "New version is ready.";}
    }
    public static void downloadAndInstall(Activity act,String url,Msg msg){
        if(url==null||url.isEmpty()){msg.show("Download link not found");return;}
        msg.show("Downloading update…");
        Handler h=new Handler(Looper.getMainLooper());
        new Thread(()->{
            try{
                File out=new File(act.getCacheDir(),"MyCalculatorPro.apk");
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                c.setConnectTimeout(15000);c.setReadTimeout(60000);
                try(InputStream in=c.getInputStream();FileOutputStream fos=new FileOutputStream(out)){
                    byte[] buf=new byte[16384];int n;
                    while((n=in.read(buf))!=-1)fos.write(buf,0,n);
                }
                PackageInfo pi=act.getPackageManager().getPackageArchiveInfo(out.getAbsolutePath(),0);
                if(pi==null||!pi.packageName.equals(act.getPackageName())){
                    h.post(()->msg.show("Downloaded file is not valid. Try again."));return;
                }
                Uri uri=new Uri.Builder().scheme("content")
                    .authority(act.getPackageName()+".fileprovider")
                    .appendPath("cache").appendPath(out.getName()).build();
                Intent i=new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri,"application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
                h.post(()->act.startActivity(i));
            }catch(Exception e){
                h.post(()->msg.show("Download failed. Check internet and try again."));
            }
        }).start();
    }
}
