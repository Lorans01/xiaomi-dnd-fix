package io.github.lorans01.dndfix;

import android.app.NotificationManager.Policy;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import java.util.Map;
import java.util.Objects;

/** Only loaded in the non-daemon Shizuku user service. Never export rule identifiers. */
public final class PolicyService extends IPolicy.Stub {
    private Object service;
    private static final String SHELL="com.android.shell";

    public PolicyService() {}

    private static Object get(Object target, String field) throws Exception {
        return target.getClass().getField(field).get(target);
    }

    private Object call(String name, Class<?>[] types, Object... args) throws Exception {
        return Class.forName("android.app.INotificationManager")
                .getMethod(name, types).invoke(service, args);
    }

    private Object read(String name) throws Exception {
        return call(name, new Class<?>[0]);
    }

    private Profile parse(Policy p) throws Exception {
        return new Profile(p.priorityCategories, p.priorityCallSenders, p.priorityMessageSenders,
                p.suppressedVisualEffects, (int)get(p,"state"), p.priorityConversationSenders);
    }

    private Profile current() throws Exception {
        return parse((Policy)call("getNotificationPolicy",new Class<?>[]{String.class},SHELL));
    }

    private static boolean supported() throws Exception {
        int user=(int)Class.forName("android.app.ActivityManager").getMethod("getCurrentUser").invoke(null);
        return user==0 && Build.VERSION.SDK_INT==36 && "fuxi".equals(Build.DEVICE)
                && "OS3.0.307.0.WMCMIXM".equals(Build.VERSION.INCREMENTAL);
    }

    private Bundle snapshot() throws Exception {
        Bundle b=new Bundle();
        Profile p=current();
        int zen=(int)read("getZenMode");
        Object config=read("getZenModeConfig");
        Object manual=get(get(config,"manualRule"),"zenPolicy");
        int count=0;
        boolean same=manual!=null;
        for(Object rule: ((Map<?,?>)get(config,"automaticRules")).values()) {
            if (!(boolean)Class.forName("android.service.notification.SystemZenRules")
                    .getMethod("isSystemOwnedRule",rule.getClass()).invoke(null,rule)) continue;
            count++;
            same &= String.valueOf(get(rule,"conditionId")).startsWith("condition://android/schedule?")
                    && Objects.equals(manual,get(rule,"zenPolicy"))
                    && (int)get(rule,"zenMode")==1 && (boolean)get(rule,"enabled");
        }
        Profile active=zen==0 ? p : parse((Policy)read("getConsolidatedNotificationPolicy"));
        b.putBoolean("supported",supported());
        b.putBoolean("same",same && count==1);
        b.putInt("zen",zen);
        b.putInt("profile",p.kind());
        b.putInt("mask",p.mask);
        b.putInt("active",active.mask);
        b.putInt("flags",active.flags);
        b.putInt("senders",active.conversations);
        b.putInt("calls",active.calls);
        b.putInt("effects",active.effects);
        return b;
    }

    @Override public synchronized Bundle inspect(int action) {
        long identity=Binder.clearCallingIdentity();
        boolean attempted=false;
        try {
            if(android.os.Process.myUid()!=2000) throw new SecurityException();
            service=Class.forName("android.app.NotificationManager").getMethod("getService").invoke(null);
            Bundle before=snapshot();
            if(action==Profile.CHECK) return before;
            Profile p=current();
            if(p.kind()!=before.getInt("profile") ||
                    !p.canWrite(action,before.getBoolean("supported"),before.getInt("zen"),
                            before.getBoolean("same")) || (int)read("getZenMode")!=0) {
                before.putString("result","refused");
                return before;
            }
            Profile d=p.opposite();
            Policy dest=Policy.class.getConstructor(int.class,int.class,int.class,int.class,int.class,int.class)
                    .newInstance(d.mask,d.calls,d.messages,d.effects,d.flags,d.conversations);
            attempted=true;
            call("setNotificationPolicy",new Class<?>[]{String.class,Policy.class,boolean.class},
                    SHELL,dest,true);
            Thread.sleep(800);
            Bundle after=snapshot();
            boolean verified=after.getInt("profile")==d.kind() && after.getBoolean("same");
            after.putString("result",verified ? (action==Profile.APPLY ? "applied" : "restored") : "verify");
            return after;
        } catch(Exception | LinkageError e) {
            Bundle failure=new Bundle();
            failure.putString("error",attempted ? "verify" : "read");
            return failure;
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    @Override public synchronized void destroy() { System.exit(0); }
}
