package io.newman.atlas;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;

public class Desktop extends Activity {
 final int BG=0xff101925, PANEL=0xff202e40, FG=0xffedf5ff, ACC=0xff76c6ed;
 LinearLayout root, dock, grid, body; EditText search; TextView status;
 final ArrayList<ResolveInfo> apps=new ArrayList<>();
 final LinkedHashSet<String> pins=new LinkedHashSet<>(), recent=new LinkedHashSet<>();
 android.content.SharedPreferences prefs; final Handler h=new Handler(Looper.getMainLooper());
 boolean drawer=true; int columns=5;
 int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 GradientDrawable shape(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(FG);t.setTextSize(size);t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(8),dp(6),dp(8),dp(6));return t;}
 TextView button(String s,Runnable action){TextView t=label(s,14);t.setBackground(shape(PANEL,10));t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
 void add(LinearLayout l,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(dp(3),dp(3),dp(3),dp(3));l.addView(v,p);}
 String key(ResolveInfo a){return a.activityInfo.packageName+"/"+a.activityInfo.name;}
 String name(ResolveInfo a){return a.loadLabel(getPackageManager()).toString();}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("desktop",0);pins.addAll(Arrays.asList(prefs.getString("pins","").split("\n")));pins.remove("");recent.addAll(Arrays.asList(prefs.getString("recent","").split("\n")));recent.remove("");setRequestedOrientation(prefs.getBoolean("landscape",true)?6:-1);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);build();}
 @Override protected void onResume(){super.onResume();if(grid!=null){load();render();dock();}h.removeCallbacks(tick);h.post(tick);}
 @Override protected void onPause(){h.removeCallbacks(tick);super.onPause();}
 final Runnable tick=new Runnable(){public void run(){if(status!=null){BatteryManager b=(BatteryManager)getSystemService(BATTERY_SERVICE);status.setText(new java.text.SimpleDateFormat("EEE  HH:mm",Locale.getDefault()).format(new Date())+"   "+b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)+"%");}h.postDelayed(this,30000);}};
 void load(){apps.clear();Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);for(ResolveInfo a:getPackageManager().queryIntentActivities(i,0))if(!a.activityInfo.packageName.equals(getPackageName()))apps.add(a);apps.sort((a,b)->name(a).compareToIgnoreCase(name(b)));}
 void save(){prefs.edit().putString("pins",android.text.TextUtils.join("\n",pins)).putString("recent",android.text.TextUtils.join("\n",recent)).apply();}
 void launch(ResolveInfo a){try{Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(new ComponentName(a.activityInfo.packageName,a.activityInfo.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);recent.remove(key(a));recent.add(key(a));while(recent.size()>8)recent.remove(recent.iterator().next());save();}catch(Exception e){toast("Unable to open app");}}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void system(String action){try{startActivity(new Intent(action));}catch(Exception e){toast("Not supported on this device");}}
 void build(){root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(8),dp(12),dp(8));root.setBackgroundColor(BG);setContentView(root);
 LinearLayout top=row();TextView title=label("ATLAS  /  DESKTOP",18);title.setTextColor(ACC);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));status=label("",13);add(top,status);root.addView(top);
 search=new EditText(this);search.setSingleLine(true);search.setTextColor(FG);search.setHintTextColor(0xffa5b6c9);search.setHint("Search installed apps");search.setTextSize(16);search.setPadding(dp(12),dp(5),dp(12),dp(5));search.setBackground(shape(PANEL,12));root.addView(search,new LinearLayout.LayoutParams(-1,dp(44)));
 body=new LinearLayout(this);body.setOrientation(1);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
 ScrollView sc=new ScrollView(this);grid=new LinearLayout(this);grid.setOrientation(1);sc.addView(grid);body.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
 dock=row();dock.setBackground(shape(PANEL,12));root.addView(dock);
 search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){drawer=true;render();}public void afterTextChanged(Editable e){}});
 root.setFocusableInTouchMode(true);root.requestFocus();load();render();dock(); }
 void render(){grid.removeAllViews();columns=Math.max(2,getResources().getConfiguration().screenWidthDp/112);String q=search.getText().toString().toLowerCase(Locale.ROOT);LinearLayout line=null;int n=0;
 for(ResolveInfo a:apps){if(!drawer&&!pins.contains(key(a))&&!recent.contains(key(a)))continue;if(!name(a).toLowerCase(Locale.ROOT).contains(q)&&!a.activityInfo.packageName.toLowerCase(Locale.ROOT).contains(q))continue;
 if(n++%columns==0){line=row();grid.addView(line,new LinearLayout.LayoutParams(-1,-2));}LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setGravity(Gravity.CENTER);tile.setPadding(dp(3),dp(6),dp(3),dp(6));tile.setFocusable(true);ImageView icon=new ImageView(this);icon.setImageDrawable(a.loadIcon(getPackageManager()));tile.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));TextView t=label(name(a),12);t.setGravity(Gravity.CENTER);t.setMaxLines(2);tile.addView(t,new LinearLayout.LayoutParams(-1,-2));tile.setOnClickListener(v->launch(a));tile.setOnLongClickListener(v->{menu(a);return true;});line.addView(tile,new LinearLayout.LayoutParams(0,dp(88),1));}
 if(n==0)grid.addView(label("No apps found. Select Apps to browse.",16));else if(n%columns!=0)for(int j=n%columns;j<columns;j++)line.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));}
 void menu(ResolveInfo a){new AlertDialog.Builder(this).setTitle(name(a)).setItems(new String[]{pins.contains(key(a))?"Unpin":"Pin to taskbar","App info","Open"},(d,w)->{if(w==0){if(!pins.remove(key(a)))pins.add(key(a));save();render();dock();}else if(w==1){try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+a.activityInfo.packageName)));}catch(Exception e){toast("Unavailable");}}else launch(a);}).show();}
 void dock(){dock.removeAllViews();add(dock,button("Apps",()->{drawer=true;search.setText("");render();}));add(dock,button("Home",()->{search.setText("");drawer=false;render();}));HorizontalScrollView sc=new HorizontalScrollView(this);sc.setHorizontalScrollBarEnabled(false);LinearLayout strip=row();for(String k:pins)for(ResolveInfo a:apps)if(key(a).equals(k)){ImageView i=new ImageView(this);i.setImageDrawable(a.loadIcon(getPackageManager()));i.setContentDescription(name(a));i.setFocusable(true);i.setOnClickListener(v->launch(a));i.setOnLongClickListener(v->{menu(a);return true;});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(38),dp(38));p.setMargins(dp(5),0,dp(5),0);strip.addView(i,p);}sc.addView(strip);dock.addView(sc,new LinearLayout.LayoutParams(0,dp(45),1));add(dock,button("Files",()->{try{startActivity(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE));}catch(Exception e){toast("No file picker");}}));add(dock,button("Settings",this::options));}
 void options(){new AlertDialog.Builder(this).setTitle("Desktop settings").setItems(new String[]{"Toggle landscape lock","Android settings","Wi-Fi","Bluetooth","Default home app","Refresh apps","Clear recent shortcuts"},(d,w)->{switch(w){case 0:boolean v=!prefs.getBoolean("landscape",true);prefs.edit().putBoolean("landscape",v).apply();setRequestedOrientation(v?6:-1);break;case 1:system(Settings.ACTION_SETTINGS);break;case 2:system(Settings.ACTION_WIFI_SETTINGS);break;case 3:system(Settings.ACTION_BLUETOOTH_SETTINGS);break;case 4:system(Settings.ACTION_HOME_SETTINGS);break;case 5:load();render();dock();break;case 6:recent.clear();save();render();break;}}).show();}
 @Override public boolean onKeyDown(int k,KeyEvent e){if(e.isCtrlPressed()&&k==KeyEvent.KEYCODE_F){search.requestFocus();return true;}if(k==KeyEvent.KEYCODE_ESCAPE){search.setText("");root.requestFocus();return true;}return super.onKeyDown(k,e);}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);render();}
}
