package ari.wap;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

// the hook announces that its query receiver is registered, and forwards
// incoming messages for the broadcast handlers
public class BridgeReceiver extends BroadcastReceiver {
  @Override
  public void onReceive (Context context, Intent intent) {
    android.util.Log.i ("WAP", "receiver: " + intent.getAction ());
    if (Bridge.ACTION_READY.equals (intent.getAction ())) {
      Bridge.readyAt = System.currentTimeMillis ();
      return;
    }
    if (Bridge.ACTION_INCOMING.equals (intent.getAction ())) {
      SharedPreferences local =
        context.getSharedPreferences (Bridge.PREFS, Context.MODE_PRIVATE);
      Bridge.incoming (context, local, intent);
    }
  }
}
