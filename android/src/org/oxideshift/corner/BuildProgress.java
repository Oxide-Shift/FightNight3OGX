package org.oxideshift.corner;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One disc import or game preparation as a structured snapshot for Fight Setup's progress bay: the operation in
 *  the player's words, the build stage (Prepare, Translate, Compile, Finish), real counts with their unit, a second
 *  line for the import running beside the compiler, elapsed time and how the job ended. The workers report plain
 *  status lines (GameLibrary.Status, DiscBuild, the device compiler); this is the one place that reads them.
 *  Thread safe; pure Java so the host suite can test it. */
final class BuildProgress {
    enum State { IDLE, RUNNING, READY, FAILED }
    enum Unit { NONE, MIB, KIB, FILES, FUNCTIONS, UNITS }

    /** An immutable view for the UI thread. */
    static final class Snapshot {
        final State state;
        /** What is happening now, e.g. "Copying disc", "Compiling the game". */
        final String operation;
        /** 0-3 once the build has started, -1 during import-only work. */
        final int stage;
        final long done,total;
        final Unit unit;
        /** The import's own line while the compiler runs beside it, or "". */
        final String alongside;
        final long started,ended,lastCount;
        final String outcome;
        Snapshot(State state,String operation,int stage,long done,long total,Unit unit,String alongside,
                 long started,long ended,long lastCount,String outcome){
            this.state=state;this.operation=operation;this.stage=stage;this.done=done;this.total=total;this.unit=unit;
            this.alongside=alongside;this.started=started;this.ended=ended;this.lastCount=lastCount;this.outcome=outcome;
        }
        boolean measured(){return total>0 && unit!=Unit.NONE;}
        /** 0..1 of the current operation, or -1 when unmeasured. */
        float fraction(){return measured()?Math.min(1f,Math.max(0f,done/(float)total)):-1f;}
        long elapsed(long now){return started<=0?0:Math.max(0,(ended>0?ended:now)-started);}
        /** "3.24 / 7.29 GiB copied", "24,480 / 39,480 functions", or "" when unmeasured. */
        String counts(){return measured()?BuildProgress.counts(done,total,unit,operation):"";}
        /** "Stage 3 of 4 · Compile" for build work, "" during import-only work. */
        String stageLabel(){return stage<0?"":"Stage "+(stage+1)+" of 4 · "+STAGES[stage];}
    }

    static final String[] STAGES={"Prepare","Translate","Compile","Finish"};
    private static final Pattern COUNTS=Pattern.compile("(\\d[\\d,]*) / (\\d[\\d,]*)");
    private State state=State.IDLE;
    private String operation="",alongside="",outcome="";
    private int stage=-1;
    private long done,total,started,ended,lastCount;
    private Unit unit=Unit.NONE;

    synchronized void begin(long now,String first){
        state=State.RUNNING;stage=-1;done=total=0;unit=Unit.NONE;alongside="";outcome="";
        started=now;ended=0;lastCount=0;operation=first==null?"":first;
        if(first!=null)read(first,now);
    }
    synchronized void accept(String message,long now){
        if(state!=State.RUNNING || message==null || message.isEmpty())return;
        read(message,now);
    }
    synchronized void finish(boolean ok,String message,long now){
        if(state!=State.RUNNING)return;
        state=ok?State.READY:State.FAILED;ended=now;outcome=message==null?"":message;
        if(ok){stage=3;if(total>0)done=total;}
    }
    /** Forget a finished job (the UI has shown its outcome). */
    synchronized void clear(){if(state!=State.RUNNING){state=State.IDLE;operation="";alongside="";stage=-1;}}
    synchronized Snapshot snapshot(){
        return new Snapshot(state,operation,stage,done,total,unit,alongside,started,ended,lastCount,outcome);
    }

    private void read(String message,long now){
        int buildStage=stageOf(message);
        long[] n=numbers(message);
        if(buildStage<0){
            // Disc work. Once the compiler has started, the import continues on the second line.
            String what=importOperation(message);
            if(what==null)return;
            Unit u=importUnit(message);
            String line=n!=null?what+" · "+counts(n[0],n[1],u,what):what;
            if(stage>=0){alongside=line;return;}
            operation=what;unit=n!=null?u:Unit.NONE;
            if(n!=null){done=n[0];total=n[1];lastCount=now;}else{done=total=0;}
            return;
        }
        if(stage>=0 && buildStage<stage)return;   // stages only move forward
        boolean moved=buildStage!=stage;
        stage=buildStage;operation=buildOperation(message,buildStage);
        if(n!=null){done=n[0];total=n[1];unit=buildUnit(message);lastCount=now;}
        else if(moved){done=total=0;unit=Unit.NONE;}
    }

