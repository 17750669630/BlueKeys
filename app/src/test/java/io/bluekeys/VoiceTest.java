package io.bluekeys;
import static org.junit.Assert.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlertDialog;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.os.*;
import java.util.concurrent.TimeUnit;
@RunWith(RobolectricTestRunner.class) @Config(sdk=35,qualifiers="w868dp-h388dp-land")
public class VoiceTest {
 @Test public void keys(){
  java.util.Set<Integer> seen=new java.util.HashSet<>();
  for(char c=32;c<127;c++){int f=VoiceKeys.ascii(c,false); assertTrue(f>=0);assertTrue(seen.add(f));assertNotEquals(40,f&255);}
  assertEquals(4,VoiceKeys.ascii('A',true));
  assertTrue(VoiceKeys.needsUnicode("语音"));
  assertEquals(-1,VoiceKeys.ascii('语',false));
  assertNotNull(VoiceKeys.invalid("提交\n"));
  assertNotNull(VoiceKeys.invalid("🙂"));
  assertNotNull(VoiceKeys.invalid(" "));
  assertNull(VoiceKeys.invalid("测试 codex 1"));
  assertEquals(8,VoiceKeys.command("复制。",true).mask);
  assertEquals(1,VoiceKeys.command("复制",false).mask);
  assertEquals(43,VoiceKeys.command("切换应用",true).key);
  assertEquals(40,VoiceKeys.command("回车",true).key);
  assertNull(VoiceKeys.command("先复制这段文字然后回车",true));
  for (int c=0;c<=65535;c++){
   int u=0;
   for(int i=0;i<10;i++){
    int f=VoiceKeys.hexFrame((char)c,i);
    if((f>>>8)!=(i==9?0:4))fail("modifier");
    int key=f&255;
    if(i==9||i%2==0){if(key!=0)fail("release");}
    else u=u*16+(key==39?0:key<10?key+6:key-29);
   }
   if(c!=u)fail("mismatch");
  }
 }
 @Test public void voiceUI() throws Exception{
  assertEquals("检查代码",OfflineVoice.words("{\"text\": \"检查 代 码\"}","text"));
  ActivityController<MainActivity> ctl=Robolectric.buildActivity(MainActivity.class).setup();
  MainActivity a=ctl.get();a.swap();
  assertEquals("按住说话",a.voice.mic.getText().toString());
  int w=a.dp(868),h=a.dp(388);
  a.panel.measure(View.MeasureSpec.makeMeasureSpec(w,1073741824),View.MeasureSpec.makeMeasureSpec(h,1073741824));
  a.panel.layout(0,0,w,h);
  assertTrue(a.gestureZone.getHeight()>=a.dp(70));
  assertTrue(a.voice.mic.getWidth()>a.dp(100));
  long t=SystemClock.uptimeMillis();
  a.voice.mic.dispatchTouchEvent(MotionEvent.obtain(t,t,0,20,180,0));
  assertTrue(a.voice.grab(MotionEvent.obtain(t,t+60,1,20,180,0)));
  AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
  assertNotNull(d);assertTrue(d.isShowing());
  assertTrue(a.autoEnter());a.prefs.edit().putBoolean("voice.submit",false).apply();
  assertFalse(a.autoEnter());d.dismiss();
  a.voice.mic.dispatchTouchEvent(MotionEvent.obtain(t,t,0,20,180,0));
  a.voice.grab(MotionEvent.obtain(t,t+60,2,20,0,0));
  a.voice.grab(MotionEvent.obtain(t,t+65,1,20,0,0));
  assertTrue(d==null||!d.isShowing());
  a.voice.done("复制",null); // stale callback after cancellation
  assertFalse(a.voice.grab(MotionEvent.obtain(t,t+70,0,10,10,0)));
  a.voice.mic.dispatchTouchEvent(MotionEvent.obtain(t,t,0,20,180,0));
  Shadows.shadowOf(Looper.getMainLooper()).idleFor(230,TimeUnit.MILLISECONDS);
  assertEquals(92,Shadows.shadowOf(a).getLastRequestedPermission().requestCode);
  ctl.pause().stop().destroy();
 }

