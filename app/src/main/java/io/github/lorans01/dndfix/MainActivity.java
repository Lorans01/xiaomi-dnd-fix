package io.github.lorans01.dndfix;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import rikka.shizuku.Shizuku;

public final class MainActivity extends Activity {
    private static final String MANAGER="moe.shizuku.privileged.api";
    private final boolean ru=Locale.getDefault().getLanguage().equals("ru");
    private String t(String ruText,String enText) { return ru ? ruText : enText; }
    private int bg, ink, muted, card, blue, soft, good, mint, warn, sand;
    private ScrollView scroll;
    private LinearLayout body;
    private IPolicy service;
    private Shizuku.UserServiceArgs args;
    private boolean bound, busy, visible;
    private int generation;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Shizuku.OnBinderReceivedListener received=()->refresh();
    private final Shizuku.OnBinderDeadListener lost=()->{
        bound=false;
        service=null;
        if(!isDestroyed()) setup(false);
    };
    private final Shizuku.OnRequestPermissionResultListener permission=(code,result)->{
        if(result==PackageManager.PERMISSION_GRANTED) refresh();
        else setup(true);
    };

    private final ServiceConnection connection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder binder){
            if(isDestroyed() || !bound) return;
            service=IPolicy.Stub.asInterface(binder);
            execute(Profile.CHECK);
        }
        @Override public void onServiceDisconnected(ComponentName name){
            service=null;
            bound=false;
            if(visible && !isDestroyed()) problem(false);
        }
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        boolean dark=(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                ==Configuration.UI_MODE_NIGHT_YES;
        bg=dark?0xff101521:0xfff3f5fa;
        ink=dark?0xfff3f6ff:0xff141e35;
        muted=dark?0xffb7c1d9:0xff505f77;
        card=dark?0xff1c2537:Color.WHITE;
        blue=dark?0xffa9bfff:0xff234bd5;
        soft=dark?0xff273761:0xffe6ecff;
        good=dark?0xff8ce6cb:0xff09654f;
        mint=dark?0xff153c36:0xffdcf6ec;
        warn=dark?0xffffd189:0xff854300;
        sand=dark?0xff49351e:0xffffefd7;
        scroll=new ScrollView(this);
        scroll.setBackgroundColor(bg);
        scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            int margin=Math.max(0,(v.getWidth()-dp(590))/2);
            v.setPadding(Math.max(safe.left,margin),safe.top,Math.max(safe.right,margin),safe.bottom);
            return insets;
        });
        body=column(20);
        scroll.addView(body);
        setContentView(scroll);
        if(!dark) getWindow().getInsetsController().setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        args=new Shizuku.UserServiceArgs(new ComponentName(this, PolicyService.class))
                .processNameSuffix("policy").daemon(false).version(1);
        Shizuku.addBinderReceivedListenerSticky(received);
        Shizuku.addBinderDeadListener(lost);
        Shizuku.addRequestPermissionResultListener(permission);
    }

    @Override protected void onResume(){ super.onResume(); visible=true; refresh(); }
    @Override protected void onPause(){ visible=false; super.onPause(); }
    @Override protected void onDestroy(){
        Shizuku.removeBinderReceivedListener(received);
        Shizuku.removeBinderDeadListener(lost);
        Shizuku.removeRequestPermissionResultListener(permission);
        ui.removeCallbacksAndMessages(null);
        if(bound) try { Shizuku.unbindUserService(args,connection,true); } catch(RuntimeException ignored){}
        super.onDestroy();
    }

    private void refresh(){
        if(!visible || isDestroyed() || busy) return;
        try {
            if(!Shizuku.pingBinder()){ setup(false); return; }
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED){setup(true);return;}
            if(Shizuku.getUid()!=2000 || Shizuku.getVersion()<13){problem(false);return;}
            if(service!=null && service.asBinder().pingBinder()){ execute(Profile.CHECK); return; }
            if(!bound){
                header();
                line(body,t("Подключаемся…","Connecting…"),20,ink,true);
                bound=true;
                Shizuku.bindUserService(args,connection);
                ui.postDelayed(()->{if(bound && service==null){bound=false; problem(false);}},12000);
            }
        } catch(RuntimeException e){bound=false;problem(false);}
    }

    private void execute(int action){
        if(busy) return;
        if(service==null){ refresh(); return; }
        busy=true;
        final int request=++generation;
        IPolicy worker=service;
        header();
        body.addView(new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal));
        ((ProgressBar)body.getChildAt(body.getChildCount()-1)).setIndeterminate(true);
        line(body,action==0?t("Проверяем политику…","Checking policy…"):
                t("Сохраняем и проверяем…","Saving and verifying…"),18,ink,true);
        new Thread(()->{
            Bundle result;
            try { result=worker.inspect(action); }
            catch(Exception e){ result=null; }
            Bundle b=result;
            ui.post(()->{
                if(isDestroyed() || request!=generation) return;
                busy=false;
                if(b==null || b.containsKey("error")) problem(action!=0);
                else render(b);
            });
        },"DND policy").start();
        ui.postDelayed(()->{
            if(busy && request==generation){
                generation++; busy=false; problem(action!=0);
            }
        },15000);
    }

    private void problem(boolean write){
        header();
        banner(t("Нужна проверка","Check required"),
            write?t("Не удалось подтвердить запись. Проверьте политику ещё раз.","Could not confirm the change. Check again."):
            t("После изменения прав перезапустите Shizuku и нажмите «Повторить». Нужен Shizuku 13+ в режиме ADB. Если ошибка повторится, прошивка может ограничивать доступ.",
              "Restart Shizuku after changing permissions, then tap Try again. Shizuku 13+ in ADB mode is required. Your firmware may restrict access."),sand,warn);
        button(t("Повторить","Try again"),true,v->refresh());
        helpButton();
    }

    private void setup(boolean running){
        header();
        Intent open=getPackageManager().getLaunchIntentForPackage(MANAGER);
        banner(t("Подключите Shizuku","Connect Shizuku"),
            t("Для проверки и изменения исключений нужен доступ к системным настройкам. Сам режим работает без приложения.",
              "Shizuku provides access to DND exceptions. DND works independently after the fix."),soft,blue);
        if(running) {
            button(t("Разрешить доступ","Grant access"),true,v->{
                try {
                    if(Shizuku.shouldShowRequestPermissionRationale() && open!=null) startActivity(open);
                    else Shizuku.requestPermission(11);
                } catch(RuntimeException e){problem(false);}
            });
            line(body,t("Если Shizuku сообщает «Доступ к ADB ограничен», в параметрах разработчика Xiaomi есть отдельная опция «Отладка по USB (Настройки безопасности)». Она расширяет права ADB. Включайте только на время настройки с доверенными устройствами. Затем повторите запрос и отключите опцию после проверки.",
                    "If Shizuku reports limited ADB access, Xiaomi has a separate USB debugging (Security settings) option. It expands ADB access. Only enable it temporarily with trusted devices, retry the request and disable it after verification."),15,muted,false);
            line(body,t("После изменения прав перезапустите Shizuku.","Restart Shizuku after changing permissions."),15,muted,true);
        } else {
            button(open==null?t("Скачать Shizuku","Get Shizuku"):t("Открыть Shizuku","Open Shizuku"),true,v->{
                try {startActivity(open!=null?open:new Intent(Intent.ACTION_VIEW,Uri.parse("https://shizuku.rikka.app/download/")));}
                catch(ActivityNotFoundException e){toast("shizuku.rikka.app/download/");}
            });
        }
        line(body,t("Настройка без компьютера","Set up without a PC"),19,ink,true);
        line(body,t("1. Подключитесь к Wi-Fi. В параметрах разработчика включите беспроводную отладку.\n\n2. В Shizuku выберите сопряжение. В настройках отладки откройте сопряжение по коду и введите код в уведомлении Shizuku.\n\n3. Нажмите «Запустить» в Shizuku, вернитесь сюда и разрешите доступ.",
                "1. Join Wi-Fi. Turn on Wireless debugging in Developer options.\n\n2. Choose Pairing in Shizuku. Select pairing by code in Wireless debugging and enter the code in the Shizuku notification.\n\n3. Start Shizuku, return here and grant access."),16,muted,false);
        button(t("Проверить подключение","Check connection"),false,v->refresh());
        helpButton();
    }

    private void render(Bundle b){
        header();
        int kind=b.getInt("profile"), zen=b.getInt("zen"), mask=b.getInt("active");
        boolean ok=b.getBoolean("supported"), same=b.getBoolean("same");
        boolean stock=kind==Profile.STOCK, fixed=kind==Profile.FIXED;
        boolean quiet=fixed && same && (zen==0 || (zen==1 && mask==Profile.BASE &&
                (b.getInt("flags") & 2)!=0 && b.getInt("calls")==2 && (b.getInt("effects")&256)==0));
        boolean chats=(mask&256)!=0 && b.getInt("senders")==1;
        String title=quiet?t("Политика исправлена","Policy fixed"):
                chats?t("Беседы могут звучать","Chats can make sound"):t("Другие настройки","Different settings");
        String detail=quiet?t("Беседы, события и напоминания будут без звука и вибрации при включённом режиме.",
                "DND will silence chats, events and reminders."):
                chats?t("Разрешены все беседы, даже если обычные сообщения запрещены.",
                "All conversations are allowed, even if ordinary messages are blocked."):
                t("Проверьте исключения. Приложение сравнивает настройки с проверенным профилем.",
                "Review exceptions. The app compares settings with a tested profile.");
        banner(title,detail,quiet?mint:sand,quiet?good:warn);
        String result=b.getString("result","");
        if(result.equals("restored")) toast(t("Исходный профиль возвращён","Original profile restored"));
        if(result.equals("applied")) toast(t("Исправление проверено","Fix verified"));
        if(result.equals("verify") || result.equals("refused"))
            line(body,t("Изменение не подтверждено. Проверьте настройки повторно.","Change not confirmed. Check again."),16,warn,true);
        line(body,t("Исключения","Exceptions"),18,ink,true);
        LinearLayout box=panel(card,16);
        row(box,t("Беседы","Conversations"),(mask&256)==0?no():chats?t("Все","All"):t("Выборочно","Some"));
        row(box,t("События","Events"),allowed(mask,2));
        row(box,t("Напоминания","Reminders"),allowed(mask,1));
        row(box,t("Приоритетные каналы","Priority channels"),(b.getInt("flags")&2)==0?yes():no());
        row(box,t("Расписание","Schedule"),same?t("Совпадает","Matches"):t("Проверить","Review"));
        line(body,zen==0?t("Сейчас «Не беспокоить» выключен","DND is currently off"):
                t("Режим активен. Для изменения выключите его.","DND is on. Turn it off to make changes."),15,muted,false);
        if(ok && same && (fixed || stock)){
            if(zen==0) button(stock?t("Исправить политику","Fix policy"):t("Вернуть исходные настройки","Restore original settings"),
                    stock,v->execute(stock?Profile.APPLY:Profile.RESTORE));
            line(body,stock?t("Исправление отключит четыре исключения выше. Избранные, повторные звонки, будильники и медиа останутся разрешены.",
                    "Fixing turns off the first four exceptions. Starred contacts, repeat callers, alarms and media stay allowed."):
                    t("Откат снова разрешит все беседы, события, напоминания и приоритетные каналы.",
                    "Restoring allows all chats, events, reminders and priority channels again."),14,muted,false);
        } else {
            line(body,!ok?t("Только проверка. Запись проверена для основного пользователя Xiaomi 13 на OS3.0.307.0.WMCMIXM.",
                "Read only. Writing is tested for the primary user on Xiaomi 13 OS3.0.307.0.WMCMIXM."):
                t("Только проверка. Профиль или расписание отличаются от проверенных. Ваши настройки сохранены.",
                "Read only. Profile or schedule differs from the tested configuration. Settings left intact."),15,warn,true);
        }
        button(t("Проверить снова","Check again"),!stock,v->execute(Profile.CHECK));
        helpButton();
    }

    private String no(){ return t("Нет","Off"); }
    private String yes(){ return t("Да","On"); }
    private String allowed(int mask,int bit){ return (mask&bit)!=0 ? yes():no(); }
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private int dp(int d){return Math.round(getResources().getDisplayMetrics().density*d);}
    private LinearLayout column(int padding){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p=dp(padding);
        l.setPadding(p,p,p,p);
        return l;
    }
    private GradientDrawable shape(int color,int radius){
        GradientDrawable s=new GradientDrawable();
        s.setColor(color);
        s.setCornerRadius(dp(radius));
        return s;
    }
    private LinearLayout panel(int color,int padding){
        LinearLayout l=column(padding);
        l.setBackground(shape(color,22));
        body.addView(l,new LinearLayout.LayoutParams(-1,-2));
        return l;
    }
    private TextView line(LinearLayout parent,String text,int size,int color,boolean bold){
        TextView v=new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif"+(bold?"-medium":""),Typeface.NORMAL));
        v.setLineSpacing(0,1.1f);
        v.setPadding(0,dp(5),0,dp(5));
        parent.addView(v,new LinearLayout.LayoutParams(-1,-2));
        return v;
    }
    private void header(){
        scroll.scrollTo(0,0);
        body.removeAllViews();
        LinearLayout h=column(0);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(h);
        ImageView logo=new ImageView(this);
        logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        h.addView(logo,dp(44),dp(44));
        TextView title=line(h,"DND Fix",26,ink,true);
        title.setPadding(dp(12),0,0,0);
        title.setAccessibilityHeading(true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView version=line(h,"v1.0",14,muted,false);
        version.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        line(body,Build.MODEL+"  ·  "+Build.VERSION.INCREMENTAL,13,muted,false).setPadding(0,dp(10),0,dp(18));
    }
    private void banner(String title,String message,int color,int accent){
        LinearLayout l=panel(color,18);
        TextView text=line(l,title,23,accent,true);
        text.setAccessibilityHeading(true);
        text.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        line(l,message,15,ink,false);
        l.setLayoutParams(withMargin(0,10));
    }
    private void row(LinearLayout box,String title,String value){
        LinearLayout l=column(0);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(l);
        TextView label=line(l,title,15,muted,false);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView state=line(l,value,15,ink,true);
        state.setGravity(Gravity.END);
        state.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
    }
    private LinearLayout.LayoutParams withMargin(int top,int bottom){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.setMargins(0,dp(top),0,dp(bottom));
        return params;
    }
    private void button(String text,boolean primary,View.OnClickListener click){
        Button b=new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextSize(16);
        b.setTextColor(primary?bg:blue);
        b.setMinHeight(dp(54));
        b.setPadding(dp(14),dp(12),dp(14),dp(12));
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40758dea),shape(primary?blue:soft,18),null));
        b.setOnClickListener(click);
        b.setFilterTouchesWhenObscured(true);
        body.addView(b,withMargin(10,4));
    }
    private void helpButton(){
        button(t("Как это работает","How it works"),false,v->new AlertDialog.Builder(this)
                .setTitle("DND Fix")
                .setMessage(t("Приложение проверяет политику, а не физический звук. Оно не читает уведомления и не включает режим. Изменения действуют и после удаления приложения.\n\nОткат возвращает профиль, измеренный на Xiaomi 13. Это не сброс устройства. Для другого профиля доступна только проверка.\n\nПосле перезагрузки для проверки может понадобиться повторный запуск Shizuku. Для работы DND он не нужен.",
                "This checks policy, not physical sound. It does not read notifications or switch DND on. Changes survive uninstall.\n\nRestore returns the measured Xiaomi 13 profile. This is not a factory reset. Different profiles are read only.\n\nAfter reboot, restart Shizuku if required for a new check. DND works without it."))
                .setPositiveButton("OK",null).show());
    }
}
