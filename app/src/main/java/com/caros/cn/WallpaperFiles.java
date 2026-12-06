package com.caros.cn;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import java.io.*;
final class WallpaperFiles {
    static File image(Context c){return new File(c.getFilesDir(),"wallpaper-image");}
    static File video(Context c){return new File(c.getFilesDir(),"wallpaper-video.mp4");}
    static Bitmap decode(File f,int maxW,int maxH){
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),o);
        if(o.outWidth<=0||o.outHeight<=0)return null;
        int sample=1;while(o.outWidth/sample>maxW*2||o.outHeight/sample>maxH*2)sample*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=sample;o.inPreferredConfig=Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(f.getPath(),o);
    }
    static void copy(Context c,Uri uri,boolean video)throws IOException{
        File dst=video?video(c):image(c),tmp=new File(c.getFilesDir(),"wallpaper-import.tmp");
        long max=video?80L*1024*1024:20L*1024*1024;
        try{
            try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){
                if(in==null)throw new IOException("Cannot open selected file");
                byte[] b=new byte[32768];long n=0;int r;
                while((r=in.read(b))!=-1){n+=r;if(n>max)throw new IOException("File exceeds size limit");out.write(b,0,r);}
                if(n==0)throw new IOException("Empty file");
            }
            if(!video){
                Bitmap check=decode(tmp,1600,900);if(check==null)throw new IOException("Unsupported image");check.recycle();
            }else{
                android.media.MediaMetadataRetriever m=new android.media.MediaMetadataRetriever();
                try{m.setDataSource(tmp.getAbsolutePath());if(!"yes".equals(m.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))throw new IOException("No video track");}
                catch(RuntimeException e){throw new IOException("Unsupported video",e);}finally{try{m.release();}catch(Exception ignored){}}
            }
            if(!tmp.renameTo(dst))throw new IOException("Cannot install imported wallpaper");
        }finally{tmp.delete();}
    }
}
