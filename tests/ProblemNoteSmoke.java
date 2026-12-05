package org.oxideshift.corner;

final class ProblemNoteSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        // The player's note on a problem report: one line, their own words, nothing that reaches a person.
        check(CrashReports.cleanNote("  The crowd went quiet\nin round 3  ").equals("The crowd went quiet in round 3"),"one line, trimmed");
        check(CrashReports.cleanNote("Plus de son au round 2, écran OK").equals("Plus de son au round 2, écran OK"),"accents kept");
        check(CrashReports.cleanNote("mail me at someone.name@example.com please").equals("mail me at <email> please"),"e-mail removed");
        check(CrashReports.cleanNote("see https://example.com/clip and www.example.org").equals("see <link> and <link>"),"links removed");
        check(CrashReports.cleanNote("call +1 (555) 123-4567 anytime").equals("call <number> anytime"),"phone number removed");
        check(CrashReports.cleanNote("round 3 at 2:15, 60 FPS").equals("round 3 at 2:15, 60 FPS"),"short numbers kept");
        check(CrashReports.cleanNote(new String(new char[400]).replace('\0','a')).length()==CrashReports.NOTE_CHARS,"280 characters");
        check(CrashReports.cleanNote(" \t\n ").isEmpty() && CrashReports.cleanNote(null).isEmpty(),"empty note is left out");
        System.out.println("Problem note: one line, accents kept, e-mail, links and phone numbers removed, 280 characters");
    }
}
