package io.github.lorans01.dndfix;
public class ProfileTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        for(int channel=0;channel<2;channel++) {
            Profile p=new Profile(379,2,2,159,channel,1);
            Profile q=p.opposite();
            check(p.kind()==Profile.STOCK && q.kind()==Profile.FIXED);
            check(q.mask==120 && q.flags==channel+2 && q.conversations==3);
            check(q.opposite().kind()==Profile.STOCK && q.opposite().flags==channel);
            check(q.canWrite(Profile.RESTORE,true,0,true));
            check(!q.canWrite(Profile.APPLY,true,0,true));
            check(p.canWrite(Profile.APPLY,true,0,true));
            check(!p.canWrite(Profile.RESTORE,true,0,true));
            check(!p.canWrite(Profile.CHECK,true,0,true));
            check(!p.canWrite(Profile.APPLY,false,0,true));
            check(!p.canWrite(Profile.APPLY,true,0,false));
            for(int z=1;z<=3;z++) check(!p.canWrite(Profile.APPLY,true,z,true));
        }
        for(int i=0;i<512;i++) if(i!=379)
            check(new Profile(i,2,2,159,1,1).kind()==Profile.CUSTOM);
        for(Profile x:new Profile[]{new Profile(379,1,2,159,1,1),new Profile(379,2,1,159,1,1),
                new Profile(379,2,2,0,1,1),new Profile(379,2,2,159,-1,1),
                new Profile(379,2,2,159,1,2),new Profile(120,2,2,159,1,3)}) {
            check(!x.canWrite(Profile.APPLY,true,0,true) && !x.canWrite(Profile.RESTORE,true,0,true));
        }
        System.out.println("Profile tests OK");
    }
}
