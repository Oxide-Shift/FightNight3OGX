package org.oxideshift.corner;

import java.io.File;
import java.util.concurrent.atomic.AtomicLong;

/** Drive the real process owner with native-protocol peers and a controllable foreground clock. */
public final class GraphicsStartupSmoke {
    private static final AtomicLong clock=new AtomicLong();
    private static CornerSession session(String scenario,boolean general,boolean software){
        File java=new File(System.getProperty("java.home"),"bin/java");
        CornerSession game=new CornerSession(clock::get,new File("."),java.getPath(),"-cp",
                System.getProperty("java.class.path"),GraphicsStartupSmoke.class.getName(),scenario);
        game.superviseGraphics(general);game.setVideo(720,1,software);return game;
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        if(args.length!=0){
            if(args[0].equals("wait")){
                System.out.println("FNR3/1 FRONT 1");System.out.flush();
                Thread.sleep(15000);
            }else if(args[0].equals("native-crash")){
                System.err.println("[VKR] device: Adreno (TM) 740 (Vulkan 1.3, driver 512.744.0, vendor 5143)");
                System.err.println("[Fight Night] renderer Vulkan");
                System.err.println("open /data/user/0/org.oxideshift.corner/files/retail/game/default.xbe ok");
                System.exit(139);
            }else if(args[0].startsWith("driver-")){
                // The runtime names the driver before and after it opens it (native/fight_driver.c).
                check("/x/gpu-driver/".equals(System.getenv("FNR3_DRIVER_DIR").replace('\\','/').replaceFirst("^[A-Z]:","")) &&
                        "libvulkan_test.so".equals(System.getenv("FNR3_DRIVER_NAME")) && System.getenv("FNR3_DRIVER_HOOKS")!=null,"Driver environment");
                System.err.println("FNR3/1 GPU_DRIVER opening");
                if(args[0].equals("driver-crash"))System.exit(139);
                System.err.println(args[0].equals("driver-refused")?"FNR3/1 GPU_DRIVER device open":"FNR3/1 GPU_DRIVER custom");
                System.err.println("FNR3/1 GPU_DEVICE_LOST");
                System.exit(75);
            }else if(args[0].equals("plain-depth")){
                check("1".equals(System.getenv("FNR3_PLAIN_DEPTH")),"Plain depth asked for");
            }else if(args[0].equals("slow-shaders")){
                System.out.println("FNR3/1 FRONT 1");System.out.flush();
                // The test owns the clock, so these stand for shaders that take many seconds each.
                for(int i=0;i<300;i++){System.err.println("[VKR] pipeline: 9000.0 ms (blend 0)");System.err.flush();Thread.sleep(50);}
            }else if(args[0].equals("device-lost")){
                check(System.getenv("FNR3_PLAIN_DEPTH")==null,"Plain depth only when asked for");
                System.err.println("FNR3/1 GPU_DEVICE_LOST");
                System.exit(75);
            }else{
                if(args[0].equals("no-adapter"))System.err.println("FNR3/1 GPU_NO_ADAPTER");
                if(!args[0].equals("unclassified"))System.err.println("FNR3/1 GPU_INIT_FAILED");
                System.exit(74);
            }
            return;
        }
        CornerSession failed=session("allocation",false,false);failed.run();
        check(failed.retryGraphics() && !failed.vulkanNeverStarted(),"Reaped Vulkan initialization failure");
        CornerSession general=session("allocation",true,false);general.run();
        check(!general.retryGraphics() && general.vulkanNeverStarted(),"Conservative child exhausted retry, Software next");
        CornerSession plain=session("plain-depth",false,false);plain.setPlainDepth(true);plain.run();
        check(!plain.deviceLost(),"Plain depth reaches the child");
        CornerSession unsupported=session("no-adapter",false,false);unsupported.run();
        check(unsupported.unsupportedGraphics() && !unsupported.retryGraphics(),"Explicit software choice");
        CornerSession unknown=session("unclassified",false,false);unknown.run();
        check(!unknown.retryGraphics() && !unknown.deviceLost() && !unknown.vulkanNeverStarted(),"Unclassified exit");
        CornerSession lost=session("device-lost",false,false);lost.run();
        check(lost.deviceLost() && lost.retryGraphics() && !lost.unsupportedGraphics() && !lost.vulkanNeverStarted(),"Device lost before first frame retries once");
        CornerSession lostGeneral=session("device-lost",true,false);lostGeneral.run();
        check(lostGeneral.deviceLost() && !lostGeneral.retryGraphics(),"Device lost on general shaders does not loop");
        for(String scenario:new String[]{"driver-crash","driver-lost","driver-refused"}){
            CornerSession own=session(scenario,false,false);
            own.useDriver(new GpuDriver(new File("/x/gpu-driver"),"libvulkan_test.so","Test"),new File("/x/lib"));own.run();
            boolean refused=scenario.equals("driver-refused");
            check(own.customDriverFailed()!=refused && own.customDriverRefused()==refused,"Custom driver blamed only when it was in use: "+scenario);
            check(own.driverNotice().equals(refused?CornerSession.DRIVER_REFUSED:""),"A refused driver is explained after the game: "+scenario);
            own.replacesFailedDriver=true;
            check(own.driverNotice().equals(CornerSession.DRIVER_FAILED),"A replaced driver is explained after the game: "+scenario);
        }
        check(!lost.customDriverFailed() && !lost.customDriverLost(),"The device driver is never called custom");
        // Report schema v4: the crash snapshot carries GPU identity, settings and a scrubbed log tail.
        CornerSession crashed=session("native-crash",false,false);
        final CornerSession.CrashState[] seen=new CornerSession.CrashState[1];
        crashed.onCrash((exit,pc,event,round,height,software,state)->seen[0]=state);
        crashed.run();
        check(seen[0]!=null,"Crash listener fired");
        java.util.Map<String,Object> d=seen[0].details;
        check("Adreno (TM) 740".equals(d.get("gpu_name")) && "512.744.0".equals(d.get("gpu_driver")) && "5143".equals(d.get("gpu_vendor_id")),"GPU identity "+d);
        check("vulkan".equals(d.get("renderer_mode")) && Boolean.FALSE.equals(d.get("pipelined_frames")) && Boolean.FALSE.equals(d.get("gpu_device_lost")),"settings "+d);
        String log=(String)d.get("log_tail");
        check(log!=null && log.contains("[Fight Night] renderer Vulkan") && log.contains("open <app> ok") && !log.contains("/data/"),"scrubbed tail "+log);
        check(Integer.valueOf(3).equals(d.get("log_lines")),"tail line count "+d.get("log_lines"));
        clock.set(0);
        CornerSession slow=session("slow-shaders",false,false);
        Thread slowRun=new Thread(slow::run);slowRun.start();
        long ready=System.nanoTime()+5_000_000_000L;
        while(!slow.atRoot() && System.nanoTime()<ready)Thread.sleep(10);
        for(int i=0;i<5;i++){
            clock.addAndGet(20000);Thread.sleep(400);
            slow.observeStartup(0,-1,false);
            check(!slow.startupTimedOut() && slow.active(),"A device still finishing shaders is not stopped");
        }
        slow.stop();slowRun.join(5000);check(!slowRun.isAlive(),"Slow child reaped");
        for(boolean drawn:new boolean[]{false,true}){
            clock.set(0);
            CornerSession game=session("wait",false,false);
            Thread worker=new Thread(game::run);worker.start();
            long deadline=System.nanoTime()+5_000_000_000L;
            while(!game.atRoot() && System.nanoTime()<deadline)Thread.sleep(10);
            check(game.atRoot(),"Child ready");
            if(drawn){game.observeStartup(1,1,true);game.observeStartup(2,2,true);}
            game.setSleeping(true);clock.set(90000);game.setSleeping(false);
            game.observeStartup(5,drawn?2:-1,true);
            check(!game.startupTimedOut(),"Lid-closed time ignored");
            clock.addAndGet(31000);
            game.observeStartup(8,drawn?2:-1,drawn);
            if(drawn)game.stop();
            worker.join(5000);
            check(!worker.isAlive() && !game.active(),"Child reaped");
            check(game.retryGraphics()!=drawn,"Only missing initial presentation retries");
        }
        CornerSession policy=new CornerSession(()->0L,new File("."),new String[]{"test"});
        policy.requestSharedFrames(true);
        if(!policy.useSharedFrames())throw new AssertionError("Explicit shared transport ignored");
        policy.superviseGraphics(true);
        if(policy.useSharedFrames() || policy.allowGpuScanout())throw new AssertionError("Conservative mode opened GPU transport");
        policy.superviseGraphics(false);
        policy.setVideo(1080,2,true);
        if(policy.useSharedFrames())throw new AssertionError("Software renderer opened GPU transport");
        System.out.println("Thirteen fresh child processes exercised Vulkan recovery, slow shaders, custom drivers, device loss, sleep, missing presentation and stable play.");
    }
}
