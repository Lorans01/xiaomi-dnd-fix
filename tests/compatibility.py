"""Exercise the actual service against small JVM fixtures. No phone or Android SDK used."""
from pathlib import Path
import tempfile
import subprocess

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "io.github.lorans01.dndfix"
APP = ROOT / "app/src/main/java/io/github/lorans01/dndfix"
STUBS = {
    "android.os.Build": """
        public static String MANUFACTURER="Xiaomi", DEVICE="other";
        public static class VERSION {
            public static int SDK_INT=Integer.getInteger("sdk");
            public static String INCREMENTAL="OS4.0.1.0.TEST";
        }""",
    "android.os.Binder": """
        public static long clearCallingIdentity(){return 1;}
        public static void restoreCallingIdentity(long token){}""",
    "android.os.Process": "public static int myUid(){return 2000;}",
    "android.os.SystemClock": """
        public static long elapsedRealtime(){return System.nanoTime()/1000000;}
        public static long elapsedRealtimeNanos(){return System.nanoTime();}""",
    "android.os.Bundle": """
        private java.util.Map<String,Object> data=new java.util.HashMap<>();
        public Bundle(){}
        public Bundle(Bundle other){data.putAll(other.data);}
        public void putInt(String k,int x){data.put(k,x);}
        public void putLong(String k,long x){data.put(k,x);}
        public void putBoolean(String k,boolean x){data.put(k,x);}
        public void putString(String k,String x){data.put(k,x);}
        public int getInt(String k){return (int)data.get(k);}
        public boolean getBoolean(String k){return (boolean)data.get(k);}
        public long getLong(String k){return (long)data.get(k);}
        public Object get(String k){return data.get(k);}
        public java.util.Set<String> keySet(){return data.keySet();}""",
    "android.app.Flags": "public static boolean modesUi(){return Boolean.getBoolean(\"modes\");}",
    "android.app.ActivityManager": """
        public static int getCurrentUser(){return 0;}
        public static int checkComponentPermission(String p,int uid,int owner,boolean exported){return 0;}""",
    "android.app.NotificationManager": """
        public static INotificationManager service=new INotificationManager();
        public static Object getService(){return service;}
        public static class Policy {
            public static final int PRIORITY_CATEGORY_CONVERSATIONS=256, STATE_PRIORITY_CHANNELS_BLOCKED=2;
            public int priorityCategories,priorityCallSenders,priorityMessageSenders,
                       suppressedVisualEffects,state,priorityConversationSenders;
            public Policy(int m,int c,int s,int e,int f,int v){
                priorityCategories=m; priorityCallSenders=c; priorityMessageSenders=s;
                suppressedVisualEffects=e; state=f; priorityConversationSenders=v;
            }
        }""",
    "android.app.INotificationManager": """
        public static class Rule {
            public String getPkg(){return "android";}
            public int zenMode=1;
            public boolean enabled=true;
            public String conditionId="condition://android/schedule?test";
            public Integer zenPolicy=Flags.modesUi()?379:null;
        }
        public Rule manualRule=Flags.modesUi()?new Rule():null;
        public java.util.Map<String,Rule> automaticRules=new java.util.HashMap<>();
        public int writes,zen;
        public boolean sync=true;
        public NotificationManager.Policy p=new NotificationManager.Policy(379,2,2,159,1,1);
        public int getZenMode(){return zen;}
        public Object getZenModeConfig(){return this;}
        public NotificationManager.Policy getNotificationPolicy(String pkg){return p;}
        public NotificationManager.Policy getConsolidatedNotificationPolicy(){return p;}
        // Generated with one signature per SDK so wrong reflection calls fail.
        public void setNotificationPolicy(String pkg,NotificationManager.Policy next@origin@){
            if(!pkg.equals("com.android.shell")) throw new AssertionError();
            writes++; p=next;
            if(Boolean.getBoolean("strip")) p.state&=1;
            if(manualRule!=null) {
                manualRule.zenPolicy=p.priorityCategories;
                if(sync) for(Rule r:automaticRules.values())r.zenPolicy=p.priorityCategories;
            }
        }""",
    "android.service.notification.SystemZenRules": """
        public static boolean isSystemOwnedRule(android.app.INotificationManager.Rule r){return true;}""",
    PACKAGE + ".IPolicy": """
        public static abstract class Stub {
            public abstract android.os.Bundle inspect(int action,long ticket,int ack);
            public abstract void destroy();
        }""",
    PACKAGE + ".ServiceTest": """
        static void check(boolean b){if(!b)throw new AssertionError();}
        public static void main(String[] args) {
            var service=new PolicyService();
            var nm=android.app.NotificationManager.service;
            var schedule=new android.app.INotificationManager.Rule();
            nm.automaticRules.put("test",schedule);
            var view=service.inspect(0,0,0);
            check(view.getInt("level")==Profile.EXPERIMENTAL && view.getBoolean("contract"));
            long ticket=view.getLong("ticket");
            check("refused".equals(service.inspect(1,ticket,1).get("result")));
            check("refused".equals(service.inspect(1,ticket,3).get("result")));
            view=service.inspect(0,0,0);
            nm.zen=1;
            check("refused".equals(service.inspect(1,view.getLong("ticket"),3).get("result")));
            nm.zen=0;
            view=service.inspect(0,0,0);
            schedule.zenPolicy=999;
            check("refused".equals(service.inspect(1,view.getLong("ticket"),3).get("result")));
            check(nm.writes==0);
            schedule.zenPolicy=android.app.Flags.modesUi()?379:null;
            view=service.inspect(0,0,0);
            view=service.inspect(1,view.getLong("ticket"),3);
            boolean full=android.app.Flags.modesUi() && !Boolean.getBoolean("strip");
            check("applied".equals(view.get("result")) && nm.writes==1);
            check(view.getInt("profile")==(full?Profile.FIXED:Profile.LIMITED));
            check(nm.p.priorityCategories==120 && nm.p.state==(full?3:1));
            view=service.inspect(2,view.getLong("ticket"),3);
            check("restored".equals(view.get("result")) && nm.writes==2);
            check(nm.p.priorityCategories==379 && nm.p.state==1);
            if(full) {
                nm.sync=false;
                view=service.inspect(1,view.getLong("ticket"),3);
                check("rolledBack".equals(view.get("result")) && nm.writes==4);
                check(nm.p.priorityCategories==379 && view.getBoolean("same"));
            }
            nm.automaticRules.clear();
            check(service.inspect(0,0,0).getBoolean("same"));
        }""",
}


def run():
    with tempfile.TemporaryDirectory() as work:
        tmp = Path(work)
        for legacy in (True, False):
            for name, body in STUBS.items():
                package, cls = name.rsplit(".", 1)
                body = body.replace("@origin@", "" if legacy else ",boolean fromUser")
                (tmp / (cls + ".java")).write_text(
                    f"package {package}; public class {cls} {{ {body} }}", encoding="utf-8")
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *tmp.glob("*.java"),
                            APP/"Profile.java", APP/"PolicyService.java"], check=True)
            cases = [(33,0,0),(34,0,0)] if legacy else [
                (35,0,0),(35,1,1),(35,1,0),(36,1,0),(37,1,0),(38,1,0)]
            for sdk, modes, strip in cases:
                subprocess.run(["java", f"-Dsdk={sdk}", f"-Dmodes={bool(modes)}",
                                f"-Dstrip={bool(strip)}", "-cp", tmp, PACKAGE+".ServiceTest"], check=True)
                print(f"OK fixture SDK {sdk} modes={modes} strips_channel_flag={strip}", flush=True)


if __name__ == "__main__":
    run()