 public static class HostActivity extends MainActivity {
  java.util.List<Integer> sent=new java.util.ArrayList<>();
  @Override public boolean hasWindowFocus(){return true;}
  @Override boolean check(){return false;}
  @Override boolean report(int mask,int code){sent.add(mask<<8|code);return true;}
  @Override void resetKeys(){if(voice!=null)voice.stopSending();}
 }
 @org.robolectric.annotation.Implements(value=OfflineVoice.class,isInAndroidSdk=false)
 public static class SilentMic {
  @org.robolectric.annotation.Implementation protected void start(OfflineVoice.Listener l){}
 }
 @Test @Config(shadows=SilentMic.class) public void holdAndRelease(){
  ActivityController<HostActivity> ctl=Robolectric.buildActivity(HostActivity.class).setup();
  HostActivity a=ctl.get();a.swap();
  a.ready=true;
  a.host=android.bluetooth.BluetoothAdapter.getDefaultAdapter().getRemoteDevice("00:11:22:33:44:55");
  a.hid=org.robolectric.shadow.api.Shadow.newInstanceOf(android.bluetooth.BluetoothHidDevice.class);
  a.mac=true;
  Shadows.shadowOf(a.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO);
  long t=SystemClock.uptimeMillis();
  Runnable press=()->{
   a.voice.mic.dispatchTouchEvent(MotionEvent.obtain(t,t,0,20,180,0));
   Shadows.shadowOf(Looper.getMainLooper()).idleFor(230,TimeUnit.MILLISECONDS);
   assertEquals("松开输入",a.voice.mic.getText().toString());
  };
  Runnable up=()->a.voice.grab(MotionEvent.obtain(t,t+300,1,20,180,0));
  Runnable drain=()->Shadows.shadowOf(Looper.getMainLooper()).idleFor(3,TimeUnit.SECONDS);
  press.run();a.voice.live("回车",2);assertTrue(a.sent.isEmpty());
  up.run();assertEquals("识别中…",a.voice.mic.getText().toString());assertTrue(a.sent.isEmpty());
  a.voice.done("代码",null);drain.run();
  assertEquals(22,a.sent.size());assertEquals(java.util.Arrays.asList(40,0),a.sent.subList(20,22));
  for(int i=0;i<20;i++)assertEquals(VoiceKeys.hexFrame("代码".charAt(i/10),i%10),(int)a.sent.get(i));
  assertNull(ShadowAlertDialog.getLatestAlertDialog());a.sent.clear();
  press.run();a.voice.done("回车",null);assertTrue(a.sent.isEmpty());up.run();drain.run();
  assertEquals(java.util.Arrays.asList(40,0),a.sent);a.sent.clear();
  press.run();a.voice.grab(MotionEvent.obtain(t,t+270,1,20,0,0));a.voice.done("回车",null);
  press.run();up.run();a.voice.done("",null);
  press.run();up.run();a.voice.done("回车","出错");
  press.run();up.run();a.voice.pause();a.voice.done("回车",null);
  press.run();up.run();a.host=null;a.voice.linkChanged();a.voice.done("回车",null);
  drain.run();assertTrue(a.sent.isEmpty());
  ctl.pause().stop().destroy();
 }

