package com.caros.cn;
import android.service.dreams.DreamService;
import android.widget.TextView;
import android.view.Gravity;
import android.os.*;
import java.text.SimpleDateFormat;
import java.util.*;
public final class ClockDream extends DreamService {
    private TextView clock;private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){if(clock==null)return;clock.setText(new SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()));h.postDelayed(this,1000);}};
    @Override public void onAttachedToWindow(){super.onAttachedToWindow();setInteractive(false);setFullscreen(true);setScreenBright(false);clock=new TextView(this);clock.setBackgroundColor(0xff070c13);clock.setTextColor(0xffa8c8e8);clock.setTextSize(72);clock.setGravity(Gravity.CENTER);setContentView(clock);}
    @Override public void onDreamingStarted(){super.onDreamingStarted();h.post(tick);}
    @Override public void onDreamingStopped(){h.removeCallbacksAndMessages(null);super.onDreamingStopped();}
    @Override public void onDetachedFromWindow(){h.removeCallbacksAndMessages(null);clock=null;super.onDetachedFromWindow();}
}
