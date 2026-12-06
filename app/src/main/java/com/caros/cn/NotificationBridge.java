package com.caros.cn;
import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.*;
public final class NotificationBridge extends NotificationListenerService {
    private static volatile NotificationBridge current;
    private static volatile List<String> rows=Collections.emptyList();
    public static boolean connected(){return current!=null;}
    public static List<String> items(){return new ArrayList<>(rows);}
    @Override public void onListenerConnected(){current=this;refresh();}
    @Override public void onListenerDisconnected(){if(current==this){current=null;rows=Collections.emptyList();}}
    @Override public void onDestroy(){onListenerDisconnected();super.onDestroy();}
    @Override public void onNotificationPosted(StatusBarNotification n){refresh();}
    @Override public void onNotificationRemoved(StatusBarNotification n){refresh();}
    private void refresh(){
        ArrayList<String> result=new ArrayList<>();
        try{
            StatusBarNotification[] list=getActiveNotifications();
            if(list!=null)for(StatusBarNotification n:list){
                if(n.getPackageName().equals(getPackageName()))continue;
                Notification notice=n.getNotification();
                if(notice==null)continue;
                // Deliberately omit title, message, OTP and other notification content.
                String name=n.getPackageName();
                try{name=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(name,0)).toString();}catch(Exception ignored){}
                if(!result.contains(name))result.add(name);
                if(result.size()>=30)break;
            }
        }catch(Exception ignored){}
        rows=Collections.unmodifiableList(result);
    }
}
