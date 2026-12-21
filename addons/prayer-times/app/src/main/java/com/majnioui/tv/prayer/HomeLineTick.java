package com.majnioui.tv.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wakes at the next change of the home line (a prayer's time begins or ends) and asks the home screen to redraw. */
public class HomeLineTick extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        HomeLineProvider.changed(context);
    }
}
