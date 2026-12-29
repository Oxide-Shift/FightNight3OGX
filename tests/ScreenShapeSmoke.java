package org.oxideshift.corner;

/** A new install on a 4:3 screen starts with the 4:3 picture; a saved choice is never changed. */
public final class ScreenShapeSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        int[][] wide={{1920,1080},{1080,1920},{2400,1080},{1280,800},{0,0}},original={{1024,768},{768,1024},{1240,1080},{1080,1080},{2160,1440}};
        for(int[] s:wide)check(ScreenShape.fit(s[0],s[1])==ScreenShape.WIDE,s[0]+"x"+s[1]+" is widescreen");
        for(int[] s:original)check(ScreenShape.fit(s[0],s[1])==ScreenShape.ORIGINAL,s[0]+"x"+s[1]+" is nearer 4:3");
        VulkanSupportSmoke.Prefs fresh=new VulkanSupportSmoke.Prefs();
        ScreenShape.chooseDefault(fresh,1024,768);
        check(fresh.getInt(ScreenShape.KEY,9)==ScreenShape.ORIGINAL,"a 4:3 screen starts in 4:3");
        VulkanSupportSmoke.Prefs chosen=new VulkanSupportSmoke.Prefs();chosen.edit().putInt(ScreenShape.KEY,ScreenShape.WIDE).apply();
        ScreenShape.chooseDefault(chosen,1024,768);
        check(chosen.getInt(ScreenShape.KEY,9)==ScreenShape.WIDE,"the player's widescreen stays");
        ScreenShape.chooseDefault(fresh,1920,1080);
        check(fresh.getInt(ScreenShape.KEY,9)==ScreenShape.ORIGINAL,"and so does 4:3");
        System.out.println("ScreenShapeSmoke passed");
    }
}
