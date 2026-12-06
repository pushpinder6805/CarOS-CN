package com.caros.cn;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import java.util.*;
final class AppCatalog {
    static final class Entry {
        final String pkg,label;final ComponentName component;final ResolveInfo info;
        Entry(ResolveInfo r,PackageManager pm){info=r;pkg=r.activityInfo.packageName;component=new ComponentName(pkg,r.activityInfo.name);label=r.loadLabel(pm).toString();}
        Drawable icon(PackageManager pm){return info.loadIcon(pm);}
    }
    static List<Entry> read(Context c){
        ArrayList<Entry> out=new ArrayList<>();HashSet<String> seen=new HashSet<>();
        PackageManager pm=c.getPackageManager();
        Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo r:pm.queryIntentActivities(i,0)){
            if(r.activityInfo==null||r.activityInfo.packageName.equals(c.getPackageName()))continue;
            if(seen.add(r.activityInfo.packageName))out.add(new Entry(r,pm));
        }
        out.sort((a,b)->a.label.compareToIgnoreCase(b.label));return out;
    }
}
