package io.github.lorans01.dndfix;

import android.app.NotificationManager.Policy;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;

/** Non-daemon Shizuku service. No names, identifiers or schedule times leave this process. */
public final class PolicyService extends IPolicy.Stub {
    private static final String SHELL="com.android.shell";
    private static final int SDK=Build.VERSION.SDK_INT;
    private static final Class<?>[] MODERN={String.class,Policy.class,boolean.class};
    private static final Class<?>[] OLD={String.class,Policy.class};
    private Object service;
    private long issued, issuedAt;
    private Bundle reviewed;

    public PolicyService() {}

    private static Object get(Object target, String field) throws Exception {
        return target.getClass().getField(field).get(target);
    }

    private static Method method(String name,Class<?>... types) throws Exception {
        return Class.forName("android.app.INotificationManager").getMethod(name,types);
    }

    private Object read(String name) throws Exception {
        return method(name).invoke(service);
    }

    private Profile parse(Policy p) throws Exception {
        return new Profile(p.priorityCategories,p.priorityCallSenders,p.priorityMessageSenders,
                p.suppressedVisualEffects,(int)get(p,"state"),p.priorityConversationSenders);
    }

    private Profile current() throws Exception {
        return parse((Policy)method("getNotificationPolicy",String.class).invoke(service,SHELL));
    }

    private static int support() throws Exception {
        int user=(int)Class.forName("android.app.ActivityManager").getMethod("getCurrentUser").invoke(null);
        String os="";
        try {
            os=(String)Class.forName("android.os.SystemProperties").getMethod("get",String.class)
                    .invoke(null,"ro.mi.os.version.name");
        } catch(ReflectiveOperationException ignored) { /* Fall back to the incremental build. */ }
        return Profile.support(SDK,Build.MANUFACTURER,Build.DEVICE,Build.VERSION.INCREMENTAL,os,user);
    }

    private static boolean contract(boolean channels) {
        try {
            method("setNotificationPolicy", SDK<35 ? OLD : MODERN);
            Policy.class.getConstructor(int.class,int.class,int.class,int.class,int.class,int.class);
            if(channels && Policy.class.getField("STATE_PRIORITY_CHANNELS_BLOCKED").getInt(null)!=2)
                return false;
            if(Policy.PRIORITY_CATEGORY_CONVERSATIONS!=Policy.class.getField("PRIORITY_CATEGORY_CONVERSATIONS").getInt(null))
                return false;
            // Android 15+ may redirect unprivileged calls to a separate implicit rule.
            if(SDK>=35 && (int)Class.forName("android.app.ActivityManager")
                    .getMethod("checkComponentPermission",String.class,int.class,int.class,boolean.class)
                    .invoke(null,"android.permission.STATUS_BAR_SERVICE",2000,-1,true)!=0) return false;
            return true;
        } catch(Exception e) { return false; }
    }

    private Bundle snapshot() throws Exception {
        Bundle b=new Bundle();
        Profile p=current();
        int zen=(int)read("getZenMode");
        Object config=read("getZenModeConfig");
        Object manual=get(config,"manualRule");
        boolean modes=SDK>=36 || (SDK==35 &&
                (boolean)Class.forName("android.app.Flags").getMethod("modesUi").invoke(null));
        Object base=manual==null ? null : get(manual,"zenPolicy");
        int count=0;
        boolean same=!modes || base!=null;
        for(Object rule: ((Map<?,?>)get(config,"automaticRules")).values()) {
            boolean system=SDK>=35 ? (boolean)Class.forName("android.service.notification.SystemZenRules")
                    .getMethod("isSystemOwnedRule",rule.getClass()).invoke(null,rule)
                    : "android".equals(rule.getClass().getMethod("getPkg").invoke(rule));
            if(!system) {
                // In legacy mode Android 15 may propagate policy changes to third-party rules.
                if(SDK==35 && !modes && (int)get(rule,"zenMode")==1) same=false;
                continue;
            }
            Object policy=get(rule,"zenPolicy");
            boolean schedule=String.valueOf(get(rule,"conditionId")).startsWith("condition://android/schedule?");
            if(!modes && !(boolean)get(rule,"enabled") && policy==null) continue;
            count++;
            same &= schedule && (int)get(rule,"zenMode")==1
                    && (modes ? Objects.equals(base,policy) : policy==null);
        }
        Profile active=zen==0 ? p : parse((Policy)read("getConsolidatedNotificationPolicy"));
        int level=support();
        if(level==Profile.TESTED && count!=1) level=Profile.EXPERIMENTAL;
        b.putInt("level",level);
        b.putBoolean("contract",contract(modes));
        b.putBoolean("channels",modes);
        b.putInt("count",count);
        b.putBoolean("same",same);
        b.putInt("zen",zen);
        b.putInt("profile",p.kind(SDK));
        b.putInt("mask",p.mask);
        b.putInt("active",active.mask);
        b.putInt("flags",active.flags);
        b.putInt("senders",active.conversations);
        b.putInt("calls",active.calls);
        b.putInt("effects",active.effects);
        return b;
    }

