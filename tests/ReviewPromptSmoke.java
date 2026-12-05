package org.oxideshift.corner;

final class ReviewPromptSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        long h=60*60*1000L;
        // First ask after three hours of game time, a second after ten more, then never; a review or "don't ask" ends it.
        check(!ReviewPrompt.due(2*h,0,0,false),"not before three hours");
        check(ReviewPrompt.due(3*h,0,0,false),"three hours: ask");
        check(!ReviewPrompt.due(12*h,3*h,1,false),"not again before ten more hours");
        check(ReviewPrompt.due(13*h,3*h,1,false),"ten more hours: ask once more");
        check(!ReviewPrompt.due(100*h,13*h,2,false),"never a third time");
        check(!ReviewPrompt.due(100*h,0,0,true),"review left or don't ask again: never");
        check(ReviewPrompt.URL.equals("https://recompa.app/port/fightnight3ogx/"),"Recompa page");
        System.out.println("Review ask: three hours, once more after ten, never after a review or don't ask again");
    }
}
