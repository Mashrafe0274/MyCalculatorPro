package com.mashrafe.mycalculatorpro;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Base64;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** GitHub Releases update check. Release body holds only an encoded
 *  MSC1 changelog; readable text appears only in the update popup. */
public class UpdateChecker {
    public interface Callback{void onResult(String status,String message,String version,String changelog,String url);}
    public interface Msg{void show(String m);}
    static final String API="https://api.github.com/repos/Mashrafe0274/MyCalculatorPro/releases/latest";

    // Preference keys (all in the "calc" store).
    public static final String KEY_AUTO_UPDATE="auto_update";
    public static final String KEY_LAST_CHECKED="upd_last_checked";          // last SUCCESSFUL check
    public static final String KEY_LAST_CHECK_ATTEMPT="upd_last_check_attempt";
    public static final String KEY_SNOOZE_UNTIL="upd_snooze_until";
    public static final String KEY_SNOOZE_VERSION="upd_snooze_version";
    public static final String KEY_DIGEST="upd_digest";
    public static final String KEY_DIGEST_VERSION="upd_digest_version";
    public static final String KEY_PENDING_URL="pending_install_url";
    public static final String KEY_PENDING_VERSION="pending_install_version";
    public static final String KEY_PENDING_AT="pending_install_at";

    /** "Later" snoozes at most this long; anything longer in prefs is
     *  treated as corrupt (clock jump / old bug) and cleared. */
    public static final long MAX_SNOOZE_MS=24L*3600*1000;
    /** A pending install (waiting for the install-permission grant)
     *  auto-resumes only within this window; older than that it is
     *  stale and dropped — the normal update check re-offers it. */
    public static final long PENDING_MAX_AGE_MS=24L*3600*1000;
    static final long DOWNLOAD_STUCK_MS=180000; // no bytes for 3 min = dead

    private static SharedPreferences prefs(Context ctx){
        return ctx.getSharedPreferences("calc",0);
    }

    // ---------- fetch ----------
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
    /** Version named in a release-download URL, or "" if none. */
    public static String versionFromUrl(String url){
        if(url==null)return "";
        Matcher m=Pattern.compile("/releases/download/v?([0-9]+(?:\\.[0-9]+)*)/").matcher(url);
        return m.find()?m.group(1):"";
    }

    // ---------- last-checked timestamp ----------
    /** Records a check attempt; {@code success} also stamps the
     *  last-checked time shown to the user, so a failed (offline)
     *  attempt never masquerades as a successful check. */
    public static void markChecked(Context ctx,boolean success){
        long now=System.currentTimeMillis();
        SharedPreferences.Editor e=prefs(ctx).edit().putLong(KEY_LAST_CHECK_ATTEMPT,now);
        if(success)e.putLong(KEY_LAST_CHECKED,now);
        e.apply();
    }
    /** Millis of the last successful update check, 0 if never. */
    public static long lastChecked(Context ctx){return prefs(ctx).getLong(KEY_LAST_CHECKED,0);}
    public static long lastCheckAttempt(Context ctx){return prefs(ctx).getLong(KEY_LAST_CHECK_ATTEMPT,0);}

    // ---------- snooze ("Later"), per version, self-healing ----------
    public static void snooze(Context ctx,long ms){snooze(ctx,ms,"");}
    public static void snooze(Context ctx,long ms,String version){
        long clamped=Math.max(0,Math.min(ms,MAX_SNOOZE_MS));
        prefs(ctx).edit()
            .putLong(KEY_SNOOZE_UNTIL,System.currentTimeMillis()+clamped)
            .putString(KEY_SNOOZE_VERSION,version==null?"":norm(version))
            .apply();
    }
    public static void clearSnooze(Context ctx){
        prefs(ctx).edit().remove(KEY_SNOOZE_UNTIL).remove(KEY_SNOOZE_VERSION).apply();
    }
    /** Snooze expiry millis, or 0 when not snoozed. An expiry further
     *  than MAX_SNOOZE_MS (+5 min slack) in the future cannot have
     *  come from snooze() — clock moved backwards or an old bug — so
     *  it is cleared instead of silencing updates for days (audit 94).
     *  Expired snoozes are cleared too. */
    public static long snoozeUntil(Context ctx){
        long until=prefs(ctx).getLong(KEY_SNOOZE_UNTIL,0);
        if(until==0)return 0;
        long now=System.currentTimeMillis();
        if(until<=now||until>now+MAX_SNOOZE_MS+5*60*1000){clearSnooze(ctx);return 0;}
        return until;
    }
    public static boolean isSnoozed(Context ctx){return snoozeUntil(ctx)>0;}
    /** True only when {@code version} is the snoozed one (a legacy
     *  snooze with no version recorded applies to any version until
     *  it expires). A newer release is never silenced by an older
     *  version's "Later". */
    public static boolean isSnoozedFor(Context ctx,String version){
        if(!isSnoozed(ctx))return false;
        String v=prefs(ctx).getString(KEY_SNOOZE_VERSION,"");
        return v==null||v.isEmpty()||v.equals(norm(version));
    }