    private Bundle issue(Bundle b) {
        issued=SystemClock.elapsedRealtimeNanos();
        issuedAt=SystemClock.elapsedRealtime();
        reviewed=new Bundle(b);
        b.putLong("ticket",issued);
        return b;
    }

    private void write(Profile p) throws Exception {
        Policy dest=Policy.class.getConstructor(int.class,int.class,int.class,int.class,int.class,int.class)
                .newInstance(p.mask,p.calls,p.messages,p.effects,p.flags,p.conversations);
        if(SDK<35) method("setNotificationPolicy",OLD).invoke(service,SHELL,dest);
        else method("setNotificationPolicy",MODERN).invoke(service,SHELL,dest,true);
        Thread.sleep(800);
    }

    private static boolean unchanged(Bundle a,Bundle b) {
        if(a==null) return false;
        for(String k:b.keySet()) if(!Objects.equals(a.get(k),b.get(k))) return false;
        return true;
    }

    @Override public synchronized Bundle inspect(int action,long ticket,int acknowledgement) {
        long identity=Binder.clearCallingIdentity();
        boolean attempted=false;
        try {
            if(android.os.Process.myUid()!=2000) throw new SecurityException();
            service=Class.forName("android.app.NotificationManager").getMethod("getService").invoke(null);
            Bundle before=snapshot();
            if(action==Profile.CHECK) return issue(before);
            int level=before.getInt("level");
            boolean confirmed=Profile.consent(level,acknowledgement,issued,ticket,
                    SystemClock.elapsedRealtime()-issuedAt) && unchanged(reviewed,before);
            issued=0;
            Profile p=current();
            if(!confirmed || !before.getBoolean("contract") || p.kind(SDK)!=before.getInt("profile")
                    || !p.canWrite(action,level,SDK,before.getInt("zen"),before.getBoolean("same"))
                    || (int)read("getZenMode")!=0) {
                before.putString("result","refused");
                return issue(before);
            }
            Profile dest=p.target(SDK,before.getBoolean("channels"));
            attempted=true;
            write(dest);
            Bundle after=snapshot();
            int actual=after.getInt("profile");
            boolean matched=actual==dest.kind(SDK)
                    || (SDK==35 && action==Profile.APPLY && actual==Profile.LIMITED);
            boolean countStable=before.getInt("count")==after.getInt("count");
            String status="verify";
            if(matched && countStable && after.getBoolean("same")) {
                status=action==Profile.APPLY ? "applied" : "restored";
            } else if(matched && countStable && after.getInt("zen")==0 && support()!=Profile.READ_ONLY
                    && current().kind(SDK)==actual && (int)read("getZenMode")==0) {
                // AOSP and Xiaomi can differ in schedule propagation. Revert only our own transition.
                write(p);
                after=snapshot();
                if(unchanged(before,after)) status="rolledBack";
            }
            after.putString("result",status);
            return issue(after);
        } catch(Exception | LinkageError e) {
            issued=0;
            Bundle failure=new Bundle();
            failure.putString("error",attempted ? "verify" : "read");
            return failure;
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    @Override public synchronized void destroy() { System.exit(0); }
}
