package io.github.lorans01.dndfix;
public class ProfileTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        String measured="OS3.0.307.0.WMCMIXM";
        check(Profile.support(36,"Xiaomi","fuxi",measured,"",0)==Profile.TESTED);
        for(int sdk=33;sdk<=38;sdk++){
            for(String build:new String[]{"OS1.0.1.0","OS2.0.205.0.VMCMIXM","OS3.0.306.0.WMCMIXM",
                    "OS3.0.308.0.WMCMIXM","OS4.0.1.0","OS10.1.21.0"}) {
                check(Profile.support(sdk,"Xiaomi","fuxi",build,"",0)==Profile.EXPERIMENTAL);
                check(Profile.support(sdk,"POCO","other","unknown",build,0)==Profile.EXPERIMENTAL);
            }
        }
        check(Profile.support(36,"Redmi","other",measured,"",0)==Profile.EXPERIMENTAL);
        check(Profile.support(36,"Xiaomi","fuxi",measured,"",10)==Profile.READ_ONLY);
        check(Profile.support(32,"Xiaomi","other",measured,"",0)==Profile.READ_ONLY);
        check(Profile.support(36,"Other","other",measured,"",0)==Profile.READ_ONLY);
        check(Profile.support(33,"Xiaomi","fuxi","V14.0.1","",0)==Profile.READ_ONLY);
        for(int flags=0;flags<32;flags++) {
            boolean ready=Profile.ready((flags&1)!=0,(flags&2)!=0,(flags&4)!=0,(flags&8)!=0,(flags&16)!=0);
            check(ready==(flags==7 || flags==23 || flags==31));
        }
        check(Profile.consent(Profile.TESTED,1,7,7,2000));
        check(Profile.consent(Profile.EXPERIMENTAL,3,7,7,2000));
        check(!Profile.consent(Profile.EXPERIMENTAL,1,7,7,2000));
        check(!Profile.consent(Profile.EXPERIMENTAL,3,7,7,Profile.REVIEW_MS+1));
        check(!Profile.consent(Profile.TESTED,1,7,8,1));
        check(!Profile.consent(Profile.TESTED,1,0,0,0));
        check(!Profile.consent(Profile.READ_ONLY,3,7,7,1));
        for(int channel=0;channel<2;channel++) {
            Profile p=new Profile(379,2,2,159,channel,1);
            Profile q=p.opposite();
            for(int sdk=33;sdk<=35;sdk++) {
                Profile partial=p.target(sdk,false);
                check(partial.kind(sdk)==Profile.LIMITED && partial.flags==channel);
                check(partial.kind(36)==Profile.CUSTOM);
                check(partial.canWrite(Profile.RESTORE,Profile.EXPERIMENTAL,sdk,0,true));
                check(!partial.canWrite(Profile.APPLY,Profile.EXPERIMENTAL,sdk,0,true));
                check(!partial.canWrite(Profile.RESTORE,Profile.EXPERIMENTAL,sdk,1,true));
                check(!partial.canWrite(Profile.RESTORE,Profile.EXPERIMENTAL,sdk,0,false));
                check(partial.target(sdk,false).kind(sdk)==Profile.STOCK);
            }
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