    // ---------- digest, bound to its version (audit 50) ----------
    /** Stores the asset digest TOGETHER with the version it belongs
     *  to. An empty digest (redirect fallback) for the same version
     *  keeps a previously fetched real digest; for a different
     *  version it replaces it, so a stale digest is never checked
     *  against another version's file. */
    public static void saveDigest(Context ctx,String version,String digest){
        String ver=norm(version);
        SharedPreferences p=prefs(ctx);
        if((digest==null||digest.isEmpty())
                &&ver.equals(p.getString(KEY_DIGEST_VERSION,""))
                &&!p.getString(KEY_DIGEST,"").isEmpty())return;
        p.edit().putString(KEY_DIGEST,digest==null?"":digest)
                .putString(KEY_DIGEST_VERSION,ver).apply();
    }
    /** The digest for exactly this version, or "" — an unbound legacy
     *  digest (no version recorded) is never returned. */
    public static String digestFor(Context ctx,String version){
        SharedPreferences p=prefs(ctx);
        if(!norm(version).equals(p.getString(KEY_DIGEST_VERSION,"")))return "";
        String d=p.getString(KEY_DIGEST,"");
        return d==null?"":d;
    }
    public static void clearDigest(Context ctx){
        prefs(ctx).edit().remove(KEY_DIGEST).remove(KEY_DIGEST_VERSION).apply();
    }

    // ---------- pending install (audit 43) ----------
    /** Remembers an update the user asked for but could not install
     *  yet (install-permission grant round trip). Stamped with time
     *  and version so it survives process death / reboot without
     *  ever auto-downloading when stale. */
    public static void savePendingInstall(Context ctx,String url){
        savePendingInstall(ctx,url,versionFromUrl(url));
    }
    public static void savePendingInstall(Context ctx,String url,String version){
        if(!validUrl(url))return;
        prefs(ctx).edit()
            .putString(KEY_PENDING_URL,url)
            .putString(KEY_PENDING_VERSION,norm(version==null||version.isEmpty()
                    ?versionFromUrl(url):version))
            .putLong(KEY_PENDING_AT,System.currentTimeMillis())
            .apply();
    }
    public static void clearPendingInstall(Context ctx){
        prefs(ctx).edit().remove(KEY_PENDING_URL)
                .remove(KEY_PENDING_VERSION).remove(KEY_PENDING_AT).apply();
    }
    /**
     * The pending URL if it is still safe to auto-resume: valid URL,
     * version newer than the installed app, and saved within
     * PENDING_MAX_AGE_MS. Anything else (already installed, superseded
     * by the running version, too old, legacy entry with no timestamp,
     * timestamp in the future) is cleared and "" returned — the normal
     * update check will re-offer a real update, so nothing is lost
     * permanently, but a stale entry never downloads by itself.
     * Non-destructive for a fresh entry: callers that are not ready to
     * download yet (splash still up) can peek without losing it.
     */
    public static String peekPendingInstall(Context ctx){
        SharedPreferences p=prefs(ctx);
        String url=p.getString(KEY_PENDING_URL,"");
        if(url==null||url.isEmpty())return "";
        long at=p.getLong(KEY_PENDING_AT,0);
        long now=System.currentTimeMillis();
        String ver=p.getString(KEY_PENDING_VERSION,"");
        if(ver==null||ver.isEmpty())ver=versionFromUrl(url);
        boolean fresh=validUrl(url)
            &&at>0&&at<=now+5*60*1000&&now-at<=PENDING_MAX_AGE_MS
            &&!ver.isEmpty()&&cmp(ver,current(ctx))>0;
        if(!fresh){clearPendingInstall(ctx);return "";}
        return url;
    }
    public static boolean hasFreshPendingInstall(Context ctx){
        return !peekPendingInstall(ctx).isEmpty();
    }
    /** Like peek, but clears a fresh entry as it is handed out. Only
     *  call when actually about to download; if the install permission
     *  turns out to be missing again, downloadAndInstall re-saves it. */
    public static String consumePendingInstall(Context ctx){
        String url=peekPendingInstall(ctx);
        if(!url.isEmpty())clearPendingInstall(ctx);
        return url;
    }

