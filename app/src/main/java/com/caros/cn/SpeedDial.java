package com.caros.cn;
import android.content.Context;
import android.graphics.*;
import android.view.View;
final class SpeedDial extends View {
    private final Paint p=new Paint(3);private float speed=-1;private int accent=0xff82c5ff,fg=-1,muted=0xffa6b9cf;
    SpeedDial(Context c){super(c);setContentDescription("GPS speed estimate, not a replacement for vehicle speedometer");}
    void update(float k,int a,int f,int m){if(speed==k&&accent==a&&fg==f&&muted==m)return;speed=k;accent=a;fg=f;muted=m;invalidate();}
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),r=Math.min(w*.38f,h*.40f),x=w*.5f,y=h*.53f;
        if(r<10)return;RectF arc=new RectF(x-r,y-r,x+r,y+r);
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(4,r*.07f));p.setColor(0x387c9abb);c.drawArc(arc,140,260,false,p);
        p.setColor(accent);if(speed>=0)c.drawArc(arc,140,260*Math.min(1,speed/160f),false,p);
        p.setStrokeWidth(1.5f);p.setStrokeCap(Paint.Cap.BUTT);p.setColor(muted);
        for(int i=0;i<=16;i++){double a=Math.toRadians(140+i*260/16.0);float r1=r*(i%4==0?.81f:.87f),r2=r*.92f;c.drawLine(x+(float)Math.cos(a)*r1,y+(float)Math.sin(a)*r1,x+(float)Math.cos(a)*r2,y+(float)Math.sin(a)*r2,p);}
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setColor(fg);p.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));p.setTextSize(r*.73f);c.drawText(speed<0?"—":String.valueOf(Math.round(speed)),x,y+r*.15f,p);
        p.setTypeface(Typeface.DEFAULT);p.setTextSize(r*.16f);p.setColor(muted);c.drawText("km/h  ·  GPS",x,y+r*.42f,p);
        p.setTextSize(r*.135f);c.drawText(speed<0?"NO CURRENT FIX":"ESTIMATE",x,y+r*.70f,p);
    }
}