 @Test public void scanEntryAndCameraPermission(){
  ActivityController<HostActivity> ctl=Robolectric.buildActivity(HostActivity.class).setup();
  HostActivity a=ctl.get();a.swap();
  a.voice.mic.performClick();
  AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
  assertTrue(d.isShowing());
  d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
  Shadows.shadowOf(Looper.getMainLooper()).idle();
  assertEquals(MacVoice.SCAN,Shadows.shadowOf(a).getLastRequestedPermission().requestCode);
  Shadows.shadowOf(a.getApplication()).grantPermissions(android.Manifest.permission.CAMERA);
  a.voice.bridge.permission();
  android.content.Intent scan=Shadows.shadowOf(a).getNextStartedActivityForResult().intent;
  assertEquals("com.journeyapps.barcodescanner.CaptureActivity",scan.getComponent().getClassName());
  ActivityController<com.journeyapps.barcodescanner.CaptureActivity> scanner=
    Robolectric.buildActivity(com.journeyapps.barcodescanner.CaptureActivity.class,scan).create().start().resume();
  scanner.pause().stop().destroy();
  a.voice.bridge.result(MacVoice.SCAN,Activity.RESULT_OK,new android.content.Intent().putExtra("SCAN_RESULT","wrong QR"));
  assertFalse(a.voice.bridge.enabled());
  ctl.pause().stop().destroy();
 }
 @Test public void pairingFormat(){
  String id="abcdef0123456789";
  VoiceWire.Peer p=new VoiceWire.Peer(id,"192.168.10.10",51234,new byte[32]);
  assertEquals(p.encode(),VoiceWire.Peer.parse(p.encode()).encode());
  for(String wrong:new String[]{"","https://example.org",p.encode().replace("BKV1","BKV2"),
        p.encode().replace("192.168.10.10","8.8.8.8"),p.encode().replace("51234","0"),
        p.encode().replace(id,"foo"),p.encode().substring(0,40)})
   assertThrows(IllegalArgumentException.class,()->VoiceWire.Peer.parse(wrong));
 }
 @org.robolectric.annotation.Implements(value=MacVoice.class,isInAndroidSdk=false)
 public static class StubMac {
  static int starts,finishes;
  @org.robolectric.annotation.Implementation protected boolean enabled(){return true;}
  @org.robolectric.annotation.Implementation protected void start(){starts++;}
  @org.robolectric.annotation.Implementation protected void finish(){finishes++;}
 }
 @Test @Config(shadows=StubMac.class) public void macReleaseAndCancel(){
  StubMac.starts=StubMac.finishes=0;
  ActivityController<HostActivity> ctl=Robolectric.buildActivity(HostActivity.class).setup();
  HostActivity a=ctl.get();a.swap();
  Shadows.shadowOf(a.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO);
  long t=SystemClock.uptimeMillis();
  Runnable hold=()->{
   a.voice.mic.dispatchTouchEvent(MotionEvent.obtain(t,t,0,20,180,0));
   Shadows.shadowOf(Looper.getMainLooper()).idleFor(230,TimeUnit.MILLISECONDS);
  };
  hold.run();assertEquals(1,StubMac.starts);assertEquals(0,StubMac.finishes);
  a.voice.grab(MotionEvent.obtain(t,t+300,1,20,0,0));
  assertEquals(0,StubMac.finishes);
  hold.run();a.voice.grab(MotionEvent.obtain(t,t+310,1,20,180,0));
  assertEquals(1,StubMac.finishes);
  a.voice.done("回车",null);
  assertEquals("识别中…",a.voice.mic.getText().toString());
  a.voice.macDone("已输入");
  assertTrue(a.sent.isEmpty());
  hold.run();a.voice.pause();a.voice.macDone("已输入");
  assertEquals(1,StubMac.finishes);assertTrue(a.sent.isEmpty());
  ctl.pause().stop().destroy();
 }

 @org.robolectric.annotation.Implements(value=OfflineVoice.class,isInAndroidSdk=false)
 public static class Fallback {
  static int calls;
  @org.robolectric.annotation.Implementation protected void decode(byte[] audio,OfflineVoice.Listener l){
   calls++;l.done("你好",null);
  }
 }
 @Test @Config(shadows={StubMac.class,Fallback.class}) public void offlineBeforeCommitOnly(){
  Fallback.calls=0;
  ActivityController<HostActivity> ctl=Robolectric.buildActivity(HostActivity.class).setup();
  HostActivity a=ctl.get();a.swap();a.ready=true;a.mac=true;
  a.host=android.bluetooth.BluetoothAdapter.getDefaultAdapter().getRemoteDevice("00:11:22:33:44:55");
  a.hid=org.robolectric.shadow.api.Shadow.newInstanceOf(android.bluetooth.BluetoothHidDevice.class);
  Shadows.shadowOf(a.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO);
  long t=SystemClock.uptimeMillis();
  Runnable utterance=()->{
   a.voice.mic.dispatchTouchEvent(MotionEvent.obtain(t,t,0,20,180,0));
   Shadows.shadowOf(Looper.getMainLooper()).idleFor(230,TimeUnit.MILLISECONDS);
   a.voice.grab(MotionEvent.obtain(t,t+300,1,20,180,0));
  };
  Runnable drain=()->Shadows.shadowOf(Looper.getMainLooper()).idleFor(3,TimeUnit.SECONDS);
  utterance.run();a.voice.fallback(new byte[6400]);drain.run();
  assertEquals(1,Fallback.calls);assertEquals(22,a.sent.size());assertEquals(1,java.util.Collections.frequency(a.sent,40));
  a.sent.clear();utterance.run();a.voice.macDone("连接中断，请核对 Mac 输入框");a.voice.fallback(new byte[6400]);drain.run();
  assertTrue(a.sent.isEmpty());assertEquals(1,Fallback.calls);
  utterance.run();a.host=null;a.voice.fallback(new byte[6400]);drain.run();
  assertTrue(a.sent.isEmpty());assertEquals(1,Fallback.calls);
  ctl.pause().stop().destroy();
 }
}