    // ---------- notifications (audit 52) ----------
    public static boolean notificationsEnabled(Context ctx){
        NotificationManager nm=(NotificationManager)ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null||!nm.areNotificationsEnabled())return false;
        return Build.VERSION.SDK_INT<33||ctx.checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS)
                ==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    /** Opens this app's system notification settings. */
    public static boolean openNotificationSettings(Context ctx){
        try{
            Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,ctx.getPackageName());
            if(!(ctx instanceof Activity))i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        }catch(Exception e){
            try{
                Intent i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:"+ctx.getPackageName()));
                if(!(ctx instanceof Activity))i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return true;
            }catch(Exception ignored){return false;}
        }
    }
    /** Opens one channel's settings (e.g. "upd", "timer_done"),
     *  falling back to the app notification settings. */
    public static boolean openNotificationChannelSettings(Context ctx,String channelId){
        try{
            Intent i=new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,ctx.getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID,channelId);
            if(!(ctx instanceof Activity))i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        }catch(Exception e){
            return openNotificationSettings(ctx);
        }
    }

    public static void notifyOnce(Context ctx,String ver){
        SharedPreferences p=prefs(ctx);if(ver.equals(p.getString("upd_notified","")))return;
        NotificationManager nm=(NotificationManager)ctx.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return;
        // If notifications are off / permission denied, do NOT mark
        // this version notified — a later check can still deliver it.
        if(!notificationsEnabled(ctx))return;
        nm.createNotificationChannel(new NotificationChannel("upd","Update",NotificationManager.IMPORTANCE_DEFAULT));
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

    // ---------- scheduling (audit 51) ----------
    public static boolean autoUpdateEnabled(Context ctx){
        return prefs(ctx).getBoolean(KEY_AUTO_UPDATE,true);
    }
    /** The one place the toggle should go through: flips the pref and
     *  arms/cancels the 15-minute alarm to match, immediately. */
    public static void setAutoUpdate(Context ctx,boolean on){
        prefs(ctx).edit().putBoolean(KEY_AUTO_UPDATE,on).apply();
        if(on)schedule(ctx);else cancelSchedule(ctx);
    }
    private static PendingIntent schedulePendingIntent(Context ctx){
        Intent i=new Intent(ctx,UpdateReceiver.class);
        return PendingIntent.getBroadcast(ctx,9,i,
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    /** Arms the 15-minute check — only when auto-update is ON. When
     *  OFF this cancels any existing alarm instead, so the phone is
     *  never woken every 15 minutes just to be told "off". Safe to
     *  call unconditionally on every app open / boot. */
    public static void schedule(Context ctx){
        if(!autoUpdateEnabled(ctx)){cancelSchedule(ctx);return;}
        AlarmManager am=(AlarmManager)ctx.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+900000,900000,schedulePendingIntent(ctx));
    }
    public static void cancelSchedule(Context ctx){
        try{
            AlarmManager am=(AlarmManager)ctx.getSystemService(Context.ALARM_SERVICE);
            if(am!=null)am.cancel(schedulePendingIntent(ctx));
        }catch(Exception ignored){}
    }

    public static String current(Context ctx){try{return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).versionName;}catch(Exception e){return "1.0";}}
    public static void check(Activity act,Callback cb){
        Handler h=new Handler(Looper.getMainLooper());
        new Thread(()->{
            try{
                String[] r=fetchLatest();String tag=r[0],current=current(act);
                markChecked(act,true);
                peekPendingInstall(act); // self-heal a stale pending entry
                if(cmp(tag,current)<=0){
                    clearDigest(act);
                    h.post(()->cb.onResult("latest","You have the latest version ("+current+").","","",""));return;
                }
                saveDigest(act,tag,r.length>3?r[3]:"");
                if(!isSnoozedFor(act,tag))notifyOnce(act,tag);
                h.post(()->cb.onResult("update","",tag,r[1],r[2]));
            }catch(Exception e){
                markChecked(act,false);
                h.post(()->cb.onResult("error","Could not check update (no internet?).","","",""));
            }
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

    // ---------- download + install (audit 43, 50, 94) ----------
    static volatile boolean downloading=false;
    static volatile boolean cancelRequested=false;
    static volatile long downloadStartedAt=0;
    static volatile long lastProgressAt=0;
    static volatile long progressBytes=0;
    static volatile long progressTotal=-1; // -1 = server gave no length
    private static volatile HttpURLConnection activeConn=null;

    public static boolean isDownloading(){return downloading;}
    /** 0–100, or -1 when the server gave no content length. */
    public static int downloadPercent(){
        long total=progressTotal;
        if(total<=0)return -1;
        return (int)Math.min(100,progressBytes*100/total);
    }
    /** Cancels the running download promptly: the flag stops the copy
     *  loop and disconnecting unblocks a read stuck on a dead socket. */
    public static void cancelDownload(){
        cancelRequested=true;
        HttpURLConnection c=activeConn;
        if(c!=null)try{c.disconnect();}catch(Exception ignored){}
    }

    public static void downloadAndInstall(Activity act,String url,Msg msg){
        downloadAndInstall(act,url,versionFromUrl(url),msg);
    }

    public static void downloadAndInstall(Activity act,String url,String version,Msg msg){
        if(!validUrl(url)){msg.show("Download link not valid");return;}
        String ver=norm(version==null||version.isEmpty()?versionFromUrl(url):version);
        // Stale guard: never download a version that is not newer than
        // what is installed (old pending entry, already updated).
        if(!ver.isEmpty()&&cmp(ver,current(act))<=0){
            clearPendingInstall(act);
            msg.show("You already have the latest version ("+current(act)+").");
            return;
        }
        synchronized(UpdateChecker.class){
            if(downloading){
                long now=System.currentTimeMillis();
                if(now-lastProgressAt>DOWNLOAD_STUCK_MS&&now-downloadStartedAt>DOWNLOAD_STUCK_MS){
                    // No bytes for 3 minutes despite a 60s read timeout:
                    // the old thread is dead/stuck and the flag alone is
                    // wedging every later attempt. Reset and retry.
                    cancelDownload();
                    downloading=false;
                }else{
                    // Re-attach a live progress dialog to THIS activity
                    // (rotation / splash / process UI loss must not look
                    // like a stuck download with no way to cancel).
                    if(!showDownloadDialog(act))msg.show("Update is already downloading…");
                    return;
                }
            }
        }
        if(Build.VERSION.SDK_INT>=26&&!act.getPackageManager().canRequestPackageInstalls()){
            // Keep the pending URL (stamped) so returning from Settings
            // — even after process death or reboot — resumes the update,
            // but only while it is still fresh (peekPendingInstall).
            savePendingInstall(act,url,ver);
            msg.show("Please allow installing updates for My Calculator Pro");
            try{
                Intent si=new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+act.getPackageName()));
                act.startActivity(si);
            }catch(Exception ignored){}
            return;
        }
        synchronized(UpdateChecker.class){
            if(downloading){ // lost a race with another tap
                if(!showDownloadDialog(act))msg.show("Update is already downloading…");
                return;
            }
            downloading=true;cancelRequested=false;
            downloadStartedAt=System.currentTimeMillis();
            lastProgressAt=downloadStartedAt;
            progressBytes=0;progressTotal=-1;
        }
        Handler h=new Handler(Looper.getMainLooper());
        showDownloadDialog(act);
        new Thread(()->{
            File tmp=new File(act.getCacheDir(),"MyCalculatorPro.apk.part");
            File out=new File(act.getCacheDir(),"MyCalculatorPro.apk");
            try{
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                activeConn=c;
                c.setConnectTimeout(15000);c.setReadTimeout(60000);
                c.setRequestProperty("User-Agent","MyCalculatorPro");
                if(c.getResponseCode()!=200){c.disconnect();throw new java.io.IOException("HTTP "+c.getResponseCode());}
                long totalLen=c.getContentLengthLong();
                progressTotal=totalLen;
                if(totalLen>50L*1024*1024){c.disconnect();throw new java.io.IOException("file too large");}
                long total=0;MessageDigest md=MessageDigest.getInstance("SHA-256");
                try(InputStream in=c.getInputStream();FileOutputStream fos=new FileOutputStream(tmp)){
                    byte[] buf=new byte[16384];int n;
                    while((n=in.read(buf))!=-1){
                        if(cancelRequested)throw new java.io.IOException("cancelled");
                        fos.write(buf,0,n);md.update(buf,0,n);total+=n;
                        progressBytes=total;
                        lastProgressAt=System.currentTimeMillis();
                        if(total>50L*1024*1024)throw new java.io.IOException("file too large");
                    }
                }finally{c.disconnect();activeConn=null;}
                if(cancelRequested)throw new java.io.IOException("cancelled");
                if(total<10000)throw new java.io.IOException("download too small");
                // Verify SHA-256 only against the digest bound to THIS
                // version; another version's digest must never fail (or
                // pass) this file. Signature + version checks below
                // still apply when no digest is bound.
                String want=digestFor(act,ver);
                if(want.startsWith("sha256:")){
                    StringBuilder hex=new StringBuilder();
                    for(byte b:md.digest())hex.append(String.format("%02x",b));
                    if(!hex.toString().equalsIgnoreCase(want.substring(7)))
                        throw new java.io.IOException("file check failed");
                }
                if(out.exists())out.delete();
                if(!tmp.renameTo(out))throw new java.io.IOException("save failed");
                int flags=Build.VERSION.SDK_INT>=28
                    ?android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES:0;
                android.content.pm.PackageInfo pi=act.getPackageManager().getPackageArchiveInfo(out.getAbsolutePath(),flags);
                android.content.pm.PackageInfo cur=act.getPackageManager().getPackageInfo(act.getPackageName(),flags);
                long newCode=Build.VERSION.SDK_INT>=28?pi==null?0:pi.getLongVersionCode()
                    :(pi==null?0:pi.versionCode);
                long curCode=Build.VERSION.SDK_INT>=28?cur.getLongVersionCode():cur.versionCode;
                if(pi==null||!pi.packageName.equals(act.getPackageName())
                        ||newCode<=curCode||cmp(pi.versionName,cur.versionName)<=0
                        ||(!ver.isEmpty()&&cmp(pi.versionName,ver)!=0)){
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
                    clearPendingInstall(act);
                    try{act.startActivity(i);}
                    catch(Exception ex){
                        msg.show("Opening download in browser…");
                        try{act.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
                        catch(Exception ignored){msg.show("Could not open installer");}
                    }
                });
            }catch(Exception e){
                tmp.delete();
                final boolean cancelled=cancelRequested;
                // Terminal failure/cancel: drop the pending entry so the
                // next resume does not silently re-download in a loop.
                // The update popup / manual check re-offers it.
                clearPendingInstall(act);
                h.post(()->msg.show(cancelled?"Download cancelled."
                    :"Download failed. Check internet and try again."));
            }finally{
                activeConn=null;
                downloading=false;
            }
        }).start();
    }

    /**
     * Progress dialog driven by polling the static download state, so
     * it can be re-attached to a fresh activity mid-download and never
     * shows a frozen 0%: unknown length shows MB downloaded with an
     * indeterminate bar, and a stall is labelled instead of looking
     * stuck. Dismisses itself when the download ends.
     */
    private static boolean showDownloadDialog(Activity act){
        if(act==null||act.isFinishing()||act.isDestroyed())return false;
        try{
            LinearLayout box=new LinearLayout(act);box.setOrientation(LinearLayout.VERTICAL);
            int pad=(int)(20*act.getResources().getDisplayMetrics().density);
            box.setPadding(pad,pad,pad,pad);
            TextView label=new TextView(act);label.setText("Downloading update…");label.setTextSize(15);
            ProgressBar bar=new ProgressBar(act,null,android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            box.addView(label);box.addView(bar);
            AlertDialog dlg=new AlertDialog.Builder(act)
                .setTitle("🔄 Updating My Calculator Pro")
                .setView(box).setCancelable(false)
                .setNegativeButton("Cancel",(d,w)->cancelDownload())
                .create();
            Handler h=new Handler(Looper.getMainLooper());
            boolean[] stopped={false};
            Runnable poll=new Runnable(){
                @Override public void run(){
                    if(stopped[0])return;
                    if(!downloading||act.isFinishing()||act.isDestroyed()){
                        try{dlg.dismiss();}catch(Exception ignored){}
                        return;
                    }
                    int pct=downloadPercent();
                    if(pct>=0){
                        bar.setIndeterminate(false);
                        bar.setProgress(pct);
                        label.setText("Downloading update… "+pct+"%");
                    }else{
                        bar.setIndeterminate(true);
                        label.setText(String.format(java.util.Locale.US,
                            "Downloading update… %.1f MB",progressBytes/1048576.0));
                    }
                    if(System.currentTimeMillis()-lastProgressAt>30000)
                        label.setText(label.getText()+"\nWaiting for network…");
                    h.postDelayed(this,400);
                }
            };
            dlg.setOnDismissListener(d->{stopped[0]=true;h.removeCallbacks(poll);});
            dlg.show();
            h.post(poll);
            return true;
        }catch(Exception e){
            return false;
        }
    }
}
