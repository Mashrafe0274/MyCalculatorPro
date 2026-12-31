package com.mashrafe.mycalculatorpro;
import android.content.*;
/** Re-arm the 15-minute update check after a phone restart. */
public class BootReceiver extends BroadcastReceiver{
 public void onReceive(Context c,Intent i){
  if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))
   UpdateChecker.schedule(c);
 }
}
