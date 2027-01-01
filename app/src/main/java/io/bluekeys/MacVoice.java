package io.bluekeys;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.*;
import android.net.nsd.*;
import android.os.Build;
import android.util.AtomicFile;
import com.google.zxing.client.android.Intents.Scan;
import com.journeyapps.barcodescanner.CaptureActivity;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import io.bluekeys.VoiceWire.Peer;

/** Pair once on the LAN. Keep the key outside backup and never save the audio. */
final class MacVoice {
    static final int SCAN=93;
    private static final String LAN="android.permission.ACCESS_LOCAL_NETWORK";
    private final MainActivity a;
    private final VoicePad pad;
    private final AtomicFile store;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ExecutorService net=Executors.newSingleThreadExecutor();
    private final ExecutorService streamer=Executors.newSingleThreadExecutor();
    private final NsdManager nsd;
    private NsdManager.DiscoveryListener discovery;
    private boolean visible,online,checked,binding,closed;
    private int generation;
    private Peer peer;
    private volatile Take current;
    private final Runnable monitor=this::monitor;
    MacVoice(MainActivity a,VoicePad pad){
        this.a=a;this.pad=pad;nsd=a.getSystemService(NsdManager.class);
        store=new AtomicFile(new File(a.getNoBackupFilesDir(),"voice-v1"));
        try{peer=Peer.parse(new String(store.readFully(),StandardCharsets.UTF_8));}catch(Exception ignored){}
    }
    boolean enabled(){
        if(peer==null||!a.prefs.getBoolean("voice.mac",false))return false;
        String host=a.prefs.getString("voice.host","");
        return !a.ready||a.host==null||(a.mac&&(host.isEmpty()||host.equals(a.device)));
    }
    boolean direct(){
        return enabled() && lan() && (online||!checked||!a.ready||a.host==null);
    }
    String title(){
        if(direct())return online?"ADBLink · 按住说话":"连接中 · 按住说话";
        return peer==null?"按住说话":"手机 · 按住说话";
    }
    private boolean save(Peer p){
        FileOutputStream stream=null;
        try{
            stream=store.startWrite();stream.write(p.encode().getBytes(StandardCharsets.UTF_8));
            store.finishWrite(stream);peer=p;return true;
        }catch(IOException e){if(stream!=null)store.failWrite(stream);return false;}
    }
    private void mode(boolean mac){
        a.prefs.edit().putBoolean("voice.mac",mac).putString("voice.host",mac&&a.ready&&a.host!=null&&a.mac?a.device:"").apply();
        suspend();resume();pad.refresh();
    }
    void options(){
        if(binding){a.toast("正在绑定 Mac");return;}
        String state=peer==null?"手机识别":enabled()?(online?"自动 · ADBLink 在线":"自动 · 等待 ADBLink"):"仅手机识别";
        android.widget.LinearLayout box=new android.widget.LinearLayout(a);
        box.setOrientation(1);box.setPadding(a.dp(22),a.dp(4),a.dp(22),a.dp(8));
        a.option(box,"文字发完自动回车","voice.submit",true);
        android.widget.TextView help=new android.widget.TextView(a);
        help.setText("语音和点顶部时间的智能输入共用此开关。快捷口令不追加回车。\n\n同一局域网优先用 ADBLink，离线时用手机识别和蓝牙转码。蓝牙中文需选 Unicode Hex Input。\n\n在 ADBLink → 语音输入扫码绑定。开启快速模式时会边说边识别，松手后一次性输入。旧版或高精度模式仍在松手后加密传输录音。");
        box.addView(help);
        AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle("语音输入  ·  "+state).setView(a.wrap(box))
          .setPositiveButton(peer==null?"扫码绑定 Mac":"重新扫码",(d,i)->scan());
        if(peer!=null){
            b.setNegativeButton(enabled()?"仅用手机":"自动切换",(d,i)->{
                if(!enabled()&&a.ready&&a.host!=null&&!a.mac){a.toast("请先选择 Mac 模式");return;}
                mode(!enabled());
            });
            b.setNeutralButton("忘记 Mac",(d,i)->new AlertDialog.Builder(a).setMessage("移除本机保存的绑定？再次使用需要重新扫码。")
              .setPositiveButton("忘记",(x,y)->{store.delete();peer=null;mode(false);}).setNegativeButton("取消",null).show());
        }else b.setNegativeButton("继续用手机识别",null);
        b.show();
    }
    private boolean lan(){return Build.VERSION.SDK_INT<37||a.checkSelfPermission(LAN)==0;}
    private void scan(){
        if(!lan()||a.checkSelfPermission(Manifest.permission.CAMERA)!=0){
            a.requestPermissions(lan()?new String[]{Manifest.permission.CAMERA}:new String[]{Manifest.permission.CAMERA,LAN},SCAN);return;
        }
        Intent intent=new Intent(a,CaptureActivity.class).setAction(Scan.ACTION)
            .putExtra(Scan.FORMATS,"QR_CODE").putExtra(Scan.PROMPT_MESSAGE,"扫描 ADBLink「语音输入」中的二维码")
            .putExtra(Scan.BEEP_ENABLED,false).putExtra(Scan.ORIENTATION_LOCKED,true)
            .putExtra(Scan.BARCODE_IMAGE_ENABLED,false);
        a.startActivityForResult(intent,SCAN);
    }
    void permission(){
        if(lan()&&a.checkSelfPermission(Manifest.permission.CAMERA)==0)scan();
        else a.toast("扫码绑定需要相机及局域网权限");
    }
    void result(int request,int result,Intent data){
        if(request!=SCAN||result!=android.app.Activity.RESULT_OK||data==null||binding)return;
        final Peer qr;
        try{qr=Peer.parse(data.getStringExtra(Scan.RESULT));}catch(Exception e){a.toast("请扫描 ADBLink 语音输入页的配对码");return;}
        binding=true;pad.status("正在绑定 Mac…",false);
        net.execute(()->{
            try(VoiceWire w=new VoiceWire()){
                Peer next=w.bind(qr);
                a.handler.post(()->{
                    if(closed)return;
                    binding=false;
                    if(!save(next)){a.toast("无法保存绑定，请重新扫码");return;}
                    mode(true);online=checked=true;pad.refresh();
                    a.toast(enabled()?"已绑定，按住说话即可":"已绑定，请切换至 Mac 模式");
                });
            }catch(Exception e){a.handler.post(()->{binding=false;if(!closed)a.toast("绑定失败，请确认同一局域网并刷新配对码");});}
        });
    }
    void resume(){visible=true;monitor();pad.refresh();}
    void suspend(){
        visible=false;generation++;a.handler.removeCallbacks(monitor);online=checked=false;stopSearch();cancelText();
    }
    void close(){closed=true;suspend();cancel();worker.shutdownNow();net.shutdownNow();streamer.shutdownNow();}
    private void monitor(){
        a.handler.removeCallbacks(monitor);
        if(!visible||closed||peer==null||!a.prefs.getBoolean("voice.mac",false)||!lan())return;
        if(!binding&&current==null)probe(peer,false);
        a.handler.postDelayed(monitor,8000);
    }
    private void probe(Peer target,boolean update){
        Peer original=peer;int epoch=generation;
        net.execute(()->{
            boolean ok=false;
            try(VoiceWire w=new VoiceWire()){w.ping(target);ok=true;}catch(Exception ignored){}
            boolean valid=ok;
            a.handler.post(()->{
                if(!visible||closed||peer!=original||binding||epoch!=generation)return;
                if(valid){
                    if(update&&!save(target))return;
                    online=checked=true;stopSearch();
                }else if(!update){checked=true;online=false;stopSearch();search();}
                pad.refresh();
            });
        });
    }
    private void stopSearch(){
        if(discovery!=null){
            try{nsd.stopServiceDiscovery(discovery);}catch(RuntimeException ignored){}
            discovery=null;
        }
    }
    private void search(){
        if(nsd==null||discovery!=null||peer==null||!visible||!lan())return;
        Peer known=peer;
        discovery=new NsdManager.DiscoveryListener(){
            public void onDiscoveryStarted(String t){}
            public void onDiscoveryStopped(String t){}
            public void onStopDiscoveryFailed(String t,int e){}
            public void onStartDiscoveryFailed(String t,int e){a.handler.post(()->{if(discovery==this)discovery=null;});}
            public void onServiceLost(NsdServiceInfo i){}
            public void onServiceFound(NsdServiceInfo i){
                if(!("BK-"+known.id).equals(i.getServiceName()))return;
                try{nsd.resolveService(i,new NsdManager.ResolveListener(){
                    public void onResolveFailed(NsdServiceInfo info,int e){}
                    public void onServiceResolved(NsdServiceInfo info){
                        a.handler.post(()->{
                            if(!visible||closed||known!=peer||discovery==null)return;
                            java.util.List<InetAddress> hosts=Build.VERSION.SDK_INT>=34?info.getHostAddresses():java.util.Collections.singletonList(info.getHost());
                            for(InetAddress h:hosts)if(h instanceof Inet4Address && h.isSiteLocalAddress() && info.getPort()>=1024){
                                probe(new Peer(known.id,h.getHostAddress(),info.getPort(),known.key),true);break;
                            }
                        });
                    }
                });}catch(RuntimeException ignored){}
            }
        };
        try{nsd.discoverServices("_bluekeys._tcp.",NsdManager.PROTOCOL_DNS_SD,discovery);}
        catch(RuntimeException e){discovery=null;}
    }

