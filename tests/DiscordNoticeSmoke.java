package org.oxideshift.corner;

import java.util.Arrays;

final class DiscordNoticeSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        check(DiscordNotice.due(false,true,true),"a set-up player is invited");
        check(!DiscordNotice.due(true,true,true),"only once");
        check(!DiscordNotice.due(false,false,true),"not before the game is ready");
        check(!DiscordNotice.due(false,true,false),"not before the first game");
        check(DiscordNotice.URL.equals("https://oxideshift.com/discord"),"the project's own address");
        for(String text:new String[]{DiscordNotice.TITLE,DiscordNotice.TEXT,DiscordNotice.JOIN,DiscordNotice.NO_BROWSER,"Join our Discord","Not now",DiscImport.OWN_APP,DiscImport.OWN_SOURCE})
            check(!Lang.tr(Lang.FR,text).equals(text),"French: "+text);
        // Files players picked instead of the disc.
        check(DiscImport.noDisc(Arrays.asList("META-INF/A.RSA","AndroidManifest.xml","classes.dex")).equals(DiscImport.OWN_APP),"an APK");
        check(DiscImport.noDisc(Arrays.asList("FightNight3OGX-84.7.0/","FightNight3OGX-84.7.0/android/AndroidManifest.xml")).equals(DiscImport.OWN_SOURCE),"our source ZIP");
        check(DiscImport.noDisc(Arrays.asList("readme.txt")).startsWith("This ZIP contains no Xbox ISO"),"any other ZIP");
        System.out.println("Discord invitation: once, after setup and a first game; the app's own files are named when picked as a disc");
    }
}
