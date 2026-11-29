package org.oxideshift.corner;

import java.util.HashMap;
import java.util.Map;

final class BreadcrumbSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static android.content.SharedPreferences prefs(Map<String,Object> values){
        return (android.content.SharedPreferences)java.lang.reflect.Proxy.newProxyInstance(BreadcrumbSmoke.class.getClassLoader(),
                new Class[]{android.content.SharedPreferences.class},(p,m,a)->{
                    if(m.getName().startsWith("get") && a!=null && a.length==2)return values.containsKey((String)a[0])?values.get((String)a[0]):a[1];
                    return null;
                });
    }
    public static void main(String[] args){
        // The app (100) runs the game (200) and, during Prepare game, python (300) with two compiler workers (301, 302).
        Map<Integer,Integer> parent=new HashMap<>();Map<Integer,Long> rss=new HashMap<>();
        parent.put(100,1);rss.put(100,90_000L);
        parent.put(200,100);rss.put(200,700_000L);
        parent.put(300,100);rss.put(300,60_000L);
        parent.put(301,300);rss.put(301,900_000L);
        parent.put(302,300);rss.put(302,1_100_000L);
        parent.put(400,1);rss.put(400,5_000_000L);    // someone else's process: never counted
        parent.put(500,999);rss.put(500,7L);          // parent already gone
        check(Breadcrumb.sumBelow(100,parent,rss)==700_000L+60_000L+900_000L+1_100_000L,"children and grandchildren, not the app or strangers");
        parent.put(600,601);parent.put(601,600);rss.put(600,1L);
        check(Breadcrumb.sumBelow(100,parent,rss)==2_760_000L,"a parent loop cannot hang or count");
        // Only a breadcrumb written shortly before the exit describes it.
        long exit=1_000_000_000L;
        Map<String,Object> v=new HashMap<>();
        v.put("activity",Breadcrumb.PREPARE);v.put("stage",2);v.put("rss",3_000_000L);v.put("peak",3_500_000L);v.put("updated",exit-12_000L);
        Map<String,Object> near=Breadcrumb.near(prefs(v),exit);
        check("prepare".equals(near.get("last_activity")) && Integer.valueOf(2).equals(near.get("last_stage"))
                && Long.valueOf(3_000_000L).equals(near.get("child_rss_kib")) && Long.valueOf(3_500_000L).equals(near.get("child_peak_rss_kib"))
                && Integer.valueOf(12).equals(near.get("breadcrumb_age_s")),"recent prepare breadcrumb "+near);
        v.put("updated",exit-600_000L);
        check(Breadcrumb.near(prefs(v),exit).isEmpty(),"ten minutes old: belongs to an earlier run");
        v.put("updated",exit-5_000L);v.put("activity",Breadcrumb.SETUP);v.put("rss",0L);v.put("peak",0L);
        near=Breadcrumb.near(prefs(v),exit);
        check(near.size()==2 && "setup".equals(near.get("last_activity")) && !near.containsKey("last_stage"),"setup carries no stage or memory "+near);
        check(Breadcrumb.near(prefs(new HashMap<>()),exit).isEmpty(),"no breadcrumb yet");
        System.out.println("Breadcrumb child memory tree and exit matching passed");
    }
}
