package io.bluekeys;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** A single worker owns the model and decoder. PCM lives only in memory. */
final class OfflineVoice {
    interface Listener {
        void live(String text,int level);
        void done(String text,String error);
    }
    private static final String MODEL="vosk-model-small-cn-0.22";
    private static final int RATE=16000;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Context app;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private Model model;
    private volatile Take current;
    private static final class Take { volatile boolean finished; }
    OfflineVoice(Context context){app=context.getApplicationContext();}

    private Model load() throws IOException {
        if(model!=null)return model;
        File root=app.getNoBackupFilesDir();
        File dir=new File(root,MODEL);
        File marker=new File(dir,".ready");
        if(!marker.isFile()){
            String base=dir.getCanonicalPath()+File.separator;
            try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(app.getAssets().open(MODEL+".zip")))){
                byte[] buf=new byte[65536];
                ZipEntry entry;
                while((entry=zip.getNextEntry())!=null){
                    if(entry.isDirectory())continue;
                    File out=new File(root,entry.getName());
                    if(!out.getCanonicalPath().startsWith(base))throw new IOException("Invalid asset");
                    File folder=out.getParentFile();
                    if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Cannot unpack model");
                    try(OutputStream stream=new BufferedOutputStream(new FileOutputStream(out))){
                        int n;
                        while((n=zip.read(buf))!=-1)stream.write(buf,0,n);
                    }
                }
            }
        }
        model=new Model(dir.getAbsolutePath());
        if(!marker.exists())marker.createNewFile();
        return model;
    }

    void warm(){
        worker.execute(()->{try{load();}catch(Exception|LinkageError ignored){ /* retry on press */ }});
    }
    void close(){
        cancel();
        worker.execute(()->{if(model!=null){model.close();model=null;}});
    }
    void finish(){Take t=current;if(t!=null)t.finished=true;}
    void cancel(){current=null;}
    void start(Listener listener){
        Take t=new Take();current=t;
        worker.execute(()->{
            if(current!=t)return;
            String text="",error=null;
            try{ text=capture(t,listener); }
            catch(SecurityException e){error="请允许麦克风权限";}
            catch(LinkageError|IOException e){error="无法加载离线模型，请检查存储空间或用输入法";}
            catch(Exception e){error="麦克风不可用，请退出占用麦克风的应用后重试";}
            String result=text,problem=error;
            ui.post(()->{if(current==t){current=null;listener.done(result,problem);}});
        });
    }
    // Reuse a released recording if the Mac disappears before accepting it.
    // The usual capture loop is not restarted, and no second mic is opened.
    void decode(byte[] audio,Listener listener){
        Take t=new Take();current=t;
        worker.execute(()->{
            if(t!=current)return;
            StringBuilder result=new StringBuilder();String error=null;
            try(Recognizer decoder=new Recognizer(load(),RATE)){
                byte[] chunk=new byte[3200];
                for(int pos=0;t==current&&pos<audio.length;pos+=chunk.length){
                    int n=Math.min(chunk.length,audio.length-pos);
                    System.arraycopy(audio,pos,chunk,0,n);
                    if(decoder.acceptWaveForm(chunk,n))result.append(words(decoder.getResult(),"text"));
                }
                if(t==current)result.append(words(decoder.getFinalResult(),"text"));
            }catch(Exception|LinkageError failure){error="手机识别失败，未发送";}
            String issue=error;
            ui.post(()->{if(t==current){current=null;listener.done(result.toString(),issue);}});
        });
    }
    private String capture(Take t,Listener listener) throws Exception {
        StringBuilder text=new StringBuilder();
        try(Recognizer decoder=new Recognizer(load(),RATE)){
            if(current!=t||t.finished)return "";
            int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)throw new IllegalStateException();
            AudioRecord mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,
                    AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,32000));
            try {
                if(t.finished||current!=t)return "";
                mic.startRecording();
                if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException();
                short[] pcm=new short[800];
                long started=SystemClock.elapsedRealtime();
                int chunks=0;
                while(current==t&&!t.finished&&SystemClock.elapsedRealtime()-started<60000){
                    int n=mic.read(pcm,0,pcm.length);
                    if(n<=0)throw new IllegalStateException();
                    boolean end=decoder.acceptWaveForm(pcm,n);
                    if(end)text.append(words(decoder.getResult(),"text"));
                    if(chunks++%3==0||end){
                        int peak=0;for(int i=0;i<n;i++)peak=Math.max(peak,Math.abs((int)pcm[i]));
                        int level=Math.min(6,(int)Math.sqrt(peak/200.0));
                        String live=text.toString()+(end?"":words(decoder.getPartialResult(),"partial"));
                        ui.post(()->{if(current==t&&!t.finished)listener.live(live,level);});
                    }
                }
            }finally{
                try{if(mic.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)mic.stop();}
                finally{mic.release();}
            }
            if(current==t)text.append(words(decoder.getFinalResult(),"text"));
        }
        return text.toString();
    }
    static String words(String json,String key) throws Exception {
        return new JSONObject(json).optString(key,"").trim().replaceAll("(?<=[一-龥]) +| +(?=[一-龥])","");
    }
}
