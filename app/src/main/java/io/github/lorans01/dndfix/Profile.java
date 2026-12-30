package io.github.lorans01.dndfix;

/** Guard the measured pair of configurations. Never assume a custom policy is a default. */
final class Profile {
    static final int CHECK=0, APPLY=1, RESTORE=2;
    static final int CUSTOM=0, STOCK=1, FIXED=2;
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
}