    // A typed send belongs to the dialog that started it, independent of the
    // mic button. No text is re-sent over HID after a possibly delivered commit.
    interface TextCallback {
        boolean active();
        void done(String message,boolean sent,boolean disconnected);
    }
    private volatile VoiceWire typed;
    void cancelText(){
        VoiceWire w=typed;typed=null;
        if(w!=null)w.close();
    }
    private void offline(){
        online=false;checked=true;generation++;pad.refresh();search();monitor();
    }
    void sendText(String text,TextCallback callback){
        cancelText();
        Peer dest=peer;
        boolean submit=a.autoEnter();
        VoiceWire link=new VoiceWire();typed=link;
        worker.execute(()->{
            boolean committing=false,sent=false,disconnected=false;
            String message;
            try(VoiceWire w=link){
                w.prepareText(dest,text);
                FutureTask<Boolean> accept=new FutureTask<>(()->typed==link&&visible&&!closed&&enabled()&&callback.active());
                a.handler.post(accept);
                if(!accept.get(3,TimeUnit.SECONDS))message="已取消";
                else{
                    committing=true;
                    message=w.commit(submit);
                    sent=true;
                }
            }catch(VoiceWire.RemoteError e){message=e.getMessage();}
            catch(Exception e){
                disconnected=!committing;
                message=committing?"连接中断，请先核对 Mac，勿重复发送":"ADBLink 未连接，已保留原文";
            }
            boolean delivered=sent,lost=disconnected;
            String status=message;
            a.handler.post(()->{
                if(typed!=link||closed)return;
                typed=null;
                if(lost)offline();
                if(delivered){online=checked=true;pad.refresh();}
                callback.done(status,delivered,lost);
            });
        });
    }
    private static final class Take {
        volatile boolean released,committing;
        boolean submit,done;
        final byte[] pcm=new byte[60*32000];
        int size;
        volatile int meter;
        volatile String partial="";
        volatile VoiceWire wire;
    }
    private static final class StreamResult {
        final VoiceWire wire;final String text;
        StreamResult(VoiceWire wire,String text){this.wire=wire;this.text=text;}
    }
    void start(){
        Take t=new Take();t.submit=a.autoEnter();current=t;
        Peer dest=peer;
        worker.execute(()->record(t,dest));
    }
    void finish(){Take t=current;if(t!=null){synchronized(t){t.released=true;t.notifyAll();}}}
    void cancel(){
        Take t=current;current=null;
        if(t!=null){synchronized(t){t.done=true;t.notifyAll();}VoiceWire w=t.wire;if(w!=null)w.close();}
    }
    boolean committing(){Take t=current;return t!=null&&t.committing;}
    private void complete(Take t,String message,boolean lost){
        a.handler.post(()->{
            if(t!=current||closed)return;
            current=null;if(lost)offline();
            pad.macDone(message);
        });
    }
    // Network and microphone workers are independent. If the Mac does not
    // support streaming or declines the attempt, no commit has occurred and
    // the same in-memory recording is sent using V1 after release.
    private StreamResult stream(Take t,Peer dest){
        VoiceWire w=new VoiceWire();boolean handedOff=false;
        try{
            t.wire=w;if(t!=current)return null;
            w.beginStream(dest);
            int sent=0,sequence=0;
            while(true){
                byte[] chunk;
                synchronized(t){
                    while(t==current&&!t.done&&t.size-sent<6400)t.wait(200);
                    if(t!=current)return null;
                    int n=Math.min(6400,t.size-sent);if(n==0&&t.done)break;
                    if(n<=0)continue;
                    chunk=java.util.Arrays.copyOfRange(t.pcm,sent,sent+n);sent+=n;
                }
                String partial=w.streamChunk(sequence++,chunk);
                if(!partial.isEmpty()){t.partial=partial;a.handler.post(()->{if(t==current)pad.live(t.partial,t.meter);});}
            }
            if(t!=current||!t.released||sent<6400)return null;
            String result=w.endStream();
            if(t!=current)return null;
            handedOff=true;return new StreamResult(w,result);
        }catch(Exception e){return null;}
        finally{if(!handedOff){w.close();if(t.wire==w)t.wire=null;}}
    }
    private void record(Take t,Peer dest){
        Future<StreamResult> pending=null;
        try{
            int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)throw new IOException();
            AudioRecord mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,
                   AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,6400));
            try{
                if(t!=current)return;
                if(t.released){complete(t,"录音太短，请按住再说",false);return;}
                mic.startRecording();
                if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
                pending=streamer.submit(()->stream(t,dest));
                a.handler.post(()->{if(current==t)pad.live("",0);});
                int size=0;
                while(current==t&&!t.released&&size<t.pcm.length){
                    int n=mic.read(t.pcm,size,Math.min(1600,t.pcm.length-size));
                    if(n<=0||n%2!=0)throw new IOException();
                    int level=0;
                    for(int i=size+1;i<size+n;i+=2)level=Math.max(level,Math.abs((int)t.pcm[i]));
                    size+=n;t.meter=Math.min(6,1+level/4);
                    synchronized(t){t.size=size;t.notifyAll();}
                    int seconds=size/32000;
                    if(size%3200==0)a.handler.post(()->{if(t==current)pad.live(t.partial.isEmpty()?(seconds>=60?"已录满 60 秒":"Mac · "+seconds+" 秒"):t.partial,t.meter);});
                }
            }finally{mic.release();}
        }catch(Exception e){
            synchronized(t){t.done=true;t.notifyAll();}
            VoiceWire w=t.wire;if(w!=null)w.close();if(pending!=null)pending.cancel(true);
            complete(t,"麦克风不可用",false);return;
        }
        if(current!=t)return;
        while(!t.released&&t==current)try{Thread.sleep(40);}catch(InterruptedException e){return;}
        if(current!=t)return;
        synchronized(t){t.done=true;t.notifyAll();}
        if(t.size<6400){VoiceWire w=t.wire;if(w!=null)w.close();if(pending!=null)pending.cancel(true);complete(t,"录音太短，请按住再说",false);return;}
        byte[] recording=java.util.Arrays.copyOf(t.pcm,t.size);
        StreamResult streamed=null;
        if(pending!=null)try{streamed=pending.get(25,TimeUnit.SECONDS);}catch(Exception e){VoiceWire w=t.wire;if(w!=null)w.close();pending.cancel(true);}
        if(current!=t){if(streamed!=null)streamed.wire.close();return;}
        try(VoiceWire w=streamed!=null?streamed.wire:new VoiceWire()){
            t.wire=w;
            if(current!=t)return;
            String text=streamed!=null?streamed.text:w.transcribe(dest,recording);
            if(current!=t)return;
            if(text.trim().isEmpty()){complete(t,"没有听清，请重试",false);return;}
            // Exactly one commit. No prefix, partial text, or fallback can be
            // inserted until the user has released and the UI confirms.
            FutureTask<Boolean> accept=new FutureTask<>(()->{
                if(t!=current||!visible||closed||!enabled()||!a.hasWindowFocus())return false;
                online=true;t.committing=true;pad.confirmed();return true;
            });
            a.handler.post(accept);
            if(!accept.get(3,TimeUnit.SECONDS)){complete(t,"已取消",false);return;}
            complete(t,w.commit(t.submit),false);
        }catch(VoiceWire.RemoteError e){complete(t,e.getMessage(),false);}
        catch(Exception e){
            if(t.committing){complete(t,"连接中断，请核对 Mac 输入框",true);return;}
            a.handler.post(()->{
                if(t!=current||!visible||closed)return;
                current=null;offline();
                pad.fallback(recording);
            });
        }
    }
}
