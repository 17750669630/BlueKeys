package io.bluekeys;

/** Runs on the UI thread. A job is bound to the HID connection that began the utterance. */
final class VoiceOutput {
    interface Port {
        boolean sameTarget();
        boolean send(int mask,int key);
        void later(Runnable r,int ms);
        void remove(Runnable r);
        void status(String message,boolean busy);
    }
    private final Port port;
    private String text="";
    private boolean hex,caps,switched,active,submit;
    private int index;
    private VoiceKeys.Command command;
    private final Runnable tick=this::step;
    private final Runnable releaseSwitch=this::releaseSwitch;
    private final Runnable restore=this::restore;
    VoiceOutput(Port port){this.port=port;}
    boolean busy(){return active;}

    void start(String finalText,String error,boolean mac,boolean capsLock,boolean toggle,boolean autoEnter) {
        begin(finalText,error,mac,capsLock,toggle,autoEnter,false);
    }
    void literal(String value,boolean autoEnter){
        begin(value,null,true,false,false,autoEnter,true);
    }
    private void begin(String finalText,String error,boolean mac,boolean capsLock,boolean toggle,boolean autoEnter,boolean literal) {
        if(active)return;
        if(error!=null){port.status(error,false);return;}
        if(finalText==null||finalText.trim().isEmpty()){port.status("没有听清，未发送",false);return;}
        String reason=VoiceKeys.invalid(finalText);
        if(reason!=null){port.status(reason,false);return;}
        if(!port.sameTarget()){port.status("请先连接目标设备，未发送",false);return;}
        text=literal?finalText:finalText.trim();
        command=literal?null:VoiceKeys.command(text,mac);
        submit=autoEnter&&command==null;
        hex=literal||(command==null&&VoiceKeys.needsUnicode(text));
        if(hex&&!mac){text="";port.status("中文上屏需要 Mac 模式，未发送",false);return;}
        caps=capsLock;
        index=0;
        active=true;
        if(hex&&toggle){
            port.status("切换到上一输入源…",true);
            if(!port.send(1,44)){stop();return;}
            switched=true;
            port.later(releaseSwitch,55);
        }else step();
    }
    private void releaseSwitch(){
        if(!active)return;
        if(!port.sameTarget()||!port.send(0,0)){stop();return;}
        port.later(tick,650);
    }
    private void step(){
        if(!active)return;
        if(!port.sameTarget()){stop();return;}
        int stride=hex?10:2;
        int n=command==null?text.length():1;
        if(index==n*stride){
            if(switched)port.later(restore,110);
            else afterText();
            return;
        }
        int frame;
        if(command!=null)frame=index==0?(command.mask<<8)|command.key:0;
        else if(hex)frame=VoiceKeys.hexFrame(text.charAt(index/10),index%10);
        else frame=index%2==0?VoiceKeys.ascii(text.charAt(index/2),caps):0;
        if(frame<0||!port.send(frame>>>8,frame&255)){stop();return;}
        if(index%stride==0)port.status(command==null?
            "正在输入  "+(index/stride+1)+" / "+n+"\n轻点语音键停止":command.label,true);
        index++;
        port.later(tick,command!=null?40:hex?VoiceKeys.hexDelay((index-1)%10):28);
    }
    private void restore(){
        if(!active)return;
        if(!port.sameTarget()){stop();return;}
        switched=false;
        if(!port.send(1,44)){stop();return;}
        port.later(endSwitch,55);
    }
    private final Runnable endSwitch=this::endSwitch;
    private void endSwitch(){
        if(!active)return;
        if(!port.sameTarget()||!port.send(0,0)){stop();return;}
        afterText();
    }
    private final Runnable enter=this::enter,releaseEnter=this::releaseEnter;
    private void afterText(){
        if(!submit){finish(command==null?"文字按键已发出":"已发送 · "+command.label);return;}
        port.status("文字已发出，准备回车",true);
        port.later(enter,hex?260:120);
    }
    private void enter(){
        if(!active)return;
        if(!port.sameTarget()||!port.send(0,40)){stop();return;}
        port.later(releaseEnter,50);
    }
    private void releaseEnter(){
        if(!active)return;
        if(!port.sameTarget()||!port.send(0,0)){stop();return;}
        finish("文字和回车已发出");
    }
    void stop(){
        if(!active)return;
        port.remove(tick);port.remove(releaseSwitch);port.remove(restore);port.remove(endSwitch);port.remove(enter);port.remove(releaseEnter);
        boolean connected=port.sameTarget();
        if(connected){
            port.send(0,0);
            if(switched){
                port.send(1,44);
                port.send(0,0);
            }
        }
        finish(connected?"已停止，请核对已输入内容和输入源":"连接已变化，已停止输入");
    }
    private void finish(String msg){
        switched=active=false;text="";command=null;
        port.status(msg,false);
    }
}
