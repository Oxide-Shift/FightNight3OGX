package org.oxideshift.corner;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class LangSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static android.content.SharedPreferences prefs(Map<String,Integer> values){
        return (android.content.SharedPreferences)java.lang.reflect.Proxy.newProxyInstance(LangSmoke.class.getClassLoader(),
                new Class[]{android.content.SharedPreferences.class},(p,m,a)->{
                    if(m.getName().equals("getInt"))return values.getOrDefault((String)a[0],(Integer)a[1]);
                    return a!=null && a.length==2?a[1]:null;
                });
    }
    public static void main(String[] args){
        Map<String,Integer> v=new HashMap<>();
        Locale.setDefault(Locale.FRANCE);
        check(Lang.launcher(prefs(v)).equals(Lang.FR),"device French");
        Locale.setDefault(Locale.GERMANY);
        check(Lang.launcher(prefs(v)).equals(Lang.EN),"other device languages fall back to English");
        v.put(Lang.KEY,2);check(Lang.launcher(prefs(v)).equals(Lang.FR),"picked French");
        v.put(Lang.KEY,1);Locale.setDefault(Locale.FRANCE);check(Lang.launcher(prefs(v)).equals(Lang.EN),"picked English beats the device");
        // Game text: the US disc is English only; a European disc follows the launcher unless set apart.
        v.put(Lang.KEY,2);
        check(Lang.game(prefs(v),false).equals(Lang.EN),"US disc stays English");
        check(Lang.game(prefs(v),true).equals(Lang.FR),"European disc follows the launcher");
        v.put(Lang.GAME_KEY,1);check(Lang.game(prefs(v),true).equals(Lang.EN),"game set apart");
        check(Lang.xbox(Lang.FR)==4 && Lang.xbox(Lang.EN)==1,"Xbox numbering");
        check(Lang.tr(Lang.FR,"ENTER THE RING").equals("MONTER SUR LE RING") && Lang.tr(Lang.EN,"ENTER THE RING").equals("ENTER THE RING"),"lookup");
        check(Lang.tr(Lang.FR,"No such text").equals("No such text"),"untranslated stays English");
        check(Lang.counts(Lang.FR,"Stage 3 of 4 · Compile  ·  162 / 260 units  ·  62% of Compile")
                .equals("Étape 3 sur 4 · Compilation  ·  162 / 260 unités  ·  62 % de Compilation"),"progress line");
        check(Lang.counts(Lang.FR,"3.24 / 7.29 GiB copied").equals("3,24 / 7,29 Gio copiés"),"decimal comma and units");
        check(Lang.counts(Lang.FR,"Installing disc files · 640 / 901 files").equals("Installation des fichiers du disque · 640 / 901 fichiers"),"phrase before unit");
        // Every launcher text the menu shows has French.
        for(String key:new String[]{"FIGHT SETUP","CHOOSE DISC FILE","PREPARE GAME","RESUME BOUT","End session","Check for updates","Settings",
                "LANGUAGE","Launcher language","Game language","FRAME RATE","GRAPHICS QUALITY","Advanced graphics","Save & sound",
                "Controller buttons","Privacy","Launcher animations","GAME READY","Compiling the game","TURN YOUR DEVICE","Show setup anyway",
                "Report a problem","What went wrong in the last game?","Sound","Graphics","Controls","Speed or stutter","Something else",
                "Send problem report?","Send these details about your last game to the FightNight3OGX project server?",
                "Tell us what happened (optional)","Skip note","Continue",
                "A few words help find the problem. Please don't include your name, e-mail or other personal details.",
                "What happened? For example: the punches and crowd went quiet in round 3.",
                "Enjoying Fight Night Round 3 OGX?","Rate it on Recompa","Not now","Don't ask again",
                "Rate it on Recompa: give it stars and say how it runs on your device (Perfect, Playable with issues or Doesn't work). It takes a few seconds and opens in your browser."})
            check(Lang.translated(key),"missing French: "+key);
        System.out.println("Launcher language choice, game language, French lookups and progress wording passed");
    }
}
