package org.oxideshift.corner;

final class DeviceCheckinSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        // Maker and model are cut to what the inbox accepts (letters, digits, space and ()._+- , 64 characters).
        // (The fallback forms use org.json, which the host android.jar only stubs; crash_inbox.py tests the server side.)
        check(DeviceCheckin.deviceName("AYN").equals("AYN"),"plain maker");
        check(DeviceCheckin.deviceName(" SM-S918B\n").equals("SM-S918B"),"control characters and edges trimmed");
        check(DeviceCheckin.deviceName("Pixel 8 Pro (ü/é)").equals("Pixel 8 Pro ()"),"other characters dropped");
        check(DeviceCheckin.deviceName(new String(new char[80]).replace('\0','x')).length()==64,"64 characters");
        check(DeviceCheckin.deviceName(null).isEmpty(),"missing name");
        check(DeviceCheckin.INTERVAL_MS==5*60*1000L,"five-minute beat");
        System.out.println("Check-in device names and five-minute beat passed");
    }
}
