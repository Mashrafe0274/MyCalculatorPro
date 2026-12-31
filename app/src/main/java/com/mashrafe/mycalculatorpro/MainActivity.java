package com.mashrafe.mycalculatorpro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Stack;

public class MainActivity extends Activity {
    // ---------- theme ----------
    static class Th{int bg,card,card2,text,muted,accent,accentText,btn,btnText,op,eq,eqText,line;}
    Th th; String themeMode;
    SharedPreferences sp;
    FrameLayout root; LinearLayout content; LinearLayout navBar;
    String page="home"; boolean sci=false; boolean deg=true; boolean inv=false; java.math.BigDecimal ans=java.math.BigDecimal.ZERO;
    String expr=""; TextView display, preview;
    static boolean splashShown=false;
    final Handler handler=new Handler(Looper.getMainLooper());

    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    SharedPreferences sp(){return sp;}

    Th makeTheme(String mode){
        boolean dark;
        if(mode.equals("dark"))dark=true;
        else if(mode.equals("light"))dark=false;
        else if(mode.equals("mid"))dark=true;
        else dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        Th t=new Th();
        if(mode.equals("mid")){
            t.bg=0xFF123524;t.card=0xFF1B4A33;t.card2=0xFF256044;t.text=0xFFFFF8E7;t.muted=0xFFC9D8C5;
            t.accent=0xFFE8C766;t.accentText=0xFF123524;t.btn=0xFF1B4A33;t.btnText=0xFFFFF8E7;
            t.op=0xFF2E7D52;t.eq=0xFFE8C766;t.eqText=0xFF123524;t.line=0xFF2E7D52;
        }else if(dark){
            t.bg=0xFF02140C;t.card=0xFF07301E;t.card2=0xFF0B4229;t.text=0xFFFFF8E7;t.muted=0xFFA9BFA9;
            t.accent=0xFFE8C766;t.accentText=0xFF02140C;t.btn=0xFF0B4229;t.btnText=0xFFFFF8E7;
            t.op=0xFF14532D;t.eq=0xFFE8C766;t.eqText=0xFF02140C;t.line=0xFF14532D;
        }else{
            t.bg=0xFFF4F7F0;t.card=0xFFFFFFFF;t.card2=0xFFEAF3E4;t.text=0xFF123524;t.muted=0xFF5C6B5C;
            t.accent=0xFF9A7B12;t.accentText=0xFFFFFFFF;t.btn=0xFFFFFFFF;t.btnText=0xFF123524;
            t.op=0xFFDCEBCE;t.eq=0xFF0A5C36;t.eqText=0xFFFFFFFF;t.line=0xFFD5E2CC;
        }
        return t;
    }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        sp=getSharedPreferences("calc",MODE_PRIVATE);
        themeMode=sp.getString("theme","dark");
        th=makeTheme(themeMode);
        root=new FrameLayout(this);
        root.setBackgroundColor(th.bg);
        setContentView(root);
        if(!splashShown && b==null){ splashShown=true; showSplash(); }
        else buildMain();
    }

    void showSplash(){
        LinearLayout l=col(); l.setGravity(Gravity.CENTER); l.setBackgroundColor(0xFF02140C);
        ImageView iv=new ImageView(this); iv.setImageResource(R.mipmap.ic_launcher);
        l.addView(iv,new LinearLayout.LayoutParams(dp(96),dp(96)));
        l.addView(tv("My Calculator Pro",26,0xFFFFF8E7,true,Gravity.CENTER));
        l.addView(tv("Welcome",16,0xFFE8C766,false,Gravity.CENTER));
        l.addView(tv("Calculate everything, easily",13,0xFFA9BFA9,false,Gravity.CENTER));
        ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100); LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(200),dp(8));
        pp.topMargin=dp(18); l.addView(pb,pp);
        root.addView(l,fill());
        final int[] p={0};
        Runnable r=new Runnable(){public void run(){
            p[0]+=4; pb.setProgress(p[0]);
            if(p[0]<100) handler.postDelayed(this,160);
            else buildMain();
        }};
        handler.postDelayed(r,160);
        l.setOnClickListener(v->{handler.removeCallbacksAndMessages(null);buildMain();});
    }

    // ---------- ui helpers ----------
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    FrameLayout.LayoutParams fill(){return new FrameLayout.LayoutParams(-1,-1);}
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    LinearLayout.LayoutParams lpw(float weight){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,weight);return p;}
    TextView tv(String s,float size,int color,boolean bold,int grav){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);t.setGravity(grav);
        t.setPadding(dp(6),dp(3),dp(6),dp(3));return t;
    }
    GradientDrawable bg(int color,int radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(color);
        g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(1),stroke);return g;
    }
    Button btn(String s,int bgc,int tc,float size){
        Button b=new Button(this);b.setText(s);b.setTextColor(tc);b.setTextSize(size);
        b.setAllCaps(false);b.setBackground(bg(bgc,14,th.line));
        b.setPadding(dp(4),dp(4),dp(4),dp(4));b.setMinHeight(0);b.setMinimumHeight(0);
        return b;
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void copy(String s){
        ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("result",s));
        toast("Copied");
    }

    void buildMain(){
        root.removeAllViews();
        LinearLayout main=col(); main.setBackgroundColor(th.bg);
        // top bar
        LinearLayout top=row(); top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10),dp(8),dp(10),dp(4));
        Button menu=btn("☰",th.card,th.accent,20);
        menu.setOnClickListener(v->showMenu());
        top.addView(menu,lp(dp(46),dp(42)));
        ImageView iv=new ImageView(this); iv.setImageResource(R.mipmap.ic_launcher);
        top.addView(iv,lp(dp(36),dp(36)));
        LinearLayout tt=col();
        tt.addView(tv("My Calculator Pro",18,th.text,true,Gravity.LEFT));
        tt.addView(tv("Version 1.0",11,th.muted,false,Gravity.LEFT));
        top.addView(tt,lpw(1));
        Button search=btn("🔍",th.card,th.text,16);
        search.setOnClickListener(v->showPage("tools"));
        top.addView(search,lp(dp(46),dp(42)));
        main.addView(top);
        content=col();
        ScrollView sv=new ScrollView(this); sv.addView(content);
        main.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
        // bottom nav
        navBar=row(); navBar.setBackground(bg(th.card,0,th.line));
        navBar.setPadding(dp(6),dp(6),dp(6),dp(6));
        String[][] nav={{"home","🧮\nHome"},{"tools","🧰\nTools"},{"history","🕘\nHistory"},{"settings","⚙️\nSettings"}};
        for(String[] n:nav){
            boolean sel=page.equals(n[0]);
            Button b=btn(n[1],sel?th.accent:th.card,sel?th.accentText:th.text,12);
            b.setOnClickListener(v->showPage(n[0]));
            LinearLayout.LayoutParams p=lpw(1);p.setMargins(dp(3),0,dp(3),0);
            navBar.addView(b,p);
        }
        main.addView(navBar);
        root.addView(main,fill());
        render();
        if(sp.getBoolean("auto_update",true)) checkUpdate(false);
    }

    void showPage(String p){page=p;buildMain();}
    void render(){
        content.removeAllViews(); content.setPadding(dp(12),dp(6),dp(12),dp(16));
        if(page.equals("home"))renderHome();
        else if(page.equals("tools"))renderTools("");
        else if(page.equals("history"))renderHistory();
        else if(page.equals("settings"))renderSettings();
        else if(page.startsWith("tool:"))renderTool(toolById(page.substring(5)));
    }

    // ---------- calculator ----------
    void renderHome(){
        // favourite + recent chips
        List<Tool> favs=favTools(), rec=recentTools();
        if(!favs.isEmpty()){
            content.addView(tv("⭐ Favourite",14,th.accent,true,Gravity.LEFT));
            content.addView(chipRow(favs));
        }
        if(!rec.isEmpty()){
            content.addView(tv("🕘 Recent",14,th.accent,true,Gravity.LEFT));
            content.addView(chipRow(rec));
        }
        LinearLayout card=col();card.setBackground(bg(th.card,18,th.line));
        card.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout modeRow=row();
        Button b1=btn("Basic",!sci?th.accent:th.card2,!sci?th.accentText:th.text,13);
        Button b2=btn("Scientific",sci?th.accent:th.card2,sci?th.accentText:th.text,13);
        b1.setOnClickListener(v->{sci=false;render();});
        b2.setOnClickListener(v->{sci=true;render();});
        modeRow.addView(b1,lpw(1));modeRow.addView(b2,lpw(1));
        card.addView(modeRow);
        display=tv(expr.isEmpty()?"0":expr,34,th.text,true,Gravity.RIGHT);
        display.setSingleLine(false);
        card.addView(display);
        preview=tv(previewText(),16,th.muted,false,Gravity.RIGHT);
        card.addView(preview);
        content.addView(card);
        if(sci){
            String[][] sciKeys={
                {deg?"DEG":"RAD","INV",inv?"sin⁻¹":"sin",inv?"cos⁻¹":"cos",inv?"tan⁻¹":"tan"},
                {"log","ln","√","x²","xʸ"},
                {"π","e","ANS","(",")"},
                {"!","%","⌫","C","="}};
            for(String[] r:sciKeys)content.addView(keyRow(r,true));
        }
        String[][] keys={
            {"C","⌫","%","÷"},{"7","8","9","×"},{"4","5","6","−"},
            {"1","2","3","+"},{"±","0",".","="}};
        for(String[] r:keys)content.addView(keyRow(r,false));
        Button tools=btn("🧰  All Tools — Finance • Health • Converter • Math",th.card2,th.text,14);
        tools.setOnClickListener(v->showPage("tools"));
        LinearLayout.LayoutParams tp=lp(-1,dp(50));tp.topMargin=dp(10);
        content.addView(tools,tp);
    }
    LinearLayout chipRow(List<Tool> tools){
        LinearLayout r=row();
        for(Tool t:tools){
            Button b=btn(t.icon+" "+t.name,th.card,th.text,12);
            b.setOnClickListener(v->openTool(t));
            LinearLayout.LayoutParams p=lp(-2,dp(40));p.setMargins(dp(3),dp(3),dp(3),dp(6));
            r.addView(b,p);
        }
        ScrollView sv=new ScrollView(this);
        android.widget.HorizontalScrollView hs=new android.widget.HorizontalScrollView(this);
        hs.addView(r);
        LinearLayout wrap=col();wrap.addView(hs);return wrap;
    }
    LinearLayout keyRow(String[] keys,boolean sciRow){
        LinearLayout r=row();
        for(String k:keys){
            int bgc,tc;
            if(k.equals("=")){bgc=th.eq;tc=th.eqText;}
            else if("÷×−+%".contains(k)||sciRow){bgc=th.op;tc=th.text;}
            else if(k.equals("C")||k.equals("⌫")){bgc=th.card2;tc=th.accent;}
            else{bgc=th.btn;tc=th.btnText;}
            Button b=btn(k,bgc,tc,sciRow?15:20);
            b.setOnClickListener(v->press(k));
            LinearLayout.LayoutParams p=lpw(1);
            p.height=dp(sciRow?46:58);p.setMargins(dp(3),dp(3),dp(3),dp(3));
            r.addView(b,p);
        }
        return r;
    }
    void press(String k){
        switch(k){
            case "C": expr="";break;
            case "⌫": if(!expr.isEmpty())expr=expr.substring(0,expr.length()-1);break;
            case "=": {
                try{
                    java.math.BigDecimal v=CalcEngine.eval(expr,deg,ans);
                    ans=v;
                    String res=CalcEngine.format(v);
                    addHistory(expr+" = "+res);
                    expr=res;
                }catch(Exception e){toast("Invalid expression");}
                break;}
            case "±": expr=expr.startsWith("-")?expr.substring(1):"-"+expr;break;
            case "x²": expr+="^2";break;
            case "xʸ": expr+="^";break;
            case "√": expr+="√(";break;
            case "sin": case "cos": case "tan": case "log": case "ln":
            case "sin⁻¹": case "cos⁻¹": case "tan⁻¹":
                expr+=k+"(";break;
            case "DEG": case "RAD": deg=!deg; render(); return;
            case "INV": inv=!inv; render(); return;
            case "ANS": expr+="ANS";break;
            default: expr+=k;
        }
        if(display!=null){display.setText(expr.isEmpty()?"0":expr);preview.setText(previewText());}
    }
    String previewText(){
        if(expr.isEmpty())return "";
        try{return "= "+CalcEngine.format(CalcEngine.eval(expr,deg,ans));}catch(Exception e){return "";}
    }
    static String fmt(double v){
        if(Double.isNaN(v)||Double.isInfinite(v))return "Error";
        if(v==Math.rint(v)&&Math.abs(v)<1e15)return String.valueOf((long)v);
        DecimalFormat df=new DecimalFormat("0.##########");
        return df.format(v);
    }
    static String fmt2(double v){
        DecimalFormat df=new DecimalFormat("#,##0.00");
        return df.format(v);
    }

    // ---------- tools registry ----------
    static class Tool{
        String id,name,cat,icon; String[] fields; String note;
        Tool(String id,String name,String cat,String icon,String[] fields,String note){
            this.id=id;this.name=name;this.cat=cat;this.icon=icon;this.fields=fields;this.note=note;}
    }
    static final String[] CATS={"Finance","Health","Converter","Math"};
    List<Tool> tools(){
        List<Tool> l=new ArrayList<>();
        l.add(new Tool("emi","Loan / EMI","Finance","🏦",new String[]{"Loan amount","Yearly interest %","Months"},"Monthly instalment, total payment and total interest."));
        l.add(new Tool("sinterest","Simple Interest","Finance","💵",new String[]{"Principal","Yearly rate %","Years"},""));
        l.add(new Tool("cinterest","Compound Interest","Finance","📈",new String[]{"Principal","Yearly rate %","Years","Times per year"},""));
        l.add(new Tool("discount","Discount","Finance","🏷️",new String[]{"Price","Discount %"},""));
        l.add(new Tool("profit","Profit / Loss","Finance","⚖️",new String[]{"Cost price","Selling price"},""));
        l.add(new Tool("zakat","Zakat","Finance","🤲",new String[]{"Total wealth","Nisab amount"},"Zakat is 2.5% when wealth reaches nisab."));
        l.add(new Tool("tax","Tax / VAT","Finance","🧾",new String[]{"Amount","Tax %"},"Shows amount with tax added and tax removed."));
        l.add(new Tool("currency","Currency Converter","Finance","💱",new String[]{"Amount"},"Offline approximate rates — you can edit the rate. Not live."));
        l.add(new Tool("split","Tip & Split Bill","Finance","🍽️",new String[]{"Bill amount","Tip %","People"},""));
        l.add(new Tool("bmi","BMI","Health","❤️",new String[]{"Weight (kg)","Height (cm)"},"WHO categories. Source: WHO."));
        l.add(new Tool("bmr","BMR & Calories","Health","🔥",new String[]{"Weight (kg)","Height (cm)","Age (years)"},"Mifflin–St Jeor formula. Choose Male/Female below."));
        l.add(new Tool("age","Age Calculator","Health","🎂",new String[]{"Birth year","Birth month (1-12)","Birth day"},""));
        String[] convNames={"Length","Weight","Temperature","Area","Volume","Speed","Time"};
        String[] convIcons={"📏","⚖️","🌡️","⬜","🧴","🚗","⏱️"};
        for(int i=0;i<convNames.length;i++)
            l.add(new Tool("conv"+i,convNames[i]+" Converter","Converter",convIcons[i],new String[]{"Value"},""));
        l.add(new Tool("percent","Percentage","Math","%",new String[]{"Percent %","Of value"},"Also shows percent change to the value."));
        l.add(new Tool("average","Average","Math","📊",new String[]{"Numbers (comma separated)"},"Example format: 10, 20, 30"));
        l.add(new Tool("ratio","Ratio Simplify","Math","➗",new String[]{"First number","Second number"},""));
        l.add(new Tool("gcdlcm","GCD / LCM","Math","🔢",new String[]{"First number","Second number"},""));
        l.add(new Tool("prime","Prime Check","Math","✨",new String[]{"Number"},""));
        l.add(new Tool("fraction","Fraction Simplify","Math","½",new String[]{"Numerator","Denominator"},""));
        l.add(new Tool("power","Power & Root","Math","xʸ",new String[]{"Base","Power"},"Also shows square root of base."));
        l.add(new Tool("factorial","Factorial","Math","!",new String[]{"Number"},""));
        return l;
    }
    Tool toolById(String id){for(Tool t:tools())if(t.id.equals(id))return t;return tools().get(0);}
    Set<String> favSet(){return new HashSet<>(sp.getStringSet("favs",new HashSet<>()));}
    List<Tool> favTools(){List<Tool> o=new ArrayList<>();Set<String> f=favSet();
        for(Tool t:tools())if(f.contains(t.id))o.add(t);return o;}
    List<Tool> recentTools(){List<Tool> o=new ArrayList<>();
        String r=sp.getString("recent","");if(r.isEmpty())return o;
        for(String id:r.split(",")){for(Tool t:tools())if(t.id.equals(id))o.add(t);}return o;}
    void openTool(Tool t){
        String r=sp.getString("recent","");
        List<String> ids=new ArrayList<>();
        if(!r.isEmpty())ids.addAll(Arrays.asList(r.split(",")));
        ids.remove(t.id);ids.add(0,t.id);
        while(ids.size()>6)ids.remove(ids.size()-1);
        sp.edit().putString("recent",String.join(",",ids)).apply();
        page="tool:"+t.id;buildMain();
    }

    String toolSearch=""; String toolCat="All";
    void renderTools(String unused){
        content.addView(tv("🧰 All Tools",20,th.text,true,Gravity.LEFT));
        EditText search=new EditText(this);
        search.setHint("Search feature…");search.setText(toolSearch);
        search.setTextColor(th.text);search.setHintTextColor(th.muted);
        search.setBackground(bg(th.card,14,th.line));search.setPadding(dp(14),dp(10),dp(14),dp(10));
        search.setSingleLine(true);
        content.addView(search,lp(-1,dp(48)));
        LinearLayout cats=row();
        String[] all={"All","Finance","Health","Converter","Math","⭐"};
        for(String c:all){
            boolean sel=toolCat.equals(c);
            Button b=btn(c,sel?th.accent:th.card,sel?th.accentText:th.text,12);
            b.setOnClickListener(v->{toolCat=c;render();});
            LinearLayout.LayoutParams p=lpw(1);p.height=dp(40);p.setMargins(dp(2),dp(6),dp(2),dp(6));
            cats.addView(b,p);
        }
        content.addView(cats);
        LinearLayout list=col();content.addView(list);
        Runnable fill=()->{
            list.removeAllViews();
            String q=toolSearch.trim().toLowerCase(Locale.US);
            int shown=0;
            for(Tool t:tools()){
                if(toolCat.equals("⭐")&&!favSet().contains(t.id))continue;
                if(!toolCat.equals("All")&&!toolCat.equals("⭐")&&!t.cat.equals(toolCat))continue;
                if(!q.isEmpty()&&!t.name.toLowerCase(Locale.US).contains(q)
                        &&!t.cat.toLowerCase(Locale.US).contains(q))continue;
                list.addView(toolRow(t));shown++;
            }
            if(shown==0)list.addView(tv("No feature found. Try another word.",14,th.muted,false,Gravity.CENTER));
        };
        fill.run();
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){toolSearch=s.toString();fill.run();}
            public void afterTextChanged(Editable e){}
        });
    }
    View toolRow(Tool t){
        LinearLayout r=row();r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(bg(th.card,14,th.line));r.setPadding(dp(12),dp(8),dp(8),dp(8));
        r.addView(tv(t.icon,20,th.accent,true,Gravity.CENTER),lp(dp(44),dp(44)));
        LinearLayout mid=col();
        mid.addView(tv(t.name,15,th.text,true,Gravity.LEFT));
        mid.addView(tv(t.cat,11,th.muted,false,Gravity.LEFT));
        r.addView(mid,lpw(1));
        boolean fav=favSet().contains(t.id);
        Button star=btn(fav?"★":"☆",th.card2,fav?th.accent:th.muted,18);
        star.setOnClickListener(v->{
            Set<String> f=favSet();
            if(f.contains(t.id))f.remove(t.id);else f.add(t.id);
            sp.edit().putStringSet("favs",f).apply();render();
        });
        r.addView(star,lp(dp(44),dp(44)));
        r.setOnClickListener(v->openTool(t));
        LinearLayout.LayoutParams p=lp(-1,-2);p.setMargins(0,dp(4),0,dp(4));
        r.setLayoutParams(p);
        return r;
    }

    // ---------- generic tool page ----------
    int selA=0,selB=1; boolean male=true;
    void renderTool(Tool t){
        Button back=btn("← Back to Tools",th.card,th.text,13);
        back.setOnClickListener(v->showPage("tools"));
        content.addView(back,lp(-1,dp(44)));
        content.addView(tv(t.icon+"  "+t.name,21,th.text,true,Gravity.LEFT));
        if(t.note!=null&&!t.note.isEmpty())
            content.addView(tv(t.note,12,th.muted,false,Gravity.LEFT));
        final EditText[] inputs=new EditText[t.fields.length];
        for(int i=0;i<t.fields.length;i++){
            content.addView(tv(t.fields[i],13,th.muted,true,Gravity.LEFT));
            EditText e=new EditText(this);
            e.setHint(t.fields[i]);e.setTextColor(th.text);e.setHintTextColor(th.muted);
            e.setBackground(bg(th.card,12,th.line));e.setPadding(dp(14),dp(10),dp(14),dp(10));
            e.setSingleLine(true);
            e.setInputType(t.id.equals("average")
                ?InputType.TYPE_CLASS_TEXT
                :InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL|InputType.TYPE_NUMBER_FLAG_SIGNED);
            inputs[i]=e;content.addView(e,lp(-1,dp(50)));
        }
        // selectors
        final String[] labelsA,labelsB;
        if(t.id.startsWith("conv")){
            int cat=Integer.parseInt(t.id.substring(4));
            labelsA=CalcEngine.UNITS[cat];labelsB=CalcEngine.UNITS[cat];
            if(selA>=labelsA.length)selA=0;if(selB>=labelsB.length)selB=Math.min(1,labelsB.length-1);
            content.addView(selectorRow("From",labelsA,true,t));
            content.addView(selectorRow("To",labelsB,false,t));
        }else if(t.id.equals("currency")){
            labelsA=CalcEngine.CURRENCIES;labelsB=CalcEngine.CURRENCIES;
            if(selA>=labelsA.length)selA=1;if(selB>=labelsB.length)selB=0;
            content.addView(selectorRow("From",labelsA,true,t));
            content.addView(selectorRow("To",labelsB,false,t));
            content.addView(tv("Rate (units per 1 USD) — offline approximate, editable:",12,th.muted,true,Gravity.LEFT));
        }else if(t.id.equals("bmr")){
            LinearLayout r=row();
            Button m=btn("Male",male?th.accent:th.card,male?th.accentText:th.text,14);
            Button f=btn("Female",!male?th.accent:th.card,!male?th.accentText:th.text,14);
            m.setOnClickListener(v->{male=true;render();});
            f.setOnClickListener(v->{male=false;render();});
            r.addView(m,lpw(1));r.addView(f,lpw(1));content.addView(r);
        }
        final EditText rateEdit=new EditText(this);
        if(t.id.equals("currency")){
            rateEdit.setText(String.valueOf(CalcEngine.RATES_PER_USD[selA]));
            rateEdit.setTextColor(th.text);rateEdit.setBackground(bg(th.card,12,th.line));
            rateEdit.setPadding(dp(14),dp(10),dp(14),dp(10));rateEdit.setSingleLine(true);
            rateEdit.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
            content.addView(rateEdit,lp(-1,dp(50)));
            content.addView(tv("Offline rate — not live. Edit it if you know today's rate.",11,th.muted,false,Gravity.LEFT));
        }
        TextView result=tv("",16,th.text,false,Gravity.LEFT);
        result.setBackground(bg(th.card,14,th.line));result.setPadding(dp(14),dp(12),dp(14),dp(12));
        Button calc=btn("Calculate",th.eq,th.eqText,16);
        LinearLayout.LayoutParams cp=lp(-1,dp(54));cp.topMargin=dp(10);
        content.addView(calc,cp);
        LinearLayout.LayoutParams rp=lp(-1,-2);rp.topMargin=dp(10);
        content.addView(result,rp);
        LinearLayout actions=row();
        Button copyB=btn("📋 Copy result",th.card,th.text,13);
        Button shareB=btn("↗ Share result",th.card,th.text,13);
        copyB.setOnClickListener(v->{if(!result.getText().toString().isEmpty())copy(result.getText().toString());else toast("Calculate first");});
        shareB.setOnClickListener(v->{
            if(result.getText().toString().isEmpty()){toast("Calculate first");return;}
            Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT,t.name+"\n"+result.getText().toString());
            startActivity(Intent.createChooser(i,"Share result"));
        });
        actions.addView(copyB,lpw(1));actions.addView(shareB,lpw(1));
        content.addView(actions);
        calc.setOnClickListener(v->{
            try{
                String out=computeTool(t,inputs,rateEdit);
                result.setText(out);
                addHistory(t.name+": "+out.replace("\n"," | "));
            }catch(Exception e){
                result.setText("⚠️ "+(e.getMessage()==null?"Please check the numbers":e.getMessage()));
            }
        });
    }
    View selectorRow(String label,String[] options,boolean isA,Tool t){
        LinearLayout wrap=col();
        wrap.addView(tv(label,13,th.muted,true,Gravity.LEFT));
        LinearLayout r=row();
        for(int i=0;i<options.length;i++){
            final int idx=i;
            boolean sel=isA?selA==i:selB==i;
            Button b=btn(options[i],sel?th.accent:th.card,sel?th.accentText:th.text,12);
            b.setOnClickListener(v->{if(isA)selA=idx;else selB=idx;render();});
            LinearLayout.LayoutParams p=lp(-2,dp(40));p.setMargins(dp(2),dp(2),dp(2),dp(2));
            r.addView(b,p);
        }
        android.widget.HorizontalScrollView hs=new android.widget.HorizontalScrollView(this);
        hs.addView(r);wrap.addView(hs);
        return wrap;
    }
    double num(EditText e){
        String s=e.getText().toString().trim();
        if(s.isEmpty())throw new CalcEngine.CalcException("Please fill every box");
        try{return Double.parseDouble(s);}
        catch(Exception ex){throw new CalcEngine.CalcException("Invalid number: "+s);}
    }
    String computeTool(Tool t,EditText[] in,EditText rateEdit){
        switch(t.id){
            case "emi":{double p=num(in[0]),r=num(in[1]),m=num(in[2]);
                double e=CalcEngine.emi(p,r,m);
                return "Monthly EMI: "+fmt2(e)+"\nTotal payment: "+fmt2(e*m)
                    +"\nTotal interest: "+fmt2(e*m-p);}
            case "sinterest":{double p=num(in[0]);double i=CalcEngine.simpleInterest(p,num(in[1]),num(in[2]));
                return "Interest: "+fmt2(i)+"\nTotal: "+fmt2(p+i);}
            case "cinterest":{double p=num(in[0]);
                double a=CalcEngine.compoundAmount(p,num(in[1]),num(in[2]),num(in[3]));
                return "Final amount: "+fmt2(a)+"\nInterest earned: "+fmt2(a-p);}
            case "discount":{double p=num(in[0]),d=num(in[1]);
                return "You pay: "+fmt2(CalcEngine.discountPrice(p,d))
                    +"\nYou save: "+fmt2(p-CalcEngine.discountPrice(p,d));}
            case "profit":{double c=num(in[0]),s=num(in[1]);
                return (s>=c?"Profit: ":"Loss: ")+fmt2(Math.abs(s-c))
                    +"\nPercentage: "+fmt2(CalcEngine.profitPct(c,s))+"%";}
            case "zakat":{double w=num(in[0]),n=num(in[1]);double z=CalcEngine.zakat(w,n);
                return z>0?"Zakat payable (2.5%): "+fmt2(z)
                    :"Wealth is below nisab — zakat not due on this amount.";}
            case "tax":{double a=num(in[0]),p=num(in[1]);
                return "With tax added: "+fmt2(CalcEngine.vatAdd(a,p))
                    +"\nTax part: "+fmt2(CalcEngine.vatAdd(a,p)-a)
                    +"\nIf tax already included, before tax: "+fmt2(CalcEngine.vatRemove(a,p));}
            case "currency":{double a=num(in[0]);
                double[] rates=CalcEngine.RATES_PER_USD.clone();
                String rs=rateEdit.getText().toString().trim();
                if(!rs.isEmpty())rates[selA]=Double.parseDouble(rs);
                double out=CalcEngine.convertCurrency(a,selA,selB,rates);
                return fmt2(a)+" "+CalcEngine.CURRENCIES[selA]+" = "+fmt2(out)
                    +" "+CalcEngine.CURRENCIES[selB]+"\n(offline approximate rate)";}
            case "split":{double b=num(in[0]),tip=num(in[1]),people=num(in[2]);
                if(people<1)throw new CalcEngine.CalcException("People must be at least 1");
                double total=b*(1+tip/100);
                return "Total with tip: "+fmt2(total)+"\nPer person: "+fmt2(total/people);}
            case "bmi":{double b=CalcEngine.bmi(num(in[0]),num(in[1]));
                return "BMI: "+fmt2(b)+"\nCategory: "+CalcEngine.bmiCategory(b);}
            case "bmr":{double b=CalcEngine.bmr(male,num(in[0]),num(in[1]),num(in[2]));
                return "BMR: "+fmt2(b)+" kcal/day"
                    +"\nLight activity: "+fmt2(b*1.375)+" kcal/day"
                    +"\nModerate activity: "+fmt2(b*1.55)+" kcal/day";}
            case "age":{int y=(int)num(in[0]),mo=(int)num(in[1]),d=(int)num(in[2]);
                Calendar birth=Calendar.getInstance();birth.setLenient(false);
                birth.set(y,mo-1,d);
                Calendar now=Calendar.getInstance();
                if(birth.after(now))throw new CalcEngine.CalcException("Birth date is in the future");
                int years=now.get(Calendar.YEAR)-y;
                int months=now.get(Calendar.MONTH)-(mo-1);
                int days=now.get(Calendar.DAY_OF_MONTH)-d;
                if(days<0){months--;Calendar prev=(Calendar)now.clone();
                    prev.add(Calendar.MONTH,-1);
                    days+=prev.getActualMaximum(Calendar.DAY_OF_MONTH);}
                if(months<0){years--;months+=12;}
                long totalDays=(now.getTimeInMillis()-birth.getTimeInMillis())/86400000L;
                return "Age: "+years+" years, "+months+" months, "+days+" days"
                    +"\nTotal days: "+totalDays;}
            case "percent":{double p=num(in[0]),of=num(in[1]);
                return fmt2(p)+"% of "+fmt2(of)+" = "+fmt2(CalcEngine.percentageOf(p,of))
                    +"\n"+fmt2(of)+" + "+fmt2(p)+"% = "+fmt2(of+CalcEngine.percentageOf(p,of))
                    +"\n"+fmt2(of)+" − "+fmt2(p)+"% = "+fmt2(of-CalcEngine.percentageOf(p,of));}
            case "average":{String s=in[0].getText().toString().trim();
                if(s.isEmpty())throw new CalcEngine.CalcException("Please write numbers");
                String[] parts=s.split("[,\\s]+");double sum=0,mn=Double.MAX_VALUE,mx=-Double.MAX_VALUE;
                for(String part:parts){double v=Double.parseDouble(part);sum+=v;mn=Math.min(mn,v);mx=Math.max(mx,v);}
                return "Count: "+parts.length+"\nSum: "+fmt2(sum)
                    +"\nAverage: "+fmt2(sum/parts.length)
                    +"\nSmallest: "+fmt2(mn)+"\nLargest: "+fmt2(mx);}
            case "ratio":{long a=Math.round(num(in[0])),b=Math.round(num(in[1]));
                long[] f=CalcEngine.simplifyFraction(a,b);
                return a+" : "+b+"  =  "+f[0]+" : "+f[1];}
            case "gcdlcm":{long a=Math.round(num(in[0])),b=Math.round(num(in[1]));
                return "GCD: "+CalcEngine.gcd(a,b)+"\nLCM: "+CalcEngine.lcm(a,b);}
            case "prime":{long n=Math.round(num(in[0]));
                return n+(CalcEngine.isPrime(n)?" is a prime number ✅":" is not a prime number");}
            case "fraction":{long a=Math.round(num(in[0])),b=Math.round(num(in[1]));
                long[] f=CalcEngine.simplifyFraction(a,b);
                return a+"/"+b+" = "+f[0]+"/"+f[1]+"\nDecimal: "+fmt2((double)a/b);}
            case "power":{double base=num(in[0]),p=num(in[1]);
                String sq=base<0?"√ of negative is not real":"√"+fmt2(base)+" = "+fmt2(Math.sqrt(base));
                return fmt2(base)+" ^ "+fmt2(p)+" = "+fmt2(Math.pow(base,p))+"\n"+sq;}
            case "factorial":{double n=num(in[0]);
                return fmt2(n)+"! = "+CalcEngine.format(CalcEngine.factorial(java.math.BigDecimal.valueOf(n)));}
            default:
                if(t.id.startsWith("conv")){
                    int cat=Integer.parseInt(t.id.substring(4));
                    double v=num(in[0]);
                    double out=CalcEngine.convertUnit(cat,v,selA,selB);
                    return fmt2(v)+" "+CalcEngine.UNITS[cat][selA]+" = "
                        +CalcEngine.format(java.math.BigDecimal.valueOf(out))
                        +" "+CalcEngine.UNITS[cat][selB];
                }
                throw new CalcEngine.CalcException("Unknown tool");
        }
    }

    // ---------- history ----------
    List<String> historyList(){
        String h=sp.getString("history","");
        List<String> o=new ArrayList<>();
        if(!h.isEmpty())o.addAll(Arrays.asList(h.split("\n")));
        return o;
    }
    void addHistory(String entry){
        List<String> h=historyList();h.add(0,entry);
        while(h.size()>200)h.remove(h.size()-1);
        sp.edit().putString("history",String.join("\n",h)).apply();
    }
    void renderHistory(){
        content.addView(tv("🕘 History",20,th.text,true,Gravity.LEFT));
        List<String> h=historyList();
        if(h.isEmpty()){
            content.addView(tv("No calculation yet.\nYour results will appear here.",14,th.muted,false,Gravity.CENTER));
            return;
        }
        Button clear=btn("🗑 Clear all history",th.card,th.accent,13);
        clear.setOnClickListener(v->new AlertDialog.Builder(this)
            .setTitle("Clear history?").setMessage("All saved calculations will be deleted.")
            .setPositiveButton("Yes, clear",(d,w)->{sp.edit().remove("history").apply();render();})
            .setNegativeButton("No",null).show());
        content.addView(clear,lp(-1,dp(46)));
        for(int i=0;i<h.size();i++){
            final int idx=i;final String entry=h.get(i);
            LinearLayout r=row();r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(bg(th.card,12,th.line));r.setPadding(dp(12),dp(8),dp(8),dp(8));
            r.addView(tv(entry,13,th.text,false,Gravity.LEFT),lpw(1));
            Button cp=btn("📋",th.card2,th.text,15);
            cp.setOnClickListener(v->copy(entry));
            r.addView(cp,lp(dp(44),dp(42)));
            Button del=btn("🗑",th.card2,th.accent,15);
            del.setOnClickListener(v->{
                List<String> cur=historyList();
                if(idx<cur.size())cur.remove(idx);
                sp.edit().putString("history",String.join("\n",cur)).apply();render();
            });
            r.addView(del,lp(dp(44),dp(42)));
            r.setOnClickListener(v->{
                int eq=entry.lastIndexOf(" = ");
                if(eq>0){expr=entry.substring(eq+3).trim();page="home";buildMain();}
                else copy(entry);
            });
            LinearLayout.LayoutParams p=lp(-1,-2);p.setMargins(0,dp(4),0,dp(4));
            content.addView(r,p);
        }
    }

    // ---------- settings / menu / developer ----------
    void renderSettings(){
        content.addView(tv("⚙️ Settings",20,th.text,true,Gravity.LEFT));
        content.addView(tv("Appearance",14,th.accent,true,Gravity.LEFT));
        LinearLayout themes=row();
        String[][] tm={{"dark","Dark"},{"mid","Mid"},{"light","Light"},{"system","System"}};
        for(String[] m:tm){
            boolean sel=themeMode.equals(m[0]);
            Button b=btn(m[1],sel?th.accent:th.card,sel?th.accentText:th.text,13);
            b.setOnClickListener(v->{
                themeMode=m[0];sp.edit().putString("theme",themeMode).apply();
                th=makeTheme(themeMode);buildMain();
            });
            LinearLayout.LayoutParams p=lpw(1);p.height=dp(46);p.setMargins(dp(2),dp(2),dp(2),dp(2));
            themes.addView(b,p);
        }
        content.addView(themes);
        content.addView(tv("Angle unit",14,th.accent,true,Gravity.LEFT));
        LinearLayout ang=row();
        Button bd=btn("DEG (degrees)",deg?th.accent:th.card,deg?th.accentText:th.text,13);
        Button br=btn("RAD (radians)",!deg?th.accent:th.card,!deg?th.accentText:th.text,13);
        bd.setOnClickListener(v->{deg=true;render();});
        br.setOnClickListener(v->{deg=false;render();});
        ang.addView(bd,lpw(1));ang.addView(br,lpw(1));content.addView(ang);

        boolean auto=sp.getBoolean("auto_update",true);
        Button autoB=btn((auto?"✅":"⬜")+"  Check update automatically",
            th.card,th.text,14);
        autoB.setOnClickListener(v->{
            sp.edit().putBoolean("auto_update",!auto).apply();render();});
        content.addView(autoB,lp(-1,dp(50)));
        Button upd=btn("🔄 Check for update now",th.card,th.text,14);
        upd.setOnClickListener(v->checkUpdate(true));
        content.addView(upd,lp(-1,dp(50)));
        Button feats=btn("🌟 সব Feature",th.card,th.text,14);
        feats.setOnClickListener(v->showFeatures());
        content.addView(feats,lp(-1,dp(50)));
        Button dev=btn("👨‍💻 Developer Info",th.card,th.text,14);
        dev.setOnClickListener(v->showDeveloper());
        content.addView(dev,lp(-1,dp(50)));
        Button privacy=btn("🔒 Privacy",th.card,th.text,14);
        privacy.setOnClickListener(v->new AlertDialog.Builder(this)
            .setTitle("Privacy")
            .setMessage("My Calculator Pro works offline. Your calculations, history and favourites stay on your phone only. Internet is used only to check for app updates on GitHub. No personal data is collected or sent anywhere.")
            .setPositiveButton("OK",null).show());
        content.addView(privacy,lp(-1,dp(50)));
        content.addView(tv("My Calculator Pro • Version 1.0",12,th.muted,false,Gravity.CENTER));
    }
    void showFeatures(){
        StringBuilder sb=new StringBuilder();
        sb.append("🧮 Basic + Scientific calculator (DEG/RAD, INV, ANS)\n");
        for(String c:CATS){
            sb.append("\n").append(c).append(":\n");
            for(Tool t:tools())if(t.cat.equals(c))sb.append("• ").append(t.icon).append(" ").append(t.name).append("\n");
        }
        sb.append("\n⭐ Favourite • 🕘 Recent • Search\n🕘 History with copy/delete\n🎨 Dark / Mid / Light / System\n🔄 In-app update");
        new AlertDialog.Builder(this).setTitle("🌟 সব Feature")
            .setMessage(sb.toString()).setPositiveButton("OK",null).show();
    }
    void showMenu(){
        List<String> names=new ArrayList<>();
        names.add("🧮 Calculator (Home)");
        names.add("🔬 Scientific Calculator");
        for(Tool t:tools())names.add(t.icon+" "+t.name+"  ("+t.cat+")");
        names.add("🕘 History");names.add("🌟 সব Feature");
        names.add("⚙️ Settings");names.add("👨‍💻 Developer Info");
        new AlertDialog.Builder(this).setTitle("☰ Menu — সব Feature")
            .setItems(names.toArray(new String[0]),(d,w)->{
                if(w==0){sci=false;showPage("home");}
                else if(w==1){sci=true;showPage("home");}
                else if(w<2+tools().size())openTool(tools().get(w-2));
                else if(w==2+tools().size())showPage("history");
                else if(w==3+tools().size())showFeatures();
                else if(w==4+tools().size())showPage("settings");
                else showDeveloper();
            }).show();
    }
    void showDeveloper(){
        ScrollView sv=new ScrollView(this);
        LinearLayout l=col();l.setPadding(dp(18),dp(14),dp(18),dp(14));
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView iv=new ImageView(this);
        try{iv.setImageResource(R.drawable.dev_photo);}catch(Exception ignored){}
        l.addView(iv,lp(dp(96),dp(96)));
        l.addView(tv("DESIGNED & DEVELOPED BY",11,th.muted,true,Gravity.CENTER));
        l.addView(tv("Md. Mashrafe Fardoush",19,th.text,true,Gravity.CENTER));
        l.addView(tv("My Calculator Pro • Version 1.0\nPlatform: Android\n© 2026",12,th.muted,false,Gravity.CENTER));
        l.addView(tv("আমার অন্য Appগুলো",15,th.accent,true,Gravity.LEFT));
        String[][] apps={
            {"1","My Strength Builder","You are stronger than the urge.","https://github.com/Mashrafe0274/my-strength-builder-updates/releases/latest","Open Now"},
            {"2","My Step Counter","Walk daily, stay healthy.","https://github.com/Mashrafe0274/MyStepCounter/releases/latest/download/MyStepCounter.apk","Open Now"},
            {"3","My Expense","Track easily, spend wisely.","https://github.com/Mashrafe0274/MyExpense/releases/latest/download/MyExpense.apk","Open Now"},
            {"4","My Social Tracker","All your social followers in one place.","https://github.com/Mashrafe0274/MySocialTracker/releases/latest/download/MySocialTracker.apk","Open Now"},
            {"5","My Gaming App","Play, win, level up.","https://github.com/Mashrafe0274/MyGamingApp/releases/latest/download/MyGamingApp.apk","Play Now"},
            {"6","My GK Master","Grow knowledge, be a Master.","https://github.com/Mashrafe0274/MyGKMaster/releases/latest/download/MyGKMaster.apk","Open Now"},
        };
        for(String[] a:apps){
            LinearLayout r=row();r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(bg(th.card,14,th.line));r.setPadding(dp(10),dp(8),dp(10),dp(8));
            r.addView(tv(a[0],15,th.accent,true,Gravity.CENTER),lp(dp(30),dp(40)));
            LinearLayout mid=col();
            mid.addView(tv(a[1],14,th.text,true,Gravity.LEFT));
            mid.addView(tv(a[2],11,th.muted,false,Gravity.LEFT));
            r.addView(mid,lpw(1));
            Button open=btn(a[4],a[4].equals("Play Now")?th.accent:th.eq,
                a[4].equals("Play Now")?th.accentText:th.eqText,12);
            final String url=a[3];
            open.setOnClickListener(v->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))));
            r.addView(open,lp(dp(84),dp(42)));
            LinearLayout.LayoutParams p=lp(-1,-2);p.setMargins(0,dp(4),0,dp(4));
            l.addView(r,p);
        }
        sv.addView(l);
        new AlertDialog.Builder(this).setView(sv)
            .setPositiveButton("Close",null).show();
    }

    // ---------- update ----------
    void checkUpdate(boolean manual){
        UpdateChecker.check(this,(status,msg,version,changelog,url)->{
            if(status.equals("update")){
                new AlertDialog.Builder(this)
                    .setTitle("Update available: Version "+version)
                    .setMessage("What Is New In This Version\n\n"+changelog)
                    .setPositiveButton("Update",(d,w)->UpdateChecker.downloadAndInstall(this,url,
                        m->toast(m)))
                    .setNegativeButton("Cancel",null).show();
            }else if(manual){
                toast(msg);
            }
        });
    }
    @Override public void onBackPressed(){
        if(page.startsWith("tool:"))showPage("tools");
        else if(!page.equals("home"))showPage("home");
        else super.onBackPressed();
    }
}
