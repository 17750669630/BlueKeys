package io.bluekeys;
import android.app.*;
import android.bluetooth.*;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import java.util.*;

public class MainActivity extends Activity {
 BluetoothAdapter bt;
 BluetoothHidDevice hid;
 BluetoothDevice host;
 boolean ready,pending,mac;
 int mods;
 TextView status;
 LinearLayout panel;
 Button shift,ctrl,alt,win,mode;
 Handler handler=new Handler(Looper.getMainLooper());
 static final byte[] DESC={5,1,9,6,(byte)161,1,(byte)133,1,5,7,25,(byte)224,41,(byte)231,21,0,37,1,117,1,(byte)149,8,(byte)129,2,(byte)149,1,117,8,(byte)129,1,(byte)149,5,117,1,5,8,25,1,41,5,(byte)145,2,(byte)149,1,117,3,(byte)145,1,(byte)149,6,117,8,21,0,37,101,5,7,25,0,41,101,(byte)129,0,(byte)192,5,1,9,2,(byte)161,1,(byte)133,2,9,1,(byte)161,0,5,9,25,1,41,3,21,0,37,1,(byte)149,3,117,1,(byte)129,2,(byte)149,1,117,5,(byte)129,1,5,1,9,48,9,49,9,56,21,(byte)129,37,127,117,8,(byte)149,3,(byte)129,6,(byte)192,(byte)192,5,12,9,1,(byte)161,1,(byte)133,3,21,0,37,1,117,1,(byte)149,4,9,(byte)226,9,(byte)234,9,(byte)233,9,(byte)205,(byte)129,2,(byte)149,4,(byte)129,1,(byte)192};
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 LinearLayout row(){
 LinearLayout r=new LinearLayout(this);panel.addView(r,new LinearLayout.LayoutParams(-1,0,1));return r;
 }
 Button key(LinearLayout r,String s,float w,Runnable action){
 Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setPadding(0,0,0,0);b.setTextSize(15);
 boolean pair=s.length()==2&&!Character.isLetter(s.charAt(0));
 b.setIncludeFontPadding(false);b.setAutoSizeTextTypeUniformWithConfiguration(8,pair?13:s.length()==1?18:13,1,2);
 b.setSoundEffectsEnabled(false);b.setSingleLine(!pair);if(pair){b.setMaxLines(2);b.setText(s.substring(1)+"\n"+s.substring(0,1));}paint(b,false);b.setOnClickListener(v->{clickSound();action.run();});
 LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,w);int gap=dp(prefs.getInt("gap",5));p.setMargins(gap/2,gap/2,gap-gap/2,gap-gap/2);r.addView(b,p);return b;
 }
 void paint(Button b,boolean on){
 GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,on?new int[]{0xff62e3cd,0xff38bea9}:new int[]{0xff303135,0xff232428});
 boolean light=prefs.getBoolean("light",false)&&!on;if(light)g.setColors(new int[]{0xffffffff,0xffe6e9ed});g.setCornerRadius(dp(prefs.getInt("radius",7)));g.setStroke(1,on?0xff94ffeb:0xff494a4f);
 b.setStateListAnimator(null);b.setElevation(dp(2));
 b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x55ffffff),g,null));
 b.setTextColor(light?0xff15191d:on?0xff072723:0xfff5f5f7);
 }
 void shortcuts(LinearLayout r,float w){
 key(r,"复制",w,()->send(6,mac?8:1));key(r,"粘贴",w,()->send(25,mac?8:1));
 }
 void arrows(LinearLayout r){
 for(int i=0;i<3;i++){
 LinearLayout col=new LinearLayout(this);col.setOrientation(1);r.addView(col,new LinearLayout.LayoutParams(0,-1,1));
 for(int j=0;j<2;j++){
 LinearLayout cell=new LinearLayout(this);col.addView(cell,new LinearLayout.LayoutParams(-1,0,1));
 if(j==0&&i!=1)continue;
 special(cell,j==0?"↑":new String[]{"←","↓","→"}[i],1,j==0?82:80+(i==2?-1:i));
 }
 }
 }
 void toggle(int bit){
 mods^=bit;labels();paint(ctrl,((mods|held)&1)!=0);paint(shift2,((mods|held)&2)!=0);paint(shift,((mods|held)&2)!=0);paint(alt,((mods|held)&4)!=0);paint(win,((mods|held)&8)!=0);
 }
 void chars(String s,int first){
 LinearLayout r=row();for(int i=0;i<s.length();i++){int code=first+i;key(r,s.substring(i,i+1),1,()->send(code,0));}
 }
 void keys(String labels,int... codes){
 LinearLayout r=row();int i=0;for(String s:labels.split(" ")){int c=codes[i++];Button k=key(r,s,1,()->send(c,0));if(c==41)escape=k;}
 }
 boolean sound;
 void clickSound(){if(prefs.getBoolean("buzz",true))panel.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
 if(sound)getSystemService(android.media.AudioManager.class).playSoundEffect(android.media.AudioManager.FX_KEYPRESS_STANDARD,0.38f);
 }
 final String[] systems={"Mac","Windows","Android"};
 int systemId;
 TextView gestureZone;
 VoicePad voice;
 Button escape;
 boolean isAndroid(){return systemId==2;}
 int savedSystem(String address){
 String key="system:"+address;
 if(prefs.contains(key))return prefs.getInt(key,0);
 if(!address.isEmpty()&&!prefs.contains("mac"+address))return savedSystem("");
 return prefs.getBoolean("mac"+address,prefs.getBoolean("mac",true))?0:1;
 }
 void selectSystem(){
 String address=host==null?"":host.getAddress();
 new AlertDialog.Builder(this).setTitle(host==null?"新设备默认模式":name(host))
 .setSingleChoiceItems(systems,systemId,(dialog,i)->{
 dialog.dismiss();
 if(!address.equals(host==null?"":host.getAddress())){toast("设备已变化，请重新选择");return;}
 resetKeys();systemId=i;prefs.edit().putInt("system:"+address,i).apply();platform();
 }).show();
 }
 void platform(){
 mac=systemId==0;
 win.setText(mac?"⌘ command":isAndroid()?"主页":"Win");alt.setText(mac?"option":"Alt");toggle(mods);
 if(voice!=null)voice.linkChanged();
 if(mode!=null)mode.setText(systems[systemId]+" ⇄");
 if(escape!=null)escape.setText(isAndroid()?"返回":"esc");
 if(gestureZone!=null)gestureZone.setText(isAndroid()?"↑  最近任务\n←   切换应用   →\n↓  通知中心":"↑  窗口总览\n←   切换应用   →\n↓  显示桌面");
 }
 ScrollView wrap(View v){ScrollView s=new ScrollView(this);s.addView(v);return s;}
 void settings(){
 resetKeys();
 LinearLayout old=panel;
 LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(14),dp(10),dp(14),dp(12));box.setBackgroundColor(0xff101114);panel=box;
 AlertDialog dialog=new AlertDialog.Builder(this).setView(wrap(box)).create();
 if(status.getParent()!=null)((ViewGroup)status.getParent()).removeView(status);
 status.setGravity(17);status.setTextSize(16);box.addView(status,-1,dp(42));
 LinearLayout r=new LinearLayout(this);box.addView(r,-1,dp(54));
 key(r,"配对",1,()->{dialog.dismiss();if(check())startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,180));});
 key(r,"连接",1,()->{dialog.dismiss();choose();});
 key(r,"断开",1,()->{if(hid!=null){resetKeys();action("disconnect",null);}});
 r=new LinearLayout(this);box.addView(r,-1,dp(54));
 mode=key(r,systems[systemId]+" ⇄",1.3f,this::selectSystem);
 Button audio=key(r,sound?"按键音 开":"按键音 关",1.3f,()->{});
 audio.setOnClickListener(v->{sound=!sound;audio.setText(sound?"按键音 开":"按键音 关");getPreferences(0).edit().putBoolean("sound",sound).apply();clickSound();});
 paint(key(r,"完成",1,dialog::dismiss),true);
 r=new LinearLayout(this);box.addView(r,-1,dp(48));key(r,"外观与操作",1,()->{dialog.dismiss();customize();});
 key(r,"语音输入",1,()->{dialog.dismiss();voice.bridge.options();});
 r=new LinearLayout(this);box.addView(r,-1,dp(48));for(int i=0;i<4;i++){int bit=1<<i;key(r,new String[]{"静音","音量 −","音量 +","播放 暂停"}[i],1,()->media(bit));}
 panel=old;dialog.show();dialog.getWindow().setLayout(Math.min(dp(446),getResources().getDisplayMetrics().widthPixels-dp(40)),-2);
 }
 boolean cycling,typing;
 Runnable endCycle=()->{cycling=false;report(0,0);};
 Runnable tabUp=()->{if(cycling)report(mac?8:4,0);};
 boolean report(int mask,int key){
 return ready&&host!=null&&hid!=null&&hid.sendReport(host,boot?0:1,new byte[]{(byte)mask,0,(byte)key,0,0,0,0,0});
 }
 void cycle(boolean reverse){
 int mask=mac?8:4;
 if(!cycling){resetKeys();cycling=true;report(mask,0);}
 handler.removeCallbacks(tabUp);handler.removeCallbacks(endCycle);
 if(!report(mask|(reverse?2:0),43)){resetKeys();toast("切换失败，请重连");return;}
 handler.postDelayed(tabUp,48);handler.postDelayed(endCycle,720);
 }
 String buffer="";
 VoiceOutput manual;
 boolean autoEnter(){return prefs.getBoolean("voice.submit",true);}
 Button transmit;
 EditText field;
 TextView note;
 void smart(){
 MacVoice bridge=voice.bridge;
 if(!bridge.direct()&&(!mac||host==null||!ready)){toast("请连接 Mac 蓝牙或绑定 ADBLink");return;}
 final BluetoothDevice initialHost=host;
 final BluetoothHidDevice initialHid=hid;
 resetKeys();
 LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(14),dp(4),dp(14),dp(4));
 LinearLayout top=new LinearLayout(this);top.setGravity(16);box.addView(top,-1,dp(43));
 CheckBox confirm=new CheckBox(this);confirm.setText("Mac 已切换到 Unicode Hex Input");confirm.setTextSize(13);top.addView(confirm,new LinearLayout.LayoutParams(0,-1,1));
 TextView route=new TextView(this);route.setText("ADBLink 直输 · 无需切换输入法");route.setTextSize(15);
 top.addView(route,new LinearLayout.LayoutParams(0,-1,1));
 Runnable showRoute=()->{
    boolean direct=bridge.direct();
    route.setVisibility(direct?View.VISIBLE:View.GONE);
    confirm.setVisibility(direct?View.GONE:View.VISIBLE);
    if(direct)confirm.setChecked(false);
 };
 showRoute.run();
 Button test=new Button(this);test.setText("示例");top.addView(test);
 Button exit=new Button(this);exit.setText("返回键盘");top.addView(exit);
 LinearLayout line=new LinearLayout(this);box.addView(line,-1,dp(52));
 field=new EditText(this);field.setSingleLine(true);field.setHint("用手机输入法选词，确认后发送");field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
 field.setTextSize(17);line.addView(field,new LinearLayout.LayoutParams(0,-1,1));
 transmit=new Button(this);transmit.setText("发送");line.addView(transmit);
 note=new TextView(this);note.setText(autoEnter()?"发完自动回车 · 请先点选 Mac 输入框 · 最多 120 字符":"只输入文字 · 请先点选 Mac 输入框 · 最多 120 字符");note.setTextSize(12);box.addView(note);
 AlertDialog dialog=new AlertDialog.Builder(this).setView(wrap(box)).create();
 manual=new VoiceOutput(new VoiceOutput.Port(){
    public boolean sameTarget(){
        return initialHost!=null&&Objects.equals(host,initialHost)&&ready&&mac&&initialHid!=null&&hid==initialHid;
    }
    public boolean send(int mask,int key){return report(mask,key);}
    public void later(Runnable r,int ms){handler.postDelayed(r,ms);}
    public void remove(Runnable r){handler.removeCallbacks(r);}
    public void status(String msg,boolean active){
        if(!dialog.isShowing()||field==null)return;
        note.setText(active?"正在蓝牙转码 · 点停止可中断":msg);
        if(!active){
            typing=false;transmit.setText("发送");field.setEnabled(true);
            if(msg.startsWith("文字"))field.setText("");
            field.requestFocus();
        }
    }
 });
 dialog.setOnDismissListener(d->{resetKeys();manual=null;buffer="";field=null;});
 exit.setOnClickListener(v->dialog.dismiss());
 test.setOnClickListener(v->{if(!typing&&field.length()==0)field.setText("你好 Mac 2026");});
 transmit.setOnClickListener(v->{
 if(typing){resetKeys();return;}
 if(!Objects.equals(host,initialHost)){note.setText("蓝牙设备已变化，请重新打开智能输入");return;}
 if(bridge.direct()!=(route.getVisibility()==View.VISIBLE)){
    showRoute.run();note.setText("输入方式已变化，请核对后发送");return;
 }
 buffer=field.getText().toString();
 if(buffer.trim().isEmpty()||buffer.length()>120){note.setText("请输入 1 至 120 个字符");return;}
 if(bridge.direct()){
    typing=true;field.setEnabled(false);transmit.setText("停止");note.setText("正在通过 ADBLink 直输…");
    bridge.sendText(buffer,new MacVoice.TextCallback(){
        public boolean active(){
            return typing&&field!=null&&dialog.isShowing()&&dialog.getWindow().getDecorView().hasWindowFocus()
                &&Objects.equals(initialHost,host)&&!isFinishing()&&!isDestroyed();
        }
        public void done(String message,boolean sent,boolean disconnected){
            if(!dialog.isShowing()||field==null)return;
            typing=false;field.setEnabled(true);transmit.setText("发送");showRoute.run();
            if(sent&&(message.startsWith("已输入")||message.startsWith("文字已发出")))field.setText("");
            note.setText(message+(disconnected&&host!=null?" · 可确认输入源后改用蓝牙":""));field.requestFocus();
        }
    });
    return;
 }
 if(!confirm.isChecked()){note.setText("先在 Mac 菜单栏切换到 Unicode Hex Input，再勾选确认。");return;}
 if(host==null||!ready||!mac){note.setText("请检查 Mac 连接和模式");return;}
 String issue=VoiceKeys.invalid(buffer);if(issue!=null){note.setText(issue);return;}
 resetKeys();typing=true;field.setEnabled(false);transmit.setText("停止");manual.literal(buffer,autoEnter());
 });
 dialog.show();Window w=dialog.getWindow();w.setLayout(Math.min(dp(660),getResources().getDisplayMetrics().widthPixels-dp(20)),-2);
 w.setGravity(Gravity.TOP);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
 field.requestFocus();
 }
 TextView linkLabel,batteryLabel;
 GradientDrawable signal;
 BroadcastReceiver power=new BroadcastReceiver(){
 public void onReceive(Context c,Intent i){
 int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
 int pct=level<0||scale<=0?-1:Math.round(100f*level/scale);
 batteryLabel.setText((i.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)>0?"⚡ ":"")+(pct<0?"—":pct+"%"));
 batteryLabel.setContentDescription("手机电量 "+batteryLabel.getText());
 batteryLabel.setTag(pct);batteryLabel.invalidate();
 }
 };
 void showLink(){
 if(linkLabel==null)return;
 boolean online=ready&&host!=null&&hid!=null;
 if(voice!=null)voice.linkChanged();
 signal.setColor(online?0xff32d583:0xffff5252);
 linkLabel.setText(online?"已连接":"未连接");
 }
 void addBar(){
 int tint=prefs.getBoolean("light",false)?0xff303840:0xffc7cbd3;
 LinearLayout bar=new LinearLayout(this);
 panel.addView(bar,-1,dp(26));bar.setPadding(dp(6),0,dp(6),0);
 batteryLabel=new TextView(this){
 protected void onDraw(android.graphics.Canvas c){
 super.onDraw(c);
 android.graphics.Paint p=new android.graphics.Paint(1);p.setColor(tint);p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(1));
 float y=getHeight()/2f;c.drawRoundRect(dp(1),y-dp(5),dp(21),y+dp(5),dp(2),dp(2),p);
 p.setStyle(android.graphics.Paint.Style.FILL);c.drawRect(dp(23),y-dp(2),dp(24),y+dp(2),p);
 int n=getTag()==null?0:(int)getTag();if(n>0){if(n<=15)p.setColor(0xffff5252);c.drawRoundRect(dp(3),y-dp(3),dp(3)+dp(16)*n/100f,y+dp(3),dp(1),dp(1),p);}
 }};
 batteryLabel.setPadding(dp(30),0,0,0);batteryLabel.setGravity(Gravity.CENTER_VERTICAL);
 TextClock clock=new TextClock(this);clock.setFormat24Hour("HH:mm");clock.setFormat12Hour("h:mm a");clock.setGravity(Gravity.CENTER);
 clock.setOnClickListener(v->smart());clock.setContentDescription("时间，点按打开智能输入");
 linkLabel=new TextView(this);linkLabel.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
 signal=new GradientDrawable();signal.setShape(GradientDrawable.OVAL);signal.setSize(dp(8),dp(8));
 linkLabel.setCompoundDrawablesWithIntrinsicBounds(null,null,signal,null);linkLabel.setCompoundDrawablePadding(dp(6));
 linkLabel.setOnClickListener(v->{clickSound();choose();});linkLabel.setTooltipText("选择设备");
 for(TextView t:new TextView[]{batteryLabel,clock,linkLabel}){
 t.setTextSize(13);t.setTextColor(tint);t.setSingleLine(true);t.setIncludeFontPadding(false);
 bar.addView(t,new LinearLayout.LayoutParams(0,-1,1));
 }
 showLink();
 registerReceiver(power,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
 }
 public void onCreate(Bundle state){
 super.onCreate(state);prefs=getPreferences(0);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 panel=new LinearLayout(this);panel.setOrientation(1);panel.setBackgroundColor(prefs.getBoolean("light",false)?0xffc7cbd0:0xff101114);
 panel.setOnApplyWindowInsetsListener((v,i)->{int extra=getResources().getDisplayMetrics().widthPixels*(100-prefs.getInt("size",100))/200;v.setPadding(extra+i.getSystemWindowInsetLeft()+dp(24),(prefs.getBoolean("full",true)?0:i.getSystemWindowInsetTop())+dp(1),extra+i.getSystemWindowInsetRight()+dp(24),i.getSystemWindowInsetBottom()+dp(16));return i;});
 setContentView(panel);
 panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->excludeEdges(v));
 LinearLayout r; sound=getPreferences(0).getBoolean("sound",true);systemId=savedSystem("");
 status=new TextView(this);status.setTextColor(0xff8aead8);status.setText("蓝牙键盘");
 LinearLayout root=panel;addBar();
 board=new LinearLayout(this);board.setOrientation(1);root.addView(board,new LinearLayout.LayoutParams(-1,0,6));panel=board;
 keys("esc F1 F2 F3 F4 F5 F6 F7 F8 F9 F10 F11 F12 Del",41,58,59,60,61,62,63,64,65,66,67,68,69,76);
 r=row();line(r,"`~ 1! 2@ 3# 4$ 5% 6^ 7& 8* 9( 0) -_ =+",53,30,31,32,33,34,35,36,37,38,39,45,46);special(r,"delete",2,42);
 r=row();special(r,"tab",1.5f,43);line(r,"Q W E R T Y U I O P [{ ]}",20,26,8,21,23,28,24,12,18,19,47,48);special(r,"\\|",1.5f,49);
 r=row();special(r,"caps lock",1.8f,57);line(r,"A S D F G H J K L ;: '\"",4,22,7,9,10,11,13,14,15,51,52);special(r,"return",2.2f,40);
 r=row();shift=key(r,"shift",2.25f,()->toggle(2));line(r,"Z X C V B N M ,< .> /?",29,27,6,25,5,17,16,54,55,56);shift2=key(r,"shift",2.75f,()->toggle(2));
 r=row();ctrl=key(r,"control",1.38f,()->toggle(1));alt=key(r,"option",1.38f,()->toggle(4));win=key(r,"command",1.74f,()->{if(isAndroid())send(11,8);else toggle(8);});special(r,"",5.1f,44);r.getChildAt(3).setContentDescription("空格");
 modifier(ctrl,1);modifier(alt,4);modifier(win,8);modifier(shift,2);modifier(shift2,2);platform();shortcuts(r,1.2f);arrows(r);
 pad=new LinearLayout(this);pad.setOrientation(1);root.addView(pad,new LinearLayout.LayoutParams(-1,0,6));pad.setVisibility(8);panel=pad;
 TextView surface=new TextView(this){
 protected void onDraw(android.graphics.Canvas c){
 android.graphics.Paint ink=new android.graphics.Paint(1);ink.setColor(0x364f6069);
 for(int i=dp(14);i<getWidth()-dp(8);i+=dp(18))for(int j=dp(14);j<getHeight()-dp(8);j+=dp(18))
 if(Math.abs(i-getWidth()/2)>dp(205)||Math.abs(j-getHeight()/2)>dp(40))c.drawCircle(i,j,dp(1),ink);
 super.onDraw(c);
 }};
 GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff27292e,0xff1d1f24});
 glass.setCornerRadius(dp(16));glass.setStroke(1,0xff45494f);surface.setBackground(glass);
 surface.setGravity(17);surface.setTextSize(14);surface.setTextColor(0xffadb4bf);surface.setLineSpacing(dp(7),1);
 surface.setText("单指移动  ·  轻点左击\n双指滚动  ·  捏合缩放  ·  双指轻点右击");
 surface.setOnTouchListener(this::touch);
 LinearLayout main=new LinearLayout(this);
 pad.addView(main,new LinearLayout.LayoutParams(-1,0,5));
 LinearLayout.LayoutParams area=new LinearLayout.LayoutParams(0,-1,76);
 area.setMargins(dp(3),dp(3),dp(5),dp(6));main.addView(surface,area);
 LinearLayout side=new LinearLayout(this);side.setOrientation(1);
 main.addView(side,new LinearLayout.LayoutParams(0,-1,24));
 LinearLayout clips=new LinearLayout(this);side.addView(clips,-1,dp(48));shortcuts(clips,1);
 TextView zone=gestureZone=new TextView(this);
 zone.setGravity(Gravity.CENTER);zone.setTextColor(0xffcbd3df);zone.setTextSize(14);
 zone.setAutoSizeTextTypeUniformWithConfiguration(9,14,1,2);zone.setLineSpacing(dp(5),1);zone.setText("↑  窗口总览\n←   切换应用   →\n↓  显示桌面");
 zone.setContentDescription("单指滑动切换应用");
 GradientDrawable tile=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff30343b,0xff23262d});
 tile.setCornerRadius(dp(14));tile.setStroke(dp(1),0xff424852);
 zone.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ffffff),tile,null));
 LinearLayout.LayoutParams z=new LinearLayout.LayoutParams(-1,0,1);z.setMargins(dp(3),dp(4),dp(3),dp(6));side.addView(zone,z);
 desktopZone(zone);platform();
 voice=new VoicePad(this,surface,side);
 r=row();mouseButton(r,"左键",1);mouseButton(r,"右键",2);panel=root;
 if(prefs.getBoolean("lastTouchpad",false)){board.setVisibility(View.GONE);pad.setVisibility(View.VISIBLE);}
 bt=getSystemService(BluetoothManager.class).getAdapter();check();
 }
 LinearLayout board,pad;
 int edge;
 float startX,startY;
 boolean cancelled;
 void excludeEdges(View v){
 if(Build.VERSION.SDK_INT<29)return;
 int w=v.getWidth(),h=v.getHeight(),top=Math.max(0,(h-dp(196))/2);
 v.setSystemGestureExclusionRects(Arrays.asList(
 new android.graphics.Rect(0,top,dp(24),h-top),
 new android.graphics.Rect(w-dp(24),top,w,h-top)));
 }
 boolean multi,fourDone;
 HashMap<Integer,android.graphics.PointF> origins=new HashMap<>();
 void desktopZone(View key){
 key.setOnTouchListener(new View.OnTouchListener(){
 float x0,y0;
 boolean active;
 public boolean onTouch(View v,MotionEvent e){
 int a=e.getActionMasked();
 if(a==MotionEvent.ACTION_DOWN){
 x0=e.getX();y0=e.getY();active=true;v.setPressed(true);return true;
 }
 if(a==MotionEvent.ACTION_CANCEL||e.getPointerCount()!=1){
 active=false;v.setPressed(false);return true;
 }
 if(!active)return true;
 float dx=e.getX()-x0,dy=e.getY()-y0;
 boolean horizontal=Math.abs(dx)>Math.abs(dy);
 if(Math.abs(horizontal?dx:dy)>=dp(horizontal?25:16)){
 active=false;v.setPressed(false);clickSound();
 desktop(horizontal?(dx>0?0:3):(dy<0?1:2));
 }else if(a==MotionEvent.ACTION_UP){
 active=false;v.setPressed(false);
 
 }
 return true;
 }
 });
 }
 void desktop(int dir){
 if(host==null||hid==null||!ready){toast("请先连接设备");return;}
 if(dir==0||dir==3){cycle(dir==3);return;}
 if(isAndroid()){send(dir==1?43:17,8);return;}
 int code=(mac?new int[]{80,82,68,79}:new int[]{80,43,7,79})[dir];
 int mask=(mac?new int[]{1,1,0,1}:new int[]{9,8,8,9})[dir];
 resetKeys();
 if(mask!=0&&!hid.sendReport(host,boot?0:1,new byte[]{(byte)mask,0,0,0,0,0,0,0})){toast("连接异常，请重连");return;}
 busy=true;queue.add(new byte[]{(byte)mask,0,(byte)code,0,0,0,0,0});
 handler.postDelayed(()->{if(!queue.isEmpty()){busy=false;pump();}},35);
 if(prefs.getBoolean("buzz",true))panel.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
 toast((mac?"Mac · ":"Windows · ")+new String[]{"左侧桌面","窗口总览","显示桌面","右侧桌面"}[dir]);
 }
 boolean trackFour(MotionEvent e){
 int a=e.getActionMasked(),n=e.getPointerCount();
 if(a==0){multi=fourDone=false;origins.clear();}
 if(n>=3&&!multi){
 multi=true;edge=0;
 MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(3);super.dispatchTouchEvent(cancel);cancel.recycle();
 }
 if(!multi)return false;
 if(n>=4&&!fourDone){
 if(origins.isEmpty()){
 for(int i=0;i<n;i++)origins.put(e.getPointerId(i),new android.graphics.PointF(e.getX(i),e.getY(i)));
 }
 }
 if(!origins.isEmpty()&&!fourDone&&a!=3){
 float dx=0,dy=0;int count=0;
 for(int i=0;i<n;i++){
 android.graphics.PointF p=origins.get(e.getPointerId(i));if(p==null)continue;
 dx+=e.getX(i)-p.x;dy+=e.getY(i)-p.y;count++;
 }
 if(count>=2&&Math.max(Math.abs(dx),Math.abs(dy))>dp(22)*count){
 fourDone=true;desktop(Math.abs(dx)>Math.abs(dy)?(dx>0?0:3):(dy<0?1:2));
 }
 }
 if(a==1||a==3){multi=false;origins.clear();}
 return true;
 }
 @Override public boolean dispatchTouchEvent(MotionEvent event){
 int a=event.getActionMasked();
 if(voice!=null && voice.grab(event))return true;
 if(pad.getVisibility()==0&&trackFour(event))return true;
 if(a==MotionEvent.ACTION_DOWN){wake();
 startX=event.getX();startY=event.getY();cancelled=false;
 int w=getWindow().getDecorView().getWidth();
 edge=startX<panel.getPaddingLeft()?1:startX>w-panel.getPaddingRight()?-1:0;
 }
 if(edge==0)return super.dispatchTouchEvent(event);
 float dx=(event.getX()-startX)*edge,dy=Math.abs(event.getY()-startY);
 if(event.getPointerCount()>1||dy>dp(55)||dx< -dp(12))cancelled=true;
 if(a==MotionEvent.ACTION_CANCEL)edge=0;
 if(a==MotionEvent.ACTION_UP){
 int side=edge;edge=0;
 if(!cancelled&&dx>=dp(52)&&dx>dy*1.6f){
 panel.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
 if(side==1)settings();else swap();
 }
 }
 return true;
 }
 Button shift2;
 void line(LinearLayout r,String labels,int... codes){int i=0;for(String s:labels.split(" "))special(r,s,1,codes[i++]);}
 SharedPreferences prefs;
 String device="";
 int held,used;
 boolean locked;
 Map<Button,String> labels=new HashMap<>();
 void caps(boolean state){locked=state;toggle(0);}
 void labels(){
 boolean upper=((mods|held)&2)!=0;
 for(Map.Entry<Button,String> entry:labels.entrySet()){
 String s=entry.getValue();
 if(s.length()==1)entry.getKey().setText(upper^locked?s:s.toLowerCase(Locale.ROOT));
 else entry.getKey().setText(upper?s.substring(1):s.substring(1)+"\n"+s.substring(0,1));
 }
 }
 void modifier(Button b,int bit){
 b.setOnTouchListener((v,e)->{
 if(bit==8&&isAndroid())return false;
 int a=e.getActionMasked();
 if(a==0){clickSound();held|=bit;used&=~bit;}
 if(a==1||a==3){held&=~bit;if(a==1&&(used&bit)==0)mods^=bit;used&=~bit;}
 toggle(0);return true;
 });
 }
 void selectHost(BluetoothDevice d){
 if(device.equals(d.getAddress()))return;
 device=d.getAddress();systemId=savedSystem(device);prefs.edit().putInt("system:"+device,systemId).apply();platform();
 }
 void special(LinearLayout r,String s,float w,int c){
 Button b=key(r,s,w,()->send(c,0));
 if(c>=4&&c<=29||s.length()==2&&!Character.isLetter(s.charAt(0)))labels.put(b,s);
 if(c==42||c>=79&&c<=82||c>=4&&c<=39||c==44){
 b.setOnTouchListener(new View.OnTouchListener(){
 int mask;boolean down;
 Runnable repeat=new Runnable(){public void run(){if(down&&hasWindowFocus()&&host!=null){send(c,mask);handler.postDelayed(this,65);}}};
 public boolean onTouch(View v,MotionEvent e){
 int a=e.getActionMasked();
 if(a==0){down=true;b.setPressed(true);clickSound();mask=mods|held;send(c,0);handler.postDelayed(repeat,440);}
 if(a==1||a==3){down=false;b.setPressed(false);handler.removeCallbacks(repeat);}
 return true;
 }});
 }
 }
 void media(int bit){
 if(hid==null||host==null||boot){toast("请先连接设备");return;}
 if(!hid.sendReport(host,3,new byte[]{(byte)bit}))toast("媒体键不可用，请重新配对");
 handler.postDelayed(()->{if(hid!=null&&host!=null)hid.sendReport(host,3,new byte[1]);},55);
 }
 void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
 void full(){
 if(prefs.getBoolean("full",true))getWindow().getDecorView().setSystemUiVisibility(5894);
 else getWindow().getDecorView().setSystemUiVisibility(0);
 }
 public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(!f&&voice!=null)voice.pause();if(f&&prefs!=null){full();wake();}}
 void brightness(float n){WindowManager.LayoutParams p=getWindow().getAttributes();p.screenBrightness=n;getWindow().setAttributes(p);}
 boolean dim;
 Runnable dark=()->{if(hasWindowFocus()){brightness(0.06f);dim=true;}};
 void wake(){if(dim){brightness(-1);dim=false;}handler.removeCallbacks(dark);if(prefs.getBoolean("dim",true))handler.postDelayed(dark,90000);}
 void action(String op,String addr){startService(new Intent(this,LinkService.class).setAction(op).putExtra("address",addr));}
 void option(LinearLayout box,String title,String id,boolean def){
 Switch s=new Switch(this);s.setText(title);s.setChecked(prefs.getBoolean(id,def));box.addView(s,-1,dp(45));
 s.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean(id,on).apply());
 }
 void slider(LinearLayout box,String title,String id,int min,int max,int def){
 TextView label=new TextView(this);box.addView(label);
 SeekBar s=new SeekBar(this);s.setMin(min);s.setMax(max);s.setProgress(prefs.getInt(id,def));box.addView(s,-1,dp(42));
 label.setText(title+"    "+s.getProgress());
 s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
 public void onProgressChanged(SeekBar bar,int n,boolean user){label.setText(title+"    "+n);prefs.edit().putInt(id,n).apply();}
 public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}
 });
 }
 void customize(){
 ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(24),dp(6),dp(24),dp(8));scroll.addView(box);
 option(box,"浅色键盘","light",false);option(box,"按键震动","buzz",true);option(box,"沉浸全屏","full",true);option(box,"闲置 90 秒后调暗","dim",true);
 option(box,"反转双指滚动","reverse",false);
 if(mac&&host!=null&&!device.isEmpty()){
  option(box,"蓝牙语音转码前后按 Control + 空格","voiceSwitch:"+device,false);
  TextView info=new TextView(this);info.setTextSize(13);
  info.setText("仅对这台 Mac 生效。请先确认 Control + 空格能在当前输入法和 Unicode Hex Input 之间往返，且开始前处于常用输入法。蓝牙键盘无法检测切换结果。已在 Unicode 输入源时请关闭。");
  box.addView(info,-1,-2);
 }
 slider(box,"指针速度 %","speed",30,220,100);slider(box,"键盘占用宽度 %","size",78,100,100);slider(box,"键间距 dp","gap",2,9,5);slider(box,"圆角 dp","radius",0,18,7);
 Button notice=new Button(this);notice.setText("允许连接状态通知");box.addView(notice);notice.setOnClickListener(v->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},88);else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));});
 new AlertDialog.Builder(this).setTitle("外观与操作").setView(scroll).setPositiveButton("完成",null).setOnDismissListener(d->recreate()).show();
 }
 void swap(){boolean show=pad.getVisibility()!=0;toggle(mods);board.setVisibility(show?8:0);pad.setVisibility(show?0:8);prefs.edit().putBoolean("lastTouchpad",show).apply();}
 int buttons;
 float x,y,travel,scroll;
 boolean two;
 void mouseButton(LinearLayout r,String s,int bit){
 Button b=key(r,s,1,()->{});
 b.setOnTouchListener((v,e)->{int a=e.getActionMasked();if(a==0){clickSound();buttons|=bit;}else if(a==1||a==3)buttons&=~bit;else return true;paint(b,(buttons&bit)!=0);mouse(0,0,0);return true;});
 }
 int clamp(int i){return Math.max(-127,Math.min(127,i));}
 void mouse(int dx,int dy,int wheel){
 if(boot){status.setText("仅键盘模式，请重新配对");return;}
 if(host==null||hid==null||!ready||!hid.sendReport(host,2,new byte[]{(byte)buttons,(byte)clamp(dx),(byte)clamp(dy),(byte)clamp(wheel)}))status.setText("鼠标未连接，请重连");
 }
 long lastTap;
 boolean dragging;
 float span,originX,originY;
 int fingers,gesture;
 boolean touch(View v,MotionEvent e){
 int a=e.getActionMasked(),n=e.getPointerCount();
 float px=0,py=0;
 for(int i=0;i<n;i++){px+=e.getX(i)/n;py+=e.getY(i)/n;}
 if(a==0){
 travel=scroll=0;gesture=0;fingers=1;
 dragging=buttons==0&&lastTap>0&&e.getEventTime()-lastTap<300;
 if(dragging){buttons=1;mouse(0,0,0);}
 lastTap=0;
 }
 if(a==0||a==5){
 if(n>1&&dragging){buttons=0;mouse(0,0,0);dragging=false;}
 fingers=Math.max(fingers,n);originX=x=px;originY=y=py;
 if(n==2)span=(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1));
 }
 if(a==2&&n==fingers){
 float dx=px-x,dy=py-y;travel+=Math.abs(dx)+Math.abs(dy);
 if(n==1){float speed=prefs.getInt("speed",100)/100f;mouse(Math.round(dx*speed),Math.round(dy*speed),0);}
 if(n==2){
 float dist=(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1));
 if(gesture==0){if(Math.abs(dist-span)>dp(12))gesture=2;else if(Math.abs(py-originY)>dp(7))gesture=1;}
 if(gesture==2&&Math.abs(dist-span)>dp(22)){send(dist>span?46:45,mac?8:1);span=dist;}
 if(gesture==1){scroll+=dy/dp(12)*(prefs.getBoolean("reverse",false)?1:-1);int ticks=(int)scroll;if(ticks!=0){mouse(0,0,ticks);scroll-=ticks;}}
 }
  x=px;y=py;
 }
 if(a==1||a==3){
 if(dragging){buttons=0;mouse(0,0,0);dragging=false;}
 else if(a==1&&gesture==0&&travel<dp(10)&&e.getEventTime()-e.getDownTime()<300&&buttons==0&&fingers<=2){
 clickSound();buttons=fingers==2?2:1;mouse(0,0,0);buttons=0;mouse(0,0,0);if(fingers==1)lastTap=e.getEventTime();
 }
 }
 return true;
 }
 boolean check(){
 if(bt==null){status.setText("本机没有蓝牙");return false;}
 if(Build.VERSION.SDK_INT>=31&&(checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0||checkSelfPermission("android.permission.BLUETOOTH_ADVERTISE")!=0)){
 requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_ADVERTISE"},1);return false;}
 if(!bt.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),2);return false;}
 LinkService.screen=new java.lang.ref.WeakReference<>(this);
 if(!ready)startForegroundService(new Intent(this,LinkService.class));return ready;
 }
 public void onRequestPermissionsResult(int n,String[] p,int[] a){
 if(n==MacVoice.SCAN){voice.bridge.permission();return;}
 if(n==VoicePad.AUDIO){if(voice!=null)voice.permission(a.length>0&&a[0]==0);return;}
 if(n==88)return;if(a.length==2&&a[0]==0&&a[1]==0)check();else status.setText("请在系统设置中允许附近设备权限");}
 protected void onActivityResult(int n,int result,Intent i){if(n==2&&result==RESULT_OK)check();else if(n==2)status.setText("请开启蓝牙");else if(voice!=null)voice.bridge.result(n,result,i);}
 String name(BluetoothDevice d){return d.getName()==null?d.getAddress():d.getName();}
 void choose(){
 if(!check()){toast(status.getText().toString());return;}
 BluetoothDevice[] list=bt.getBondedDevices().toArray(new BluetoothDevice[0]);
 if(list.length==0){toast("暂无已配对设备，请先配对");settings();return;}
 Arrays.sort(list,Comparator.comparingInt(d->d.equals(host)?0:1));
 String[] names=new String[list.length];for(int i=0;i<list.length;i++)names[i]=name(list[i])+(prefs.contains("system:"+list[i].getAddress())||prefs.contains("mac"+list[i].getAddress())?"   ·   "+systems[savedSystem(list[i].getAddress())]:"")+(list[i].equals(host)?"    ✓ 已连接":"");
 new AlertDialog.Builder(this).setTitle("选择设备").setItems(names,(dialog,i)->{
 if(list[i].equals(host))return;
 resetKeys();action("switch",list[i].getAddress());status.setText("正在连接 "+names[i]);toast("正在连接 "+names[i]);
 }).show();
 }
 boolean boot;
 ArrayDeque<byte[]> queue=new ArrayDeque<>();
 boolean busy;
 void resetKeys(){
 if(voice!=null){voice.stopSending();voice.bridge.cancelText();}
 handler.removeCallbacks(tabUp);handler.removeCallbacks(endCycle);cycling=false;if(manual!=null)manual.stop();if(typing){typing=false;field.setEnabled(true);transmit.setText("发送");note.setText("已停止，请检查 Mac 已输入的内容");}
 handler.removeCallbacks(release);handler.removeCallbacks(next);
 held=used=0;queue.clear();busy=false;buttons=0;toggle(mods);
 if(host!=null&&hid!=null&&ready){
  hid.sendReport(host,boot?0:1,new byte[8]);
 if(!boot)hid.sendReport(host,2,new byte[4]);
 }
 }
 Runnable next=this::pump;
 Runnable release=()->{
 if(host!=null&&hid!=null&&ready&&!hid.sendReport(host,boot?0:1,new byte[8])){
 status.setText("释放失败，请断开重连");resetKeys();return;
 }
 busy=false;handler.postDelayed(next,10);
 };
 void pump(){
 if(busy||queue.isEmpty()||host==null||hid==null||!ready)return;
 busy=true;
 if(!hid.sendReport(host,boot?0:1,queue.remove())){toast("发送失败，请重新连接");resetKeys();return;}
 handler.postDelayed(release,24);
 }
 void send(int code,int mask){
 if(cycling)resetKeys();
 if(isAndroid()&&code==41)mask|=8;
 used|=held;int m=mods|mask|held;toggle(mods);
 if(host==null||hid==null||!ready){status.setText("请先配对并连接设备");settings();return;}
 if(queue.size()<50)queue.add(new byte[]{(byte)m,0,(byte)code,0,0,0,0,0});
 pump();
 }
 protected void onResume(){super.onResume();if(voice!=null)voice.bridge.resume();}
 protected void onPause(){if(voice!=null){voice.pause();voice.bridge.suspend();}handler.removeCallbacks(dark);resetKeys();super.onPause();}
 protected void onDestroy(){if(voice!=null)voice.close();unregisterReceiver(power);handler.removeCallbacksAndMessages(null);if(LinkService.screen.get()==this)LinkService.screen.clear();super.onDestroy();}
}
