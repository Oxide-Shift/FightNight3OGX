package org.oxideshift.corner;

/** "Later" to the backup folder question lasts a week. */
public final class FolderAskSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        VulkanSupportSmoke.Prefs p=new VulkanSupportSmoke.Prefs();long now=1_800_000_000_000L,day=24*60*60*1000L;
        check(FolderAsk.due(p,now),"asked the first time");
        FolderAsk.asked(p,now);
        check(!FolderAsk.due(p,now+1000),"not at the next start");
        check(!FolderAsk.due(p,now+6*day),"not within the week");
        check(FolderAsk.due(p,now+7*day),"again after a week");
        check(FolderAsk.due(p,now-day),"a clock set back does not silence it");
        System.out.println("FolderAskSmoke passed");
    }
}
