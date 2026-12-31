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
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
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

    static String readCapped(HttpURLConnection c,int cap)throws Exception{
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n,total=0;
            while((n=in.read(buf))!=-1){total+=n;if(total>cap)throw new java.io.IOException("response too large");out.write(buf,0,n);}
            return out.toString("UTF-8");
        }finally{c.disconnect();}
    }
    public static String[] fetchLatest()throws Exception{
        try{
            HttpURLConnection c=(HttpURLConnection)new URL(API).openConnection();
            c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("User-Agent","MyCalculatorPro");
            if(c.getResponseCode()==200){
                JSONObject o=new JSONObject(readCapped(c,1024*1024));
                String tag=norm(o.optString("tag_name",""));String url="",digest="";
                JSONArray assets=o.optJSONArray("assets");
                if(assets!=null)for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);
                    String u=a.optString("browser_download_url");
                    // Exact asset name wins; never "last APK in the list".
                    if(a.optString("name").equals("MyCalculatorPro.apk")&&validUrl(u)){
                        url=u;digest=a.optString("digest","");}
                    else if(url.isEmpty()&&a.optString("name").toLowerCase(java.util.Locale.US).endsWith(".apk")&&validUrl(u)){
                        url=u;digest=a.optString("digest","");}}
                if(tag.matches("[0-9]+(\\.[0-9]+)*"))
                    return new String[]{tag,decode(o.optString("body","")),
                        url.isEmpty()?"https://github.com/Mashrafe0274/MyCalculatorPro/releases/download/v"+tag+"/MyCalculatorPro.apk":url,digest};
            }else c.disconnect();
        }catch(Exception ignored){}
        // Fallback: releases/latest redirect (works when API rate-limited)
        HttpURLConnection c=(HttpURLConnection)new URL("https://github.com/Mashrafe0274/MyCalculatorPro/releases/latest").openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","MyCalculatorPro");
        String loc=c.getHeaderField("Location");c.disconnect();
        if(loc==null)throw new java.io.IOException("no redirect");
        if(!loc.startsWith("https://github.com/Mashrafe0274/MyCalculatorPro/releases/tag/"))
            throw new java.io.IOException("bad redirect host");
        Matcher m=Pattern.compile("/releases/tag/v?([0-9]+(?:\\.[0-9]+)*)").matcher(loc);if(!m.find())throw new java.io.IOException("bad redirect");
        String tag=m.group(1);
        // Even rate-limited, fetch the tag page and recover the MSC1
        // changelog so the popup still shows the serial list.
        String log="New version is ready.";
        try{
            HttpURLConnection pc=(HttpURLConnection)new URL(loc).openConnection();
            pc.setConnectTimeout(8000);pc.setReadTimeout(8000);pc.setRequestProperty("User-Agent","MyCalculatorPro");
            if(pc.getResponseCode()==200)log=decode(readCapped(pc,2*1024*1024));else pc.disconnect();
        }catch(Exception ignored){}
        return new String[]{tag,log,"https://github.com/Mashrafe0274/MyCalculatorPro/releases/download/v"+tag+"/MyCalculatorPro.apk",""};
    }
    static String norm(String a){return a==null?"":a.trim().replaceFirst("^[vV]","");}
    /** Only our own GitHub release downloads are ever trusted. */
    static boolean validUrl(String u){
        return u!=null&&u.startsWith("https://github.com/Mashrafe0274/MyCalculatorPro/releases/download/")
            &&u.toLowerCase(java.util.Locale.US).endsWith(".apk");
    }
    public static void notifyOnce(Context ctx,String ver){
        SharedPreferences p=ctx.getSharedPreferences("calc",0);if(ver.equals(p.getString("upd_notified","")))return;
        NotificationManager nm=(NotificationManager)ctx.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return;
        // If notifications are off / permission denied, do NOT mark
        // this version notified — a later check can still deliver it.
        if(!nm.areNotificationsEnabled())return;
        if(Build.VERSION.SDK_INT>=33&&ctx.checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS)
                !=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("upd","Update",NotificationManager.IMPORTANCE_DEFAULT));
        Intent i=new Intent(ctx,MainActivity.class);i.putExtra("open_update",true);
        i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi=PendingIntent.getActivity(ctx,7,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(ctx,"upd").setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("My Calculator Pro update")
            .setContentText("Version "+ver+" এসেছে — tap to update")
            .setStyle(new Notification.BigTextStyle()
                .bigText("My Calculator Pro version "+ver+" is ready. Tap to see what is new and update."))
            .setContentIntent(pi).setAutoCancel(true).build();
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
                act.getSharedPreferences("calc",0).edit().putString("upd_digest",r.length>3?r[3]:"").apply();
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
    static volatile boolean downloading=false;
    static volatile boolean cancelDownload=false;
    public static void downloadAndInstall(Activity act,String url,Msg msg){
        if(!validUrl(url)){msg.show("Download link not valid");return;}
        if(downloading){msg.show("Update is already downloading…");return;}
        if(Build.VERSION.SDK_INT>=26&&!act.getPackageManager().canRequestPackageInstalls()){
            // Keep the pending URL so returning from Settings (even
            // after process death) resumes the update automatically.
            act.getSharedPreferences("calc",0).edit().putString("pending_install_url",url).apply();
            msg.show("Please allow installing updates for My Calculator Pro");
            try{
                Intent si=new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+act.getPackageName()));
                act.startActivity(si);
            }catch(Exception ignored){}
            return;
        }
        downloading=true;cancelDownload=false;
        Handler h=new Handler(Looper.getMainLooper());
        // Progress dialog with a working Cancel button.
        LinearLayout box=new LinearLayout(act);box.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*act.getResources().getDisplayMetrics().density);
        box.setPadding(pad,pad,pad,pad);
        TextView label=new TextView(act);label.setText("Downloading update… 0%");label.setTextSize(15);
        ProgressBar bar=new ProgressBar(act,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        box.addView(label);box.addView(bar);
        AlertDialog[] dlg=new AlertDialog[1];
        h.post(()->{
            dlg[0]=new AlertDialog.Builder(act).setTitle("🔄 Updating My Calculator Pro")
                .setView(box).setCancelable(false)
                .setNegativeButton("Cancel",(d,w)->{cancelDownload=true;})
                .create();
            dlg[0].show();
        });
        new Thread(()->{
            File tmp=new File(act.getCacheDir(),"MyCalculatorPro.apk.part");
            File out=new File(act.getCacheDir(),"MyCalculatorPro.apk");
            try{
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                c.setConnectTimeout(15000);c.setReadTimeout(60000);
                c.setRequestProperty("User-Agent","MyCalculatorPro");
                if(c.getResponseCode()!=200){c.disconnect();throw new java.io.IOException("HTTP "+c.getResponseCode());}
                long totalLen=c.getContentLengthLong();
                if(totalLen>50L*1024*1024){c.disconnect();throw new java.io.IOException("file too large");}
                long total=0;MessageDigest md=MessageDigest.getInstance("SHA-256");
                try(InputStream in=c.getInputStream();FileOutputStream fos=new FileOutputStream(tmp)){
                    byte[] buf=new byte[16384];int n;
                    while((n=in.read(buf))!=-1){
                        if(cancelDownload)throw new java.io.IOException("cancelled");
                        fos.write(buf,0,n);md.update(buf,0,n);total+=n;
                        if(total>50L*1024*1024)throw new java.io.IOException("file too large");
                        if(totalLen>0){final int pct=(int)(total*100/totalLen);
                            h.post(()->{bar.setProgress(pct);label.setText("Downloading update… "+pct+"%");});}
                    }
                }finally{c.disconnect();}
                if(total<10000)throw new java.io.IOException("download too small");
                // Verify SHA-256 when GitHub gave us the asset digest.
                String want=act.getSharedPreferences("calc",0).getString("upd_digest","");
                if(want!=null&&want.startsWith("sha256:")){
                    StringBuilder hex=new StringBuilder();
                    for(byte b:md.digest())hex.append(String.format("%02x",b));
                    if(!hex.toString().equalsIgnoreCase(want.substring(7)))
                        throw new java.io.IOException("file check failed");
                }
                if(out.exists())out.delete();
                if(!tmp.renameTo(out))throw new java.io.IOException("save failed");
                int flags=Build.VERSION.SDK_INT>=28
                    ?android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES:0;
                PackageInfo pi=act.getPackageManager().getPackageArchiveInfo(out.getAbsolutePath(),flags);
                PackageInfo cur=act.getPackageManager().getPackageInfo(act.getPackageName(),flags);
                long newCode=Build.VERSION.SDK_INT>=28?pi==null?0:pi.getLongVersionCode()
                    :(pi==null?0:pi.versionCode);
                long curCode=Build.VERSION.SDK_INT>=28?cur.getLongVersionCode():cur.versionCode;
                if(pi==null||!pi.packageName.equals(act.getPackageName())
                        ||newCode<=curCode||cmp(pi.versionName,cur.versionName)<=0){
                    throw new java.io.IOException("not a newer valid update");
                }
                // Signature must match the installed app before install.
                if(Build.VERSION.SDK_INT>=28&&pi.signingInfo!=null&&cur.signingInfo!=null){
                    android.content.pm.Signature[] a=pi.signingInfo.getApkContentsSigners();
                    android.content.pm.Signature[] b=cur.signingInfo.getApkContentsSigners();
                    if(a==null||b==null||a.length==0||b.length==0||!a[0].equals(b[0]))
                        throw new java.io.IOException("signature mismatch");
                }
                Uri uri=new Uri.Builder().scheme("content")
                    .authority(act.getPackageName()+".fileprovider")
                    .appendPath("cache").appendPath(out.getName()).build();
                Intent i=new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri,"application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
                h.post(()->{
                    if(dlg[0]!=null)dlg[0].dismiss();
                    act.getSharedPreferences("calc",0).edit().remove("pending_install_url").apply();
                    try{act.startActivity(i);}
                    catch(Exception ex){
                        msg.show("Opening download in browser…");
                        try{act.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
                        catch(Exception ignored){msg.show("Could not open installer");}
                    }
                });
            }catch(Exception e){
                tmp.delete();
                final boolean cancelled=cancelDownload;
                h.post(()->{
                    if(dlg[0]!=null)dlg[0].dismiss();
                    msg.show(cancelled?"Download cancelled."
                        :"Download failed. Check internet and try again.");
                });
            }finally{downloading=false;}
        }).start();
    }
}
