package io.bluekeys;

import android.Manifest;
import android.graphics.Rect;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.Objects;

/** Both modes require release and final recognition before insertion. */
final class VoicePad implements OfflineVoice.Listener, VoiceOutput.Port {
    static final int AUDIO=92;
    final MacVoice bridge;
    private boolean remote;
    private final MainActivity a;
    private final OfflineVoice engine;
    private final TextView surface;
    private final CharSequence idle;
    final Button mic;
    private boolean pressed,recording,waiting,discard,swallow,listening,early;
    private float startY;
    private String partial="",pendingText,pendingError;
    private final Runnable begin=this::listen;
    private final Runnable timeout=this::timedOut;
    private final Runnable clear=this::idle;
    private final VoiceOutput output=new VoiceOutput(this);
    private Object target,connection;
    private int platform;
    private boolean toggle;

    VoicePad(MainActivity activity,TextView area,LinearLayout side){
        a=activity;surface=area;idle=surface.getText();
        engine=new OfflineVoice(a);bridge=new MacVoice(a,this);
        mic=new Button(a);
        mic.setText(bridge.title());mic.setTextSize(15);mic.setAllCaps(false);
        mic.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,2);
        mic.setPadding(dp(6),0,dp(6),0);mic.setSingleLine(true);
        mic.setContentDescription("按住说话，松开输入，上滑取消。轻点设置语音识别，识别中轻点取消");
        mic.setStateListAnimator(null);
        Drawable icon=a.getDrawable(android.R.drawable.ic_btn_speak_now).mutate();
        icon.setBounds(0,0,dp(20),dp(20));icon.setTint(0xff84e5d7);
        mic.setCompoundDrawables(icon,null,null,null);mic.setCompoundDrawablePadding(dp(4));
        mic.setGravity(Gravity.CENTER);
        style(false);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(54));
        lp.setMargins(dp(3),0,dp(3),dp(4));side.addView(mic,lp);
        mic.setOnClickListener(v->{
            if(output.busy())stopSending();
            else bridge.options();
        });
        mic.setOnTouchListener((v,e)->{
            if(e.getActionMasked()!=MotionEvent.ACTION_DOWN)return false;
            if(waiting||output.busy())return true;
            idle();remote=bridge.direct();target=a.host;connection=a.hid;platform=a.systemId;
            toggle=a.mac&&a.prefs.getBoolean("voiceSwitch:"+a.device,false);
            pressed=true;discard=false;startY=e.getRawY();
            mic.setPressed(true);
            a.handler.postDelayed(begin,190);
            return true;
        });
    }
    private int dp(int n){return a.dp(n);}
    private void style(boolean active){
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(13));
        bg.setColor(active?(discard?0xff7c3439:0xff09685f):0xff183c3d);
        bg.setStroke(dp(1),active?0xff80e0d1:0xff30595a);
        mic.setBackground(bg);mic.setTextColor(active?Color.WHITE:0xff91efdd);
        mic.setText(active?(discard?"松开取消":"松开输入"):bridge.title());
    }
    boolean grab(MotionEvent e){
        int action=e.getActionMasked();
        if(swallow){
            if(action==MotionEvent.ACTION_DOWN)swallow=false;
            else {if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)swallow=false;return true;}
        }
        if(output.busy()||waiting){
            if(action==MotionEvent.ACTION_DOWN){
                Rect r=new Rect();
                if(mic.getGlobalVisibleRect(r)&&r.contains((int)e.getX(),(int)e.getY())){
                    if(bridge.committing())return true;
                    if(waiting){cancel();status("已取消",false);}else stopSending();
                    swallow=true;
                }
            }else if(action==MotionEvent.ACTION_CANCEL){
                cancel();stopSending();
            }
            return true;
        }
        if(!pressed)return false;
        if(action==MotionEvent.ACTION_CANCEL||e.getPointerCount()>1){
            cancel();swallow=action!=MotionEvent.ACTION_CANCEL;return true;
        }
        boolean up=startY-e.getRawY()>dp(48);
        if(up!=discard){
            discard=up;
            if(recording){style(true);render(0);}
        }
        if(action==MotionEvent.ACTION_UP){
            a.handler.removeCallbacks(begin);
            if(discard){cancel();status("已取消",false);return true;}
            pressed=false;mic.setPressed(false);
            if(!recording){mic.performClick();return true;}
            recording=false;waiting=true;
            mic.setText("识别中…");surface.setText("识别中…  ·  轻点语音键取消");
            if(early){done(pendingText,pendingError);return true;}
            if(remote){bridge.finish();a.handler.postDelayed(timeout,100000);return true;}
            engine.finish();
            a.handler.postDelayed(timeout,10000);
        }
        return true;
    }
    private void listen(){
        if(!pressed||discard)return;
        if(a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=0){
            cancel();swallow=true;
            a.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},AUDIO);
            return;
        }
        a.resetKeys();recording=true;partial="";style(true);
        if(remote){surface.setText("正在准备录音…  ·  振动后开始说话");bridge.start();return;}
        surface.setText("正在准备离线语音…\n请保持按住，振动后开始说话");
        engine.start(this);
    }
    void permission(boolean ok){
        if(ok){if(!bridge.direct())engine.warm();a.toast("已开启麦克风，再次按住说话");}
        else status("请在系统设置中允许麦克风权限",false);
    }
    @Override public void live(String s,int level){
        if(!recording)return;
        if(!listening){listening=true;mic.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);}
        partial=s;render(level);
    }
    private void render(int level){
        if(discard){surface.setText("松开取消  ·  移回继续");return;}
        if(early){surface.setText("已停止收音，松开输入  ·  上滑取消");return;}
        String tail=partial.length()>46?"…"+partial.substring(partial.length()-46):partial;
        surface.setText((remote?"●  ADBLink   ":"●  手机识别   ")+"▂▃▄▅▆▇".substring(0,level)+"\n"+
                (tail.isEmpty()?"说出需求，或说「复制」「切换应用」":tail)+(a.autoEnter()?"\n松开输入并回车  ·  上滑取消":"\n松开输入  ·  上滑取消")+
                (!remote&&a.mac?(toggle?"  ·  切换到上一输入源":"  ·  Mac 请选 Unicode Hex Input"):""));
    }
    @Override public void done(String s,String problem){
        if(remote||(!waiting&&!recording))return;
        // The 60-second limit can produce a final result before ACTION_UP.
        if(recording&&pressed){
            if(problem!=null){cancel();swallow=true;status(problem,false);return;}
            early=true;pendingText=s;pendingError=problem;render(0);return;
        }
        boolean publish=waiting&&!discard&&!a.isFinishing()&&!a.isDestroyed();
        cancel();
        if(publish)output.start(s,problem,a.mac,a.locked,toggle,a.autoEnter());
    }
    private void timedOut(){boolean committed=bridge.committing();cancel();status(committed?"请核对 Mac 输入框":"识别超时，未发送",false);}
    private void idle(){
        a.handler.removeCallbacks(clear);
        surface.setText(idle);
    }
    private void cancel(){
        a.handler.removeCallbacks(begin);a.handler.removeCallbacks(timeout);
        bridge.cancel();remote=false;engine.cancel();pressed=recording=waiting=discard=listening=early=false;
        pendingText=pendingError=null;partial="";
        mic.setPressed(false);style(false);idle();
    }
    @Override public boolean sameTarget(){
        return a.ready&&target!=null&&connection!=null&&Objects.equals(a.host,target)
                &&connection==a.hid&&platform==a.systemId&&a.pad.getVisibility()==View.VISIBLE;
    }
    @Override public boolean send(int mask,int key){return a.report(mask,key);}
    @Override public void later(Runnable r,int ms){a.handler.postDelayed(r,ms);}
    @Override public void remove(Runnable r){a.handler.removeCallbacks(r);}
    @Override public void status(String msg,boolean busy){
        a.handler.removeCallbacks(clear);
        surface.setText(msg);
        mic.setText(busy?"停止输入":bridge.title());
        if(!busy)a.handler.postDelayed(clear,2200);
    }
    void confirmed(){
        surface.setText("正在输入到 Mac…");mic.setText("正在输入");
    }
    void fallback(byte[] audio){
        if(!remote||!waiting||discard||bridge.committing())return;
        if(!a.mac||!sameTarget()||!a.hasWindowFocus()||!bridge.enabled()){
            macDone("ADBLink 未连接，需连接同一台 Mac 的蓝牙键盘");return;
        }
        remote=false;
        a.handler.removeCallbacks(timeout);a.handler.postDelayed(timeout,60000);
        surface.setText("ADBLink 离线 · 已切换到手机识别\n"+
            (toggle?"将切换输入源":"Mac 请选 Unicode Hex Input")+" · 轻点语音键取消");
        engine.decode(audio,this);
    }
    void macDone(String message){
        if(!remote||(!waiting&&!recording))return;
        if(pressed)swallow=true;
        cancel();status(message,false);
    }
    void refresh(){if(!pressed&&!recording&&!waiting&&!output.busy())mic.setText(bridge.title());}
    void linkChanged(){
        refresh();
        if(remote){
            if(!bridge.enabled()||a.pad.getVisibility()!=View.VISIBLE){
                cancel();status("已切换设备，语音已取消",false);
            }
            return;
        }
        if((pressed||recording||waiting||output.busy())&&!sameTarget()){
            cancel();output.stop();status("连接已变化，语音已停止",false);
        }
    }
    void stopSending(){output.stop();}
    void pause(){cancel();stopSending();}
    void close(){pause();bridge.close();engine.close();}
}
