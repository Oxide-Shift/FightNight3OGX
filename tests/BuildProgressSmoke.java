package org.oxideshift.corner;

final class BuildProgressSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        BuildProgress p=new BuildProgress();
        p.begin(1000,"Opening Xbox ISO");
        BuildProgress.Snapshot s=p.snapshot();
        check(s.state==BuildProgress.State.RUNNING && s.operation.equals("Opening disc file") && !s.measured() && s.stage==-1,"opening");
        p.accept("Copying disc · 3318 / 7463 MiB",2000);s=p.snapshot();
        check(s.operation.equals("Copying disc") && s.counts().equals("3.24 / 7.29 GiB copied") && Math.abs(s.fraction()-3318f/7463f)<1e-4,"copy "+s.counts());
        p.accept("Verifying copied disc",3000);s=p.snapshot();
        check(s.operation.equals("Verifying the disc") && !s.measured(),"verify");
        // The compiler starts while files are still being installed: the build takes the bay, the import moves aside.
        p.accept("Preparing compiler tools: 2048 / 40960 KiB",4000);s=p.snapshot();
        check(s.stage==0 && s.stageLabel().equals("Stage 1 of 4 · Prepare") && s.counts().equals("2.0 / 40.0 MiB"),"tools "+s.counts());
        p.accept("Installing disc · 400 / 901",4100);s=p.snapshot();
        check(s.stage==0 && s.alongside.equals("Installing disc files · 400 / 901 files"),"alongside "+s.alongside);
        p.accept("Translating Xbox functions: 24480 / 39480",5000);s=p.snapshot();
        check(s.stage==1 && s.counts().equals("24,480 / 39,480 functions") && s.operation.equals("Translating Xbox functions"),"translate");
        p.accept("Compiling Xbox game: 0 / 260 (8 workers)",6000);s=p.snapshot();
        check(s.stage==2 && s.counts().equals("0 / 260 units") && s.fraction()==0f,"compile start");
        p.accept("Compiling Xbox game: 162 / 260",7000);s=p.snapshot();
        check(s.counts().equals("162 / 260 units") && s.lastCount==7000,"compile");
        // A late translation line cannot move the plates backwards.
        p.accept("Writing translated Xbox functions",7100);
        check(p.snapshot().stage==2,"stages only move forward");
        p.accept("Linking optimized game and renderer",8000);s=p.snapshot();
        check(s.stage==3 && !s.measured() && s.operation.equals("Linking the game library"),"link");
        check(BuildProgress.elapsed(s.elapsed(66000)).equals("1:05"),"elapsed");
        p.finish(true,"Xbox game ready",9000);s=p.snapshot();
        check(s.state==BuildProgress.State.READY && s.elapsed(99999)==8000 && s.outcome.equals("Xbox game ready"),"ready");
        p.accept("Compiling Xbox game: 1 / 260",9500);
        check(p.snapshot().state==BuildProgress.State.READY,"no updates after the end");
        p.clear();check(p.snapshot().state==BuildProgress.State.IDLE,"cleared");
        // Prepare game on an installed disc, failing in the compiler.
        p.begin(100,"Opening the installed disc");p.accept("Reading Xbox executable",200);
        check(p.snapshot().stage==0,"prepare starts at stage 1");
        p.finish(false,"The compiler stopped (exit 1). Tap Prepare game to retry with the installed disc.",300);
        check(p.snapshot().state==BuildProgress.State.FAILED && p.snapshot().stage==0,"failed keeps its stage");
        check(BuildProgress.elapsed(3723000).equals("1:02:03"),"hours");
        check(BuildProgress.stageOf("Verifying imported Xbox executable")==0 && BuildProgress.stageOf("Verifying Xbox disc")==-1,"verify split");
        System.out.println("Build progress snapshots, counts, units and stage order passed");
    }
}
