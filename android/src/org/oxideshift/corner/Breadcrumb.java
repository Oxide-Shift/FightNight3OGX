package org.oxideshift.corner;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** What the app was doing, kept on disk so a report about an exit Android caused (a low-memory kill takes the
 *  launcher and the game together, before either can report) can say where it happened: Fight Setup, a disc import,
 *  Prepare game and its stage, or a game and whether a bout was live, plus how much memory the app's child
 *  processes (the game, or the compiler and its workers) were using. Written when the activity changes and every
 *  30 s; children are sampled every 5 s while a game or a build runs. Only these numbers and labels; nothing else. */
final class Breadcrumb {
    static final String STORE="last-activity";
    static final String SETUP="setup",IMPORT="import",PREPARE="prepare",BOUT="bout",GAME="game";
    private static final long WRITE_MS=30000,SAMPLE_MS=5000,NEAR_BEFORE_MS=90000,NEAR_AFTER_MS=5000;
    private final SharedPreferences store;
    private String activity="";
    private int stage=-2;
    private long rss,peak,lastWrite,lastSample;

    Breadcrumb(Context context){store=context.getSharedPreferences(STORE,Context.MODE_PRIVATE);}

    /** From the launcher's refresh (every 750 ms). sample: a game or a build is running, so measure the children. */
    void observe(String now,int buildStage,boolean sample){
        long time=System.currentTimeMillis();
        boolean moved=!now.equals(activity);
        boolean changed=moved || buildStage!=stage;
        if(moved){peak=0;rss=0;}
        activity=now;stage=buildStage;
        if(sample && time-lastSample>=SAMPLE_MS){
            lastSample=time;
            rss=childrenRssKib();peak=Math.max(peak,rss);
        }
        if(changed || time-lastWrite>=WRITE_MS){
            lastWrite=time;
            store.edit().putString("activity",activity).putInt("stage",stage).putLong("rss",rss).putLong("peak",peak)
                    .putLong("updated",time).apply();
        }
    }

    /** The breadcrumb as report fields, if it was written shortly before this exit (otherwise it belongs to an
     *  earlier run and says nothing about this one). */
    static Map<String,Object> near(SharedPreferences store,long exitTime){
        Map<String,Object> out=new LinkedHashMap<>();
        long updated=store.getLong("updated",0);
        String activity=store.getString("activity","");
        if(updated<=0 || activity.isEmpty() || updated<exitTime-NEAR_BEFORE_MS || updated>exitTime+NEAR_AFTER_MS)return out;
        out.put("last_activity",activity);
        int stage=store.getInt("stage",-1);
        if(PREPARE.equals(activity) && stage>=0 && stage<=3)out.put("last_stage",stage);
        long rss=store.getLong("rss",0),peak=store.getLong("peak",0);
        if(rss>0)out.put("child_rss_kib",rss);
        if(peak>0)out.put("child_peak_rss_kib",peak);
        out.put("breadcrumb_age_s",(int)Math.max(0,Math.min(600,(exitTime-updated)/1000)));
        return out;
    }

    /** Resident memory of every process below this one (the game host, or python and the compiler workers). */
    static long childrenRssKib(){
        Map<Integer,Integer> parent=new HashMap<>();
        Map<Integer,Long> rss=new HashMap<>();
        File[] all=new File("/proc").listFiles();
        if(all==null)return 0;
        for(File dir:all){
            String name=dir.getName();
            if(name.isEmpty() || !Character.isDigit(name.charAt(0)))continue;
            try{
                int pid=Integer.parseInt(name);
                String stat=new String(Files.readAllBytes(new File(dir,"stat").toPath()),StandardCharsets.US_ASCII);
                int close=stat.lastIndexOf(')');
                if(close<0)continue;
                String[] fields=stat.substring(close+2).split(" ");
                parent.put(pid,Integer.parseInt(fields[1]));
                for(String line:Files.readAllLines(new File(dir,"status").toPath(),StandardCharsets.US_ASCII))
                    if(line.startsWith("VmRSS:")){rss.put(pid,Long.parseLong(line.replaceAll("[^0-9]","")));break;}
            }catch(Exception gone){/* the process ended while we read it */}
        }
        return sumBelow(android.os.Process.myPid(),parent,rss);
    }

    /** Pure: total of rss over every descendant of root (root itself excluded). */
    static long sumBelow(int root,Map<Integer,Integer> parent,Map<Integer,Long> rss){
        long total=0;
        for(Map.Entry<Integer,Integer> e:parent.entrySet()){
            int pid=e.getKey();
            if(pid==root)continue;
            int up=e.getValue(),guard=0;
            while(up!=root && up>1 && guard++<64){Integer next=parent.get(up);if(next==null)break;up=next;}
            if(up==root)total+=rss.getOrDefault(pid,0L);
        }
        return total;
    }
}
