package com.caros.cn;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.location.*;
import android.media.*;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
import java.io.File;
import java.util.concurrent.*;

public final class HomeActivity extends Activity {
    private final Handler h=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private android.content.SharedPreferences prefs;
    private FrameLayout root;private Backdrop background;private TextureView video;
    private Surface videoSurface;private MediaPlayer videoPlayer;
    private Bitmap photo;
    private LinearLayout shell,content,dock;
    private TextView clock,status,mediaTitle,mediaSub,tripText,notifText,saverClock;
    private SpeedDial dial;
    private int theme,fg,muted,accent,card;private boolean active,importing,asleep,gpsListening,powerReceiverRegistered;
    private String page="home";private long lastTouch;
    private LocationManager locationManager;private Location latest,previous;
    private double distance;private long tripStart;
    private List<AppCatalog.Entry> apps=new ArrayList<>();
    private MediaController media;
    private final LocationListener listener=new LocationListener(){
        public void onLocationChanged(Location l){
            if(l.hasAccuracy()&&l.getAccuracy()<=75){
                if(previous!=null&&l.getElapsedRealtimeNanos()>previous.getElapsedRealtimeNanos()){
                    double delta=previous.distanceTo(l);
                    double seconds=(l.getElapsedRealtimeNanos()-previous.getElapsedRealtimeNanos())/1e9;
                    if(delta>Math.max(8,l.getAccuracy())&&seconds<20&&delta/seconds<80)distance+=delta;
                }
                previous=l;latest=l;
            }
        }
        public void onProviderEnabled(String p){}
        public void onProviderDisabled(String p){latest=null;previous=null;}
        public void onStatusChanged(String p,int s,Bundle b){}
    };
    private final BroadcastReceiver powerReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())||Intent.ACTION_SHUTDOWN.equals(i.getAction()))suspendVisuals();
            else if(Intent.ACTION_SCREEN_ON.equals(i.getAction())&&active&&isAwake())resumeVisuals();
        }
    };
    private void suspendVisuals(){
        asleep=true;stopGps();releaseVideo();if(background!=null)background.running(false);
    }
    private void resumeVisuals(){
        if(!active||!isAwake())return;
        asleep=false;if(!page.equals("saver")){
            background.running(true);
            if(video!=null&&video.isAvailable()&&videoPlayer==null)startVideo(video.getSurfaceTexture());
            if(!gpsListening)startGps();
        }
    }
    private final Runnable tick=new Runnable(){public void run(){
        if(!active)return;
        try{
            if(isAwake()){
                if(asleep)resumeVisuals();
                updateStatus();
                if(page.equals("home")){updateDrive();updateMedia();int mins=prefs.getInt("idle",0);if(mins>0&&SystemClock.elapsedRealtime()-lastTouch>mins*60000L)showSaver();}
                if(page.equals("saver")&&saverClock!=null)saverClock.setText(format("HH:mm")+"\n"+format("EEE, dd MMM"));
            }else if(!asleep)suspendVisuals();
        }catch(Exception ignored){}
        h.postDelayed(this,1000);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("caros",MODE_PRIVATE);tripStart=SystemClock.elapsedRealtime();
        render();lastTouch=SystemClock.elapsedRealtime();
        IntentFilter filter=new IntentFilter();filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_SHUTDOWN);
        try{if(Build.VERSION.SDK_INT>=33)registerReceiver(powerReceiver,filter,Context.RECEIVER_EXPORTED);else registerReceiver(powerReceiver,filter);powerReceiverRegistered=true;}catch(Exception ignored){}
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private boolean isAwake(){PowerManager p=(PowerManager)getSystemService(POWER_SERVICE);if(p!=null&&!p.isInteractive())return false;android.hardware.display.DisplayManager dm=(android.hardware.display.DisplayManager)getSystemService(DISPLAY_SERVICE);Display d=dm==null?null:dm.getDisplay(Display.DEFAULT_DISPLAY);return d==null||d.getState()==Display.STATE_ON||d.getState()==Display.STATE_UNKNOWN;}
    private String format(String fmt){return new SimpleDateFormat(fmt,Locale.getDefault()).format(new Date());}
    private GradientDrawable bg(int color,float radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private void palette(){
        theme=prefs.getInt("theme",0);fg=theme==3?0xff16283e:0xffeff5ff;muted=theme==3?0xff465d72:0xffa4b8d0;
        accent=theme==1?0xffe9bc86:theme==2?0xff7be3bd:theme==3?0xff2861aa:0xff82c5ff;
        card=theme==3?0xeef7f9ff:0xd9182335;
        if(theme==1)card=0xe52b2420;if(theme==2)card=0xe515302d;
    }
    private TextView text(String s,float size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);t.setIncludeFontPadding(false);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout p,int height){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
    private void heading(LinearLayout p,String s){TextView t=text(s,13,muted);t.setLetterSpacing(.13f);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);p.addView(t);space(p,8);}
    private void weighted(LinearLayout parent,View child,float w,int height){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,height,w);p.setMargins(dp(4),dp(4),dp(4),dp(4));parent.addView(child,p);}
    private TextView action(String title,Runnable callback){
        TextView b=text(title,15,fg);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(46));b.setPadding(dp(12),dp(8),dp(12),dp(8));b.setBackground(bg(theme==3?0xffe1e9f4:0xff29384c,12));
        b.setOnClickListener(v->{lastTouch=SystemClock.elapsedRealtime();callback.run();});b.setFocusable(true);
        android.util.TypedValue a=new android.util.TypedValue();if(getTheme().resolveAttribute(android.R.attr.selectableItemBackground,a,true))b.setForeground(getDrawable(a.resourceId));
        return b;
    }
    private void addButton(LinearLayout r,String s,Runnable callback){weighted(r,action(s,callback),1,-1);}
    private LinearLayout panel(){LinearLayout p=column();p.setPadding(dp(14),dp(12),dp(14),dp(12));p.setBackground(bg(card,20));return p;}
    private void render(){
        releaseVideo();palette();if(background!=null)background.running(false);
        root=new FrameLayout(this);background=new Backdrop(this);root.addView(background,new FrameLayout.LayoutParams(-1,-1));
        if(photo!=null){photo.recycle();photo=null;}
        String type=prefs.getString("wall","gradient");
        if("image".equals(type))photo=WallpaperFiles.decode(WallpaperFiles.image(this),Math.max(800,getResources().getDisplayMetrics().widthPixels),Math.max(480,getResources().getDisplayMetrics().heightPixels));
        background.configure(theme,"animated".equals(type),photo);background.running(active&&isAwake());
        if("video".equals(type)&&WallpaperFiles.video(this).isFile()){
            video=new TextureView(this);root.addView(video,new FrameLayout.LayoutParams(-1,-1));
            video.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
                public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int ht){if(active&&isAwake()&&!page.equals("saver"))startVideo(t);}
                public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int ht){}
                public boolean onSurfaceTextureDestroyed(SurfaceTexture t){releaseVideo();return true;}
                public void onSurfaceTextureUpdated(SurfaceTexture t){}
            });
        }else video=null;
        shell=column();shell.setPadding(dp(12),dp(8),dp(12),dp(8));root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout bar=row();bar.setPadding(dp(8),0,dp(8),0);
        TextView logo=text("CarOS  /  CN",19,fg);logo.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        bar.addView(logo,new LinearLayout.LayoutParams(0,dp(40),1));
        status=text("",13,muted);bar.addView(status);clock=text("",18,fg);clock.setPadding(dp(14),0,0,0);bar.addView(clock);
        shell.addView(bar);
        content=column();shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        dock=row();shell.addView(dock,new LinearLayout.LayoutParams(-1,dp(54)));
        addButton(dock,"Home",()->navigate("home"));addButton(dock,"Maps",this::navigation);
        addButton(dock,"Music",this::chooseMusic);addButton(dock,"CarKam",()->launchPackage("com.carkamsn.local"));
        addButton(dock,"Apps",()->navigate("apps"));addButton(dock,"Settings",()->navigate("settings"));
        setContentView(root);page="home";home();updateStatus();
    }
    private void navigate(String p){
        page=p;lastTouch=SystemClock.elapsedRealtime();shell.setVisibility(View.VISIBLE);
        if(video!=null&&video.isAvailable()&&videoPlayer==null&&active&&isAwake())startVideo(video.getSurfaceTexture());
        background.running(active&&isAwake());content.removeAllViews();
        dial=null;mediaTitle=null;mediaSub=null;tripText=null;notifText=null;
        if(p.equals("apps"))drawer(false);else if(p.equals("settings"))settings();else if(p.equals("notifications"))notifications();else{page="home";home();}
    }
    private void home(){
        boolean wide=getResources().getConfiguration().screenWidthDp>=590;
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        LinearLayout all=column();scroll.addView(all,new ScrollView.LayoutParams(-1,-1));
        LinearLayout dashboard=wide?row():column();all.addView(dashboard,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout drive=panel();heading(drive,"DRIVE  /  GPS");
        dial=new SpeedDial(this);drive.addView(dial,new LinearLayout.LayoutParams(-1,0,1));tripText=text("Waiting for GPS",12,muted);drive.addView(tripText);
        LinearLayout dBtns=row();dBtns.setMinimumHeight(dp(46));addButton(dBtns,"GPS",this::enableGps);addButton(dBtns,"Reset trip",()->{distance=0;previous=null;tripStart=SystemClock.elapsedRealtime();updateDrive();});drive.addView(dBtns,new LinearLayout.LayoutParams(-1,dp(46)));
        if(wide)weighted(dashboard,drive,1.05f,-1);else dashboard.addView(drive,new LinearLayout.LayoutParams(-1,dp(245)));
        LinearLayout right=column();if(wide)weighted(dashboard,right,1,-1);else dashboard.addView(right,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout nav=panel();heading(nav,"NAVIGATION");
        TextView navTitle=text("Where to?",22,fg);navTitle.setTypeface(Typeface.create("sans-serif-light",0));nav.addView(navTitle);space(nav,6);
        TextView navNote=text("Open your preferred maps app",12,muted);nav.addView(navNote);
        LinearLayout nb=row();addButton(nb,"Destination",this::navigation);addButton(nb,"Open maps",this::openMaps);nav.addView(nb,new LinearLayout.LayoutParams(-1,dp(46)));
        right.addView(nav,new LinearLayout.LayoutParams(-1,-2));space(right,8);
        LinearLayout music=panel();heading(music,"MEDIA");
        mediaTitle=text("No active media",18,fg);mediaTitle.setMaxLines(1);mediaTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);music.addView(mediaTitle);
        mediaSub=text("Tap Music to choose an app",12,muted);mediaSub.setMaxLines(1);music.addView(mediaSub);space(music,4);
        LinearLayout controls=row();addButton(controls,"Previous",()->mediaCommand(0));addButton(controls,"Play / pause",()->mediaCommand(1));addButton(controls,"Next",()->mediaCommand(2));music.addView(controls,new LinearLayout.LayoutParams(-1,dp(46)));
        right.addView(music,new LinearLayout.LayoutParams(-1,-2));space(right,8);
        LinearLayout info=panel();notifText=text("Notifications",14,fg);notifText.setOnClickListener(v->navigate("notifications"));info.addView(notifText);
        LinearLayout shortcuts=row();addButton(shortcuts,"Internet",this::internet);addButton(shortcuts,"Controls",this::quick);info.addView(shortcuts,new LinearLayout.LayoutParams(-1,dp(46)));right.addView(info,new LinearLayout.LayoutParams(-1,-2));
        space(all,4);LinearLayout fav=row();fav.setPadding(dp(4),0,dp(4),0);
        Set<String> favorites=set("favorites");int count=0;
        for(AppCatalog.Entry e:apps){if(favorites.contains(e.pkg)&&!set("hidden").contains(e.pkg)&&count<5){addButton(fav,e.label,()->launch(e));count++;}}
        if(count==0){addButton(fav,"CarControl",()->launchPackage("com.carcontrol.sn"));addButton(fav,"Add favourites in Apps",()->navigate("apps"));}
        all.addView(fav,new LinearLayout.LayoutParams(-1,dp(48)));
        updateDrive();updateMedia();
    }
    private Set<String> set(String key){return new HashSet<>(prefs.getStringSet(key,Collections.emptySet()));}
    private void toggleSet(String key,String pkg){Set<String>s=set(key);if(!s.add(pkg))s.remove(pkg);prefs.edit().putStringSet(key,s).apply();}
    private void drawer(boolean showHidden){
        content.removeAllViews();LinearLayout searchRow=row();
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(fg);search.setHintTextColor(muted);search.setHint("Search installed apps");
        searchRow.addView(search,new LinearLayout.LayoutParams(0,dp(48),1));
        searchRow.addView(action(showHidden?"Visible apps":"Show hidden",()->drawer(!showHidden)));content.addView(searchRow);
        ScrollView scroll=new ScrollView(this);LinearLayout list=column();scroll.addView(list);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        apps=AppCatalog.read(this);
        Runnable fill=()->{
            list.removeAllViews();Set<String> hidden=set("hidden"),favorites=set("favorites");
            String q=search.getText().toString().toLowerCase(Locale.ROOT);int cols=getResources().getConfiguration().screenWidthDp>=720?5:3;
            LinearLayout line=null;int n=0;
            for(AppCatalog.Entry e:apps){
                if(hidden.contains(e.pkg)!=showHidden||!e.label.toLowerCase(Locale.ROOT).contains(q))continue;
                if(n%cols==0){line=row();list.addView(line,new LinearLayout.LayoutParams(-1,dp(88)));}
                LinearLayout item=panel();item.setPadding(dp(4),dp(5),dp(4),dp(5));item.setGravity(Gravity.CENTER);
                ImageView icon=new ImageView(this);try{icon.setImageDrawable(e.icon(getPackageManager()));}catch(Exception ignored){}item.addView(icon,new LinearLayout.LayoutParams(dp(34),dp(34)));
                TextView title=text((favorites.contains(e.pkg)?"★ ":"")+e.label,12,fg);title.setGravity(Gravity.CENTER);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);item.addView(title,new LinearLayout.LayoutParams(-1,0,1));
                item.setOnClickListener(v->launch(e));item.setOnLongClickListener(v->{appMenu(e,showHidden);return true;});
                weighted(line,item,1,-1);n++;
            }
            if(n==0)list.addView(text("No matching applications",16,muted));
            else if(n%cols!=0&&line!=null)for(int i=n%cols;i<cols;i++)weighted(line,new View(this),1,-1);
        };
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){fill.run();}public void afterTextChanged(Editable e){}});
        fill.run();
    }
    private void appMenu(AppCatalog.Entry e,boolean hidden){
        new AlertDialog.Builder(this).setTitle(e.label).setItems(new String[]{set("favorites").contains(e.pkg)?"Remove favourite":"Add favourite",hidden?"Unhide from drawer":"Hide from drawer","App info / uninstall","Open"},(d,w)->{
            if(w==0){toggleSet("favorites",e.pkg);drawer(hidden);}
            if(w==1){toggleSet("hidden",e.pkg);drawer(hidden);}
            if(w==2)openIntent(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+e.pkg)));
            if(w==3)launch(e);
        }).show();
    }
    private void launch(AppCatalog.Entry e){openIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(e.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
    private void launchPackage(String pkg){
        Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
        if(i==null){toast("Application not installed: "+pkg);return;}openIntent(i);
    }
    private void openIntent(Intent i){try{startActivity(i);}catch(Exception e){toast("No compatible activity on this head unit");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void navigation(){
        EditText t=new EditText(this);t.setSingleLine(true);t.setHint("Address or place name");
        new AlertDialog.Builder(this).setTitle("Set destination while parked").setView(t).setPositiveButton("Navigate",(a,b)->{
            String query=t.getText().toString().trim();if(!query.isEmpty())openIntent(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(query))));
        }).setNeutralButton("Open maps",(a,b)->openMaps()).setNegativeButton("Cancel",null).show();
    }
    private void openMaps(){openIntent(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q=")));}
    private void chooseMusic(){
        ArrayList<AppCatalog.Entry> a=new ArrayList<>();
        for(AppCatalog.Entry e:apps){String n=(e.pkg+" "+e.label).toLowerCase(Locale.ROOT);if(n.contains("music")||n.contains("spotify")||n.contains("radio")||n.contains("audio")||n.contains("vlc")||n.contains("player"))a.add(e);}
        if(a.isEmpty()){navigate("apps");return;}
        String[] names=new String[a.size()];for(int i=0;i<a.size();i++)names[i]=a.get(i).label;
        new AlertDialog.Builder(this).setTitle("Music applications").setItems(names,(d,w)->launch(a.get(w))).setNeutralButton("All apps",(d,w)->navigate("apps")).show();
    }
    private void updateMedia(){
        if(mediaTitle==null)return;media=null;
        if(NotificationBridge.connected())try{
            MediaSessionManager manager=(MediaSessionManager)getSystemService(MEDIA_SESSION_SERVICE);
            List<MediaController> list=manager.getActiveSessions(new ComponentName(this,NotificationBridge.class));
            for(MediaController m:list){PlaybackState s=m.getPlaybackState();if(s!=null&&s.getState()==PlaybackState.STATE_PLAYING){media=m;break;}}
            if(media==null&&!list.isEmpty())media=list.get(0);
        }catch(Exception ignored){}
        if(media==null){mediaTitle.setText("No active media");mediaSub.setText(NotificationBridge.connected()?"Open a music app":"Enable notification access for media controls");}
        else{
            MediaMetadata m=media.getMetadata();
            String title=m==null?null:m.getString(MediaMetadata.METADATA_KEY_TITLE),artist=m==null?null:m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            mediaTitle.setText(title==null?"Media session":title);mediaSub.setText(artist==null?media.getPackageName():artist);
        }
        if(notifText!=null)notifText.setText(NotificationBridge.connected()?"Notifications  ·  "+NotificationBridge.items().size()+" apps":"Notifications  ·  permission required");
    }
    private void mediaCommand(int cmd){
        updateMedia();
        if(media==null){if(!NotificationBridge.connected())openIntent(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));else chooseMusic();return;}
        try{MediaController.TransportControls c=media.getTransportControls();if(cmd==0)c.skipToPrevious();else if(cmd==2)c.skipToNext();else{PlaybackState s=media.getPlaybackState();if(s!=null&&s.getState()==PlaybackState.STATE_PLAYING)c.pause();else c.play();}}catch(Exception e){toast("Media app does not support this control");}
    }
    private void notifications(){
        LinearLayout panel=panel();heading(panel,"NOTIFICATIONS  /  PRIVACY");
        panel.addView(text(NotificationBridge.connected()?"Apps with active notifications (message text is not collected)":"Notification access is disabled",16,fg));space(panel,8);
        panel.addView(action("Notification access settings",()->openIntent(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        space(panel,8);panel.addView(action("Refresh",()->navigate("notifications")));space(panel,8);
        ScrollView sc=new ScrollView(this);LinearLayout rows=column();sc.addView(rows);
        for(String label:NotificationBridge.items()){TextView t=text(label,16,fg);t.setPadding(dp(10),dp(10),dp(10),dp(10));rows.addView(t);}
        panel.addView(sc,new LinearLayout.LayoutParams(-1,0,1));content.addView(panel,new LinearLayout.LayoutParams(-1,-1));
    }
    private void enableGps(){
        prefs.edit().putBoolean("gps",true).apply();
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},31);return;}startGps();
    }
    private void startGps(){
        if(!active||!isAwake()||page.equals("saver")||!prefs.getBoolean("gps",false)||checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return;
        stopGps();
        try{locationManager=(LocationManager)getSystemService(LOCATION_SERVICE);if(locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)){locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,listener,Looper.getMainLooper());gpsListening=true;}else toast("GPS is disabled in Android settings");}catch(Exception ignored){}
    }
    private void stopGps(){gpsListening=false;if(locationManager!=null)try{locationManager.removeUpdates(listener);}catch(Exception ignored){}latest=null;previous=null;}
    private void updateDrive(){
        if(dial==null)return;float speed=-1;
        if(latest!=null&&SystemClock.elapsedRealtimeNanos()-latest.getElapsedRealtimeNanos()<7000000000L&&latest.hasSpeed())speed=Math.max(0,latest.getSpeed()*3.6f);
        dial.update(speed,accent,fg,muted);
        if(tripText!=null)tripText.setText(String.format(Locale.getDefault(),"Visible-session trip %.1f km  ·  %d min",distance/1000,(SystemClock.elapsedRealtime()-tripStart)/60000));
    }
    private void updateStatus(){
        if(clock==null)return;clock.setText(format("HH:mm"));
        String net="Offline";
        try{ConnectivityManager c=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);Network n=c.getActiveNetwork();NetworkCapabilities cap=n==null?null:c.getNetworkCapabilities(n);
            if(cap!=null){String kind=cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobile":cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":"Network";net=kind+(cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?" · Online":" · Local / unverified");}
        }catch(Exception ignored){}
        status.setText(net);
    }
    private void internet(){
        if(Build.VERSION.SDK_INT>=29)openIntent(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY));
        else openIntent(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
    }
    private void quick(){
        LinearLayout p=column();p.setPadding(dp(20),dp(10),dp(20),dp(10));
        AudioManager a=(AudioManager)getSystemService(AUDIO_SERVICE);p.addView(text("Media volume",16,-1));
        SeekBar volume=new SeekBar(this);volume.setMax(a.getStreamMaxVolume(AudioManager.STREAM_MUSIC));volume.setProgress(a.getStreamVolume(AudioManager.STREAM_MUSIC));p.addView(volume);
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int n,boolean user){if(user)try{a.setStreamVolume(AudioManager.STREAM_MUSIC,n,0);}catch(Exception ignored){}}});
        p.addView(text("Launcher brightness (not system-wide)",16,-1));SeekBar br=new SeekBar(this);br.setMax(95);br.setProgress(prefs.getInt("brightness",100)-5);p.addView(br);
        br.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int n,boolean user){if(user){prefs.edit().putInt("brightness",n+5).apply();brightness();}}});
        for(String s:new String[]{"Internet settings","Wi-Fi settings","Bluetooth settings","Android settings"}){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->{if(s.equals("Internet settings"))internet();else openIntent(new Intent(s.equals("Wi-Fi settings")?Settings.ACTION_WIFI_SETTINGS:s.equals("Bluetooth settings")?Settings.ACTION_BLUETOOTH_SETTINGS:Settings.ACTION_SETTINGS));});p.addView(b);}
        new AlertDialog.Builder(this).setTitle("Quick controls").setView(p).setPositiveButton("Done",null).show();
    }
    private void brightness(){WindowManager.LayoutParams p=getWindow().getAttributes();int n=prefs.getInt("brightness",100);p.screenBrightness=n==100?-1f:n/100f;getWindow().setAttributes(p);}
    private void settings(){
        ScrollView sc=new ScrollView(this);LinearLayout p=panel();sc.addView(p);content.addView(sc,new LinearLayout.LayoutParams(-1,-1));
        heading(p,"PERSONALIZATION");
        setting(p,"Theme  ·  "+new String[]{"Midnight","Luxury","Emerald","Daylight"}[Math.max(0,Math.min(3,theme))],()->choices("Dashboard theme",new String[]{"Midnight","Luxury","Emerald","Daylight"},i->{prefs.edit().putInt("theme",i).apply();render();navigate("settings");}));
        setting(p,"Wallpaper  ·  "+prefs.getString("wall","gradient"),()->choices("Wallpaper engine",new String[]{"Built-in static gradient","Built-in animated ambient","Import photo","Import video (silent loop)","Set imported photo as Android wallpaper"},i->{
            if(i<2){prefs.edit().putString("wall",i==0?"gradient":"animated").apply();render();navigate("settings");}
            else if(i<4)pickWallpaper(i==3);else systemWallpaper();
        }));
        setting(p,"Screensaver  ·  "+(prefs.getInt("idle",0)==0?"Off":prefs.getInt("idle",0)+" min"),()->choices("Launcher idle clock (Android sleep still takes priority)",new String[]{"Off","1 minute","3 minutes","5 minutes","10 minutes"},i->{prefs.edit().putInt("idle",new int[]{0,1,3,5,10}[i]).apply();navigate("settings");}));
        setting(p,"Preview ambient clock",this::showSaver);
        setting(p,"Android system screensaver settings",()->openIntent(new Intent(Settings.ACTION_DREAM_SETTINGS)));
        heading(p,"SYSTEM & ACCESS");
        setting(p,"Choose default Home launcher / restore original",()->openIntent(new Intent(Settings.ACTION_HOME_SETTINGS)));
        setting(p,"Notifications and media permission",()->openIntent(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        setting(p,"GPS speedometer  ·  "+(prefs.getBoolean("gps",false)?"Enabled":"Disabled"),()->{
            if(prefs.getBoolean("gps",false)){prefs.edit().putBoolean("gps",false).apply();stopGps();}else enableGps();navigate("settings");
        });
        setting(p,"Internet, Wi-Fi, Bluetooth and volume",this::quick);
        setting(p,"All installed applications (Android settings)",()->openIntent(new Intent(Settings.ACTION_APPLICATION_SETTINGS)));
        setting(p,"Android system settings",()->openIntent(new Intent(Settings.ACTION_SETTINGS)));
        setting(p,"CarControl diagnostics",()->launchPackage("com.carcontrol.sn"));
        heading(p,"ABOUT");
        TextView about=text("CarOS-CN 0.1.0 · Native offline-first launcher\nNo root, CAN writes, wake locks, or background tracking. Configure while parked. GPS speed is an estimate; factory gauges and reverse display remain authoritative.",14,muted);p.addView(about);
    }
    private void setting(LinearLayout p,String s,Runnable r){p.addView(action(s,r),new LinearLayout.LayoutParams(-1,dp(52)));space(p,6);}
    private interface Pick {void choose(int i);}
    private void choices(String title,String[] labels,Pick callback){new AlertDialog.Builder(this).setTitle(title).setItems(labels,(d,i)->callback.choose(i)).setNegativeButton("Cancel",null).show();}
    private void pickWallpaper(boolean movie){
        if(importing)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(movie?"video/*":"image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(i,movie?42:41);}catch(Exception e){try{startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType(movie?"video/*":"image/*").addCategory(Intent.CATEGORY_OPENABLE),movie?42:41);}catch(Exception ex){toast("No file picker installed. Built-in wallpapers are available.");}}
    }
    @Override protected void onActivityResult(int r,int result,Intent data){
        super.onActivityResult(r,result,data);if((r!=41&&r!=42)||result!=RESULT_OK||data==null||data.getData()==null||importing)return;
        importing=true;Uri uri=data.getData();boolean movie=r==42;toast("Importing local wallpaper");
        io.execute(()->{String error=null;try{WallpaperFiles.copy(this,uri,movie);}catch(Exception e){error=e.getMessage();}final String message=error;runOnUiThread(()->{importing=false;if(isDestroyed())return;if(message!=null){toast("Import failed: "+message);return;}prefs.edit().putString("wall",movie?"video":"image").apply();render();navigate("settings");});});
    }
    private void systemWallpaper(){
        File file=WallpaperFiles.image(this);if(!file.isFile()){toast("Import a photo first");return;}
        new AlertDialog.Builder(this).setTitle("Change Android system wallpaper?").setMessage("This changes the wallpaper outside CarOS too.").setPositiveButton("Apply",(d,w)->io.execute(()->{
            try(java.io.FileInputStream input=new java.io.FileInputStream(file)){WallpaperManager.getInstance(this).setStream(input);runOnUiThread(()->toast("System wallpaper applied"));}catch(Exception e){runOnUiThread(()->toast("System wallpaper blocked by firmware"));}
        })).setNegativeButton("Cancel",null).show();
    }
    private void startVideo(SurfaceTexture texture){
        if(texture==null||!active||!isAwake()||page.equals("saver")||videoPlayer!=null)return;
        try{
            MediaPlayer player=new MediaPlayer();videoPlayer=player;videoSurface=new Surface(texture);
            player.setDataSource(WallpaperFiles.video(this).getAbsolutePath());player.setSurface(videoSurface);player.setVolume(0,0);player.setLooping(true);
            player.setOnPreparedListener(p->{if(videoPlayer==p&&active&&isAwake()&&!page.equals("saver")){try{p.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);p.start();}catch(Exception e){releaseVideo();}}});
            player.setOnErrorListener((p,w,e)->{if(videoPlayer==p)releaseVideo();return true;});player.prepareAsync();
        }catch(Exception e){releaseVideo();}
    }
    private void releaseVideo(){MediaPlayer p=videoPlayer;videoPlayer=null;if(p!=null)try{p.release();}catch(Exception ignored){}if(videoSurface!=null){videoSurface.release();videoSurface=null;}}
    private void showSaver(){
        if(page.equals("saver"))return;page="saver";stopGps();releaseVideo();background.running(false);shell.setVisibility(View.GONE);
        saverClock=text(format("HH:mm")+"\n"+format("EEE, dd MMM"),48,0xffbad1e8);saverClock.setGravity(Gravity.CENTER);saverClock.setBackgroundColor(0xff070b11);
        root.addView(saverClock,new FrameLayout.LayoutParams(-1,-1));saverClock.setOnClickListener(v->exitSaver());
    }
    private void exitSaver(){if(saverClock!=null){root.removeView(saverClock);saverClock=null;}navigate("home");if(active&&isAwake())startGps();}
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)lastTouch=SystemClock.elapsedRealtime();return super.dispatchTouchEvent(e);}
    @Override protected void onResume(){
        super.onResume();active=true;apps=AppCatalog.read(this);lastTouch=SystemClock.elapsedRealtime();brightness();
        if(page.equals("home"))navigate("home");else if(page.equals("apps"))navigate("apps");else if(page.equals("saver"))exitSaver();
        else if(page.equals("notifications"))navigate("notifications");
        background.running(isAwake());if(video!=null&&video.isAvailable())startVideo(video.getSurfaceTexture());
        startGps();h.removeCallbacks(tick);h.post(tick);
    }
    @Override protected void onPause(){active=false;h.removeCallbacks(tick);stopGps();releaseVideo();if(background!=null)background.running(false);super.onPause();}
    @Override protected void onDestroy(){h.removeCallbacksAndMessages(null);stopGps();releaseVideo();io.shutdownNow();if(background!=null)background.running(false);if(powerReceiverRegistered)try{unregisterReceiver(powerReceiver);}catch(Exception ignored){}super.onDestroy();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(page.equals("saver"))exitSaver();else navigate("home");}
    @Override public void onBackPressed(){if(page.equals("saver"))exitSaver();else if(!page.equals("home"))navigate("home");else super.onBackPressed();}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==31&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)startGps();}
}
