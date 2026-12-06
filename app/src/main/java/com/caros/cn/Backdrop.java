package com.caros.cn;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Backdrop extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private int theme=0;private boolean animated,running;
    private Bitmap image;
    Backdrop(Context c){super(c);}
    void configure(int style,boolean motion,Bitmap b){theme=style;animated=motion;image=b;invalidate();}
    void running(boolean b){running=b;invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight();if(w==0||h==0)return;
        if(image!=null&&!image.isRecycled()){
            float scale=Math.max(w/image.getWidth(),h/image.getHeight());
            float iw=image.getWidth()*scale,ih=image.getHeight()*scale;
            p.setShader(null);c.drawBitmap(image,null,new RectF((w-iw)/2,(h-ih)/2,(w+iw)/2,(h+ih)/2),p);return;
        }
        int[] colors=theme==1?new int[]{0xff201a17,0xff514130,0xff120f12}:theme==2?new int[]{0xff0a1615,0xff17443d,0xff050d12}:theme==3?new int[]{0xffdddfe2,0xfff2e9db,0xffb9c9dc}:new int[]{0xff080f1d,0xff1b3350,0xff070d18};
        p.setShader(new LinearGradient(0,0,w,h,colors,null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
        if(animated){
            float phase=(android.os.SystemClock.uptimeMillis()%18000)/18000f*(float)Math.PI*2;
            for(int i=0;i<2;i++){
                float x=w*(.5f+.28f*(float)Math.sin(phase+i*2.2)),y=h*(.5f+.4f*(float)Math.cos(phase+i*1.8));
                int color=theme==1?0x55dba86d:theme==2?0x5577e8c0:theme==3?0x557095ce:0x5585b9ff;
                p.setShader(new RadialGradient(x,y,Math.max(w,h)*.55f,color,0x00000000,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
            }
        }
        p.setShader(null);
        if(animated&&running)postInvalidateDelayed(80);
    }
}