    /** 0-3 for compiler and preparation lines, -1 for disc import lines. Mirrors FightMenu.buildPhase. */
    static int stageOf(String m){
        if(m.startsWith("Linking") || m.startsWith("Saving prepared") || m.startsWith("Checking prepared") || m.startsWith("Game ready"))return 3;
        if(m.startsWith("Compiling") || m.startsWith("Preparing shared") || m.startsWith("Reusing compiled")
                || m.startsWith("Retrying interrupted") || m.startsWith("Resuming saved"))return 2;
        if(m.startsWith("Finding") || m.startsWith("Identifying") || m.startsWith("Analyzing") || m.startsWith("Translating")
                || m.startsWith("Writing translated") || m.startsWith("Applying game fixes"))return 1;
        if(m.startsWith("Preparing compiler tools") || m.startsWith("Preparing build tools") || m.startsWith("Reading Xbox executable")
                || m.startsWith("Verifying imported"))return 0;
        return -1;
    }
    private static String importOperation(String m){
        if(m.startsWith("Opening"))return m.contains("save")?null:"Opening disc file";
        if(m.startsWith("Reading disc 7z") || m.startsWith("Reading 7z"))return "Reading 7z archive";
        if(m.startsWith("Reading disc ZIP"))return "Reading ZIP archive";
        if(m.startsWith("Unpacking"))return "Unpacking the disc image";
        if(m.startsWith("Copying disc"))return "Copying disc";
        if(m.startsWith("Verifying"))return "Verifying the disc";
        if(m.startsWith("Installing disc"))return "Installing disc files";
        return null;
    }
    private static Unit importUnit(String m){
        if(m.endsWith("MiB"))return Unit.MIB;
        if(m.startsWith("Installing disc"))return Unit.FILES;
        return Unit.NONE;
    }
    private static String buildOperation(String m,int stage){
        if(m.startsWith("Preparing compiler tools") || m.startsWith("Preparing build tools"))return "Preparing compiler tools";
        if(m.startsWith("Reading Xbox executable") || m.startsWith("Verifying imported"))return "Reading the Xbox executable";
        if(m.startsWith("Finding"))return "Finding game functions";
        if(m.startsWith("Identifying"))return "Identifying game and library code";
        if(m.startsWith("Analyzing"))return "Analyzing functions";
        if(m.startsWith("Translating"))return "Translating Xbox functions";
        if(m.startsWith("Writing translated"))return "Writing translated functions";
        if(m.startsWith("Applying game fixes"))return "Applying game fixes";
        if(m.startsWith("Preparing shared"))return "Preparing compiler headers";
        if(m.startsWith("Reusing compiled"))return "Reusing the compiled game";
        if(m.startsWith("Resuming saved"))return "Resuming the saved compile";
        if(m.startsWith("Retrying interrupted"))return "Retrying an interrupted unit";
        if(m.startsWith("Compiling"))return "Compiling the game";
        if(m.startsWith("Linking"))return "Linking the game library";
        if(m.startsWith("Saving prepared"))return "Saving the prepared game";
        if(m.startsWith("Checking prepared"))return "Checking the prepared game";
        return STAGES[stage];
    }
    private static Unit buildUnit(String m){
        if(m.contains("KiB"))return Unit.KIB;
        if(m.startsWith("Translating"))return Unit.FUNCTIONS;
        if(m.startsWith("Compiling"))return Unit.UNITS;
        return Unit.NONE;
    }
    private static long[] numbers(String m){
        Matcher x=COUNTS.matcher(m);
        if(!x.find())return null;
        long a=Long.parseLong(x.group(1).replace(",","")),b=Long.parseLong(x.group(2).replace(",",""));
        return b>0?new long[]{a,b}:null;
    }
    static String counts(long done,long total,Unit unit,String operation){
        switch(unit){
            case MIB:{
                String verb=operation.startsWith("Copying")?" copied":operation.startsWith("Unpacking")?" unpacked":" read";
                if(total>=1024)return String.format(Locale.ROOT,"%.2f / %.2f GiB",done/1024.0,total/1024.0)+verb;
                return group(done)+" / "+group(total)+" MiB"+verb;
            }
            case KIB:return String.format(Locale.ROOT,"%.1f / %.1f MiB",done/1024.0,total/1024.0);
            case FILES:return group(done)+" / "+group(total)+" files";
            case FUNCTIONS:return group(done)+" / "+group(total)+" functions";
            case UNITS:return group(done)+" / "+group(total)+" units";
            default:return "";
        }
    }
    private static String group(long v){return String.format(Locale.US,"%,d",v);}
    static String elapsed(long ms){
        long s=ms/1000;
        return s>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(Locale.ROOT,"%d:%02d",s/60,s%60);
    }
}
