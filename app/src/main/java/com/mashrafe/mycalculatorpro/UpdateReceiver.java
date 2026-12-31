package com.mashrafe.mycalculatorpro;
import android.content.*;
public class UpdateReceiver extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){
  if(!c.getSharedPreferences("calc",0).getBoolean("auto_update",true))return;
  new Thread(()->{try{String[]r=UpdateChecker.fetchLatest();if(UpdateChecker.cmp(r[0],UpdateChecker.current(c))>0)UpdateChecker.notifyOnce(c,r[0]);}catch(Exception ignored){}}).start();
 }
}
