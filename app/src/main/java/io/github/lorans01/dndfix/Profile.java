package io.github.lorans01.dndfix;

/** Guard the measured pair of configurations. Never assume a custom policy is a default. */
final class Profile {
    static final int CHECK=0, APPLY=1, RESTORE=2;
    static final int CUSTOM=0, STOCK=1, FIXED=2, LIMITED=3;
    static final int READ_ONLY=0, TESTED=1, EXPERIMENTAL=2;
    static final int READ=1, RISK=2;
    static final long REVIEW_MS=10*60*1000L;

    static int support(int sdk, String maker, String device, String version, String os, int user) {
        if (user!=0 || sdk<33 || !("Xiaomi".equalsIgnoreCase(maker)
                || "Redmi".equalsIgnoreCase(maker) || "POCO".equalsIgnoreCase(maker)))
            return READ_ONLY;
        if (sdk==36 && "fuxi".equals(device) && "OS3.0.307.0.WMCMIXM".equals(version))
            return TESTED;
        // The major version is not a compatibility guarantee. New OTA builds require review.
        return (os.matches("(?i)OS[1-9][0-9]*[.][0-9].*")
                || version.matches("(?i)OS[1-9][0-9]*[.][0-9].*")) ? EXPERIMENTAL : READ_ONLY;
    }

    static boolean consent(int level, int bits, long issued, long received, long age) {
        return issued!=0 && received==issued && age>=0 && age<=REVIEW_MS
                && ((level==TESTED && bits==READ) || (level==EXPERIMENTAL && bits==(READ|RISK)));
    }

    static boolean ready(boolean reachedEnd, boolean correct, boolean read, boolean risk, boolean accepted) {
        return reachedEnd && correct && read && (!risk || accepted);
    }
    static final int BASE=8 | 16 | 32 | 64; // calls, repeat callers, alarms and media
    static final int ORIGINAL=BASE | 256 | 2 | 1;
    final int mask, calls, messages, effects, flags, conversations;

    Profile(int mask, int calls, int messages, int effects, int flags, int conversations) {
        this.mask=mask;
        this.calls=calls;
        this.messages=messages;
        this.effects=effects;
        this.flags=flags;
        this.conversations=conversations;
    }

    int kind() {
        if (calls!=2 || messages!=2 || effects!=159 || (flags & ~3)!=0) return CUSTOM;
        if (mask==ORIGINAL && conversations==1 && (flags & 2)==0) return STOCK;
        if (mask==BASE && conversations==3 && (flags & 2)!=0) return FIXED;
        return CUSTOM;
    }

    int kind(int sdk) {
        // On 13/14 there is no block flag. Some Android 15 builds strip it on write.
        if (sdk<=35 && mask==BASE && conversations==3 && (flags & ~1)==0
                && calls==2 && messages==2 && effects==159) return LIMITED;
        return kind();
    }

    boolean canWrite(int action, boolean supported, int zen, boolean schedulesMatch) {
        return supported && zen==0 && schedulesMatch &&
                ((action==APPLY && kind()==STOCK) || (action==RESTORE && kind()==FIXED));
    }

    Profile opposite() {
        if (kind()==CUSTOM) throw new IllegalStateException();
        boolean fix = kind()==STOCK;
        return new Profile(fix ? BASE : ORIGINAL, calls, messages, effects,
                (flags & 1) | (fix ? 2 : 0), fix ? 3 : 1);
    }

    Profile target(int sdk, boolean channels) {
        if (kind(sdk)==LIMITED) return new Profile(ORIGINAL,calls,messages,effects,flags,1);
        Profile changed=opposite();
        return channels ? changed : new Profile(changed.mask,calls,messages,effects,flags&1,changed.conversations);
    }

    boolean canWrite(int action, int level, int sdk, int zen, boolean schedulesMatch) {
        if (level!=TESTED && level!=EXPERIMENTAL) return false;
        if (kind(sdk)==LIMITED) return zen==0 && schedulesMatch && action==RESTORE;
        return canWrite(action,true,zen,schedulesMatch);
    }
}
