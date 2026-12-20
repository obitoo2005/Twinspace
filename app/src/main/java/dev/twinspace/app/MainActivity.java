package dev.twinspace.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private static final int INK=0xff191930, MUTED=0xff585971, BLUE=0xff4936cc, BG=0xfff5f5fc;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static WeakReference<MainActivity> current=new WeakReference<>(null);
    private static volatile boolean busy;
    private static String status="";
    private record App(String name,String pkg,ApplicationInfo info,boolean copy) {}
    private List<App> apps=List.of();
    private final List<App> visible=new ArrayList<>();
    private boolean copies;
    private WorkProfile profile;
    private boolean work;
    private TextView notice,heading;
    private EditText search;
    private Button originals,clones;
    private ProgressBar progress;
    private final BaseAdapter adapter=new BaseAdapter() {
        public int getCount(){ return visible.size(); }
        public Object getItem(int i){ return visible.get(i); }
        public long getItemId(int i){ return i; }
        public View getView(int i,View recycled,ViewGroup parent) {
            App app=visible.get(i);
            LinearLayout row=box(false);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(round(Color.WHITE,18));
            row.setPadding(dp(14),dp(15),dp(14),dp(15));
            ImageView icon=new ImageView(MainActivity.this);
            icon.setImageDrawable(app.info.loadIcon(getPackageManager()));
            row.addView(icon,dp(44),dp(44));
            LinearLayout names=box(true);
            names.setPadding(dp(13),0,dp(8),0);
            TextView title=label(app.name,16,INK,true);
            title.setMaxLines(2);
            names.addView(title);
            TextView pkg=label(app.pkg,12,MUTED,false);
            pkg.setSingleLine(); pkg.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            names.addView(pkg);
            row.addView(names,new LinearLayout.LayoutParams(0,-2,1));
            TextView action=label(work?"Open  ›":isChatGPT(app.pkg)?"Accounts ›":app.copy?"Open  ›":"＋ Clone",14,BLUE,true);
            row.addView(action);
            return row;
        }
    };
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color,int radius){
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private LinearLayout box(boolean vertical){
        LinearLayout l=new LinearLayout(this); l.setOrientation(vertical?1:0); return l;
    }
    private TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private Button tab(String name,boolean showCopies){
        Button b=new Button(this); b.setText(name); b.setAllCaps(false);
        b.setOnClickListener(v->{copies=showCopies; search.setText(""); filter();});
        return b;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        current=new WeakReference<>(this);
        profile=new WorkProfile(this);
        work=ProfileAdmin.ownsWork(this);
        copies=state!=null && state.getBoolean("copies");
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().getDecorView();
        getWindow().getInsetsController().setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        LinearLayout root=box(true);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,w)->{
            Insets inset=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(dp(18)+inset.left,dp(16)+inset.top,dp(18)+inset.right,inset.bottom);
            return w;
        });
        LinearLayout brand=box(false); brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo=new ImageView(this); logo.setImageResource(R.drawable.logo);
        brand.addView(logo,dp(36),dp(36));
        brand.addView(label("  Twinspace",26,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        Button help=tab("Help",false); help.setTextColor(BLUE); help.setBackground(round(0xffe7e4ff,24));
        help.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("About copies")
            .setMessage("Choose a launcher app you have permission to copy. Each number creates a separate installation with fresh data. Reuse a number to update it.\n\nApps that rely on their original signature, package name, licensing or integrity checks may fail. Copies do not receive automatic store updates.\n\nKeep Twinspace installed. Clearing its data or uninstalling it can lose the signing keys needed for updates. Remove copies in Android app settings. No app files are uploaded.")
            .setPositiveButton("Got it",null).show());
        brand.addView(help,dp(72),dp(48)); root.addView(brand);
        TextView subtitle=label(work?"Work profile · Separate apps and data":"Separate installs, separate accounts.",15,MUTED,false);
        subtitle.setPadding(0,dp(8),0,dp(20)); root.addView(subtitle);
        Button workButton=tab(work?"Work apps":"Work profile",false);
        workButton.setTextColor(Color.WHITE); workButton.setBackground(round(BLUE,16));
        workButton.setOnClickListener(v->profile.open());
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(-1,dp(48));
        wp.bottomMargin=dp(10); root.addView(workButton,wp);
        if(work) {
            ProfileAdmin.enableCopies(this);
            help.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Work profile")
                .setMessage("Tap Work apps to install ChatGPT or other official apps through work Google Play. Sign in here separately. Work apps have a briefcase badge. Removing the profile in Android Settings deletes work data.")
                .setPositiveButton("OK",null).show());
            if(state==null) root.post(profile::workMenu);
        }
        LinearLayout tabs=box(false); tabs.setBackground(round(0xffe8e8f4,16));
        originals=tab("Apps",false); clones=tab("My copies",true);
        for(Button b:List.of(originals,clones)) tabs.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
        root.addView(tabs);
        if(work) tabs.setVisibility(View.GONE);
        search=new EditText(this); search.setHint("Search apps or packages"); search.setSingleLine();
        search.setTextSize(16); search.setTextColor(INK); search.setHintTextColor(MUTED);
        search.setBackground(round(Color.WHITE,16)); search.setPadding(dp(16),0,dp(16),0);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(52)); sp.topMargin=dp(14);
        root.addView(search,sp);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){filter();}
            public void afterTextChanged(Editable e){}
        });
        notice=label("",14,BLUE,true); root.addView(notice);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true); root.addView(progress,-1,dp(6));
        heading=label("Loading apps…",14,MUTED,true); heading.setPadding(0,dp(12),0,dp(12)); root.addView(heading);
        ListView list=new ListView(this); list.setDivider(null); list.setDividerHeight(dp(8)); list.setAdapter(adapter);
        list.setOnItemClickListener((parent,v,i,id)->{
            App a=visible.get(i);
            if(work) {
                profile.launch(a.pkg);
            } else if(isChatGPT(a.pkg)) {
                showAccounts(a.copy,()->{
                    if(a.copy){
                        Intent launch=getPackageManager().getLaunchIntentForPackage(a.pkg);
                        if(launch!=null) startActivity(launch);
                    } else if(!busy) configure(a);
                });
            } else if(a.copy) {
                Intent launch=getPackageManager().getLaunchIntentForPackage(a.pkg);
                if(launch!=null) startActivity(launch);
            } else if(!busy) configure(a);
        });
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root); filter(); refresh();
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putBoolean("copies",copies);}
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        profile.result(request,code);
    }
    @Override protected void onResume(){
        super.onResume();
        load();
    }
    private void load(){
        worker.execute(()->{
            PackageManager pm=getPackageManager();
            Map<String,App> found=new HashMap<>();
            for(ResolveInfo item:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                ApplicationInfo info=item.activityInfo.applicationInfo;
                String pkg=info.packageName;
                if(pkg.equals(getPackageName()) || found.containsKey(pkg)) continue;
                boolean copy=getSharedPreferences("copies",0).contains(pkg);
                found.put(pkg,new App(info.loadLabel(pm).toString(),pkg,info,copy));
            }
            List<App> result=new ArrayList<>(found.values());
            result.sort(Comparator.comparing(App::name,String.CASE_INSENSITIVE_ORDER));
            main.post(()->{if(!isDestroyed()){apps=result;filter();}});
        });
    }
    private void filter(){
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for(App a:apps) if(a.copy==copies && (a.name+" "+a.pkg).toLowerCase(Locale.ROOT).contains(q)) visible.add(a);
        for(Button b:List.of(originals,clones)){
            boolean active=(b==clones)==copies;
            b.setTextColor(active?Color.WHITE:MUTED); b.setBackground(round(active?BLUE:Color.TRANSPARENT,16));
        }
        heading.setText(visible.isEmpty()?(q.isEmpty()?(copies?"No copies yet. Choose an app to begin.":"No apps found"):"No matches"):
                visible.size()+(copies?" installed copies":" available apps"));
        adapter.notifyDataSetChanged();
    }
    private void refresh(){
        notice.setText(status); notice.setVisibility(status.isEmpty()?View.GONE:View.VISIBLE);
        notice.setPadding(0,dp(12),0,0);
        progress.setVisibility(busy?View.VISIBLE:View.GONE);
    }
    static void report(String message){
        main.post(()->{
            status=message;
            MainActivity a=current.get();
            if(a!=null && !a.isDestroyed()){a.refresh(); if(!busy)a.load();}
        });
    }
    private static final String CHATGPT="com.openai.chatgpt";
    static boolean isChatGPT(String pkg){
        return CHATGPT.equals(pkg) || pkg.matches("com\\.openai\\.chatgpt\\.twin[1-9][0-9]{0,2}");
    }
    AlertDialog showAccounts(boolean existingCopy,Runnable originalAction){
        String message="ChatGPT can reject sign-in when a copy has a different package name and signature. "
                +"Choose Work profile to install the official app separately from Google Play. Open the briefcase-marked ChatGPT to sign in.\n\n"
                +"You can also choose Browser or More → Original app and use Settings → Switch account → Add account."
                +(existingCopy?"\n\nYour existing copy will stay installed. Signing in elsewhere won’t sign you into that copy.":"");
        return new AlertDialog.Builder(this).setTitle("ChatGPT accounts")
                .setMessage(message)
                .setPositiveButton("Work profile",(d,w)->{
                    if(getSystemService(android.content.pm.CrossProfileApps.class).getTargetUserProfiles().isEmpty()){
                        profile.open();
                        return;
                    }
                    new AlertDialog.Builder(this).setTitle("ChatGPT in Work")
                            .setItems(new String[]{"Work apps · Google Play (recommended)","Copy original APK to Work"},(dialog,index)->{
                                if(index==0) profile.open();
                                else {
                                    try { WorkCopyActivity.send(this,getPackageManager().getApplicationInfo(CHATGPT,0)); }
                                    catch(PackageManager.NameNotFoundException e){profile.open();}
                                }
                            }).show();
                })
                .setNegativeButton("Browser",(d,w)->openChatBrowser())
                .setNeutralButton("More",(d,w)->new AlertDialog.Builder(this)
                        .setTitle("ChatGPT options")
                        .setItems(new String[]{"Original app",existingCopy?"Open copy":"Clone anyway"},(more,index)->{
                    if(index==1){originalAction.run();return;}
                    Intent launch=getPackageManager().getLaunchIntentForPackage(CHATGPT);
                    try {
                        if(launch!=null) startActivity(launch);
                        else startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+CHATGPT)).setPackage("com.android.vending"));
                    } catch(ActivityNotFoundException | SecurityException e){
                        report("Install ChatGPT by OpenAI from Google Play or use chatgpt.com.");
                    }
                }).show()).show();
    }
    private void openChatBrowser(){
        // Only list general web browsers so a ChatGPT app link cannot reopen a copy.
        Intent web=new Intent(Intent.ACTION_VIEW,Uri.parse("https://chatgpt.com/")).addCategory(Intent.CATEGORY_BROWSABLE);
        PackageManager pm=getPackageManager();
        ArrayList<ResolveInfo> browsers=new ArrayList<>();
        ArrayList<String> labels=new ArrayList<>();
        Intent browserProbe=new Intent(web).setData(Uri.parse("https://browser.invalid/"));
        for(ResolveInfo candidate:pm.queryIntentActivities(browserProbe,PackageManager.MATCH_ALL|PackageManager.GET_RESOLVED_FILTER)){
            if(candidate.filter==null || candidate.filter.countDataAuthorities()!=0 || isChatGPT(candidate.activityInfo.packageName)) continue;
            browsers.add(candidate);
            labels.add(candidate.loadLabel(pm)+"\n"+candidate.activityInfo.packageName);
        }
        if(browsers.isEmpty()){
            report("Open https://chatgpt.com in your browser to sign in or sign up.");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Open chatgpt.com with")
                .setItems(labels.toArray(new String[0]),(dialog,index)->{
                    ActivityInfo browser=browsers.get(index).activityInfo;
                    try { startActivity(web.setClassName(browser.packageName,browser.name)); }
                    catch(ActivityNotFoundException | SecurityException e){report("Open https://chatgpt.com in your browser.");}
                }).setNegativeButton("Cancel",null).show();
    }
    private void configure(App app){
        if(!getSystemService(android.content.pm.CrossProfileApps.class).getTargetUserProfiles().isEmpty()){
            new AlertDialog.Builder(this).setTitle(app.name)
                    .setItems(new String[]{"Copy to Work","Create numbered APK"},(d,index)->{
                        if(index==0) WorkCopyActivity.send(this,app.info);
                        else numbered(app);
                    }).show();
        } else numbered(app);
    }
    private void numbered(App app){
        if(!getPackageManager().canRequestPackageInstalls()){
            new AlertDialog.Builder(this).setTitle("Allow installation")
                .setMessage("Enable “Allow from this source” for Twinspace, then return and select the app again. Android will ask you to confirm each installation.")
                .setPositiveButton("Settings",(d,w)->startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()))))
                .setNegativeButton("Cancel",null).show(); return;
        }
        int next=1;
        Set<String> installed=new HashSet<>();
        for(App a:apps) installed.add(a.pkg);
        while(next<999 && installed.contains(Cloner.id(app.pkg,next))) next++;
        LinearLayout form=box(true); form.setPadding(dp(24),dp(12),dp(24),0);
        EditText number=new EditText(this); number.setInputType(InputType.TYPE_CLASS_NUMBER); number.setText(""+next);
        EditText name=new EditText(this); name.setSingleLine(); name.setHint(app.name+" "+next);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        form.addView(label("Copy number (1–999)",14,MUTED,true)); form.addView(number);
        form.addView(label("Optional display name",14,MUTED,true)); form.addView(name);
        TextView detail=label("",14,MUTED,false); form.addView(detail);
        number.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){
                try {
                    int slot=Integer.parseInt(s.toString());
                    String pkg=Cloner.id(app.pkg,slot);
                    name.setHint(app.name+" "+slot);
                    detail.setText(pkg+"\n\n"+(installed.contains(pkg)?"This updates an installed copy.":"Starts with empty app data.")+" A new signature may prevent some apps from working. Keep Twinspace open until Android asks to install.");
                } catch(IllegalArgumentException e){detail.setText("Choose a number from 1 to 999.");}
            }
        });
        number.setText(""+next);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Clone "+app.name).setView(scroll)
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            try {
                int slot=Integer.parseInt(number.getText().toString());
                String pkg=Cloner.id(app.pkg,slot);
                String title=name.getText().toString().trim();
                if(!busy) begin(app,slot,pkg,title.isEmpty()?app.name+" "+slot:title);
                dialog.dismiss();
            } catch(IllegalArgumentException e){number.setError("Enter 1–999");}
        });
    }
    private void begin(App app,int slot,String pkg,String title){
        busy=true; status="Preparing "+title; refresh();
        Context context=getApplicationContext();
        worker.execute(()->{
            File dir=new File(context.getCacheDir(),"stage");
            clear(dir);
            String result;
            try {
                Cloner.create(context,app.pkg,slot,title,dir,MainActivity::report);
                context.getSharedPreferences("copies",0).edit().putString(pkg,app.pkg).commit();
                InstallReceiver.install(context,dir,pkg);
                result="Check the Android installer to finish.";
            } catch(Exception | LinkageError e){
                result="Could not create copy. "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());
            } finally { clear(dir); }
            busy=false; report(result);
        });
    }
    private static void clear(File dir){
        File[] files=dir.listFiles();
        if(files!=null) for(File f:files) f.delete();
    }
}
