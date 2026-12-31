package io.bluekeys;
import android.app.*;
import android.bluetooth.*;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import java.util.*;

public class LinkService extends Service {
 static java.lang.ref.WeakReference<MainActivity> screen=new java.lang.ref.WeakReference<>(null);
 BluetoothAdapter bt;
 BluetoothHidDevice hid;
 BluetoothDevice host;
 boolean ready,pending,boot,closed;
 Handler handler=new Handler(Looper.getMainLooper());
 public IBinder onBind(Intent i){return null;}
 void update(String message){
 MainActivity a=screen.get();
 if(a!=null&&!closed){
 a.hid=hid;a.host=host;a.ready=ready;a.boot=boot;a.showLink();
 if(host!=null)a.selectHost(host);else if(!a.device.isEmpty()){a.device="";a.systemId=a.savedSystem("");a.platform();}if(message!=null)a.status.setText(message);
 }
 }
 void resetKeys(){update(null);MainActivity a=screen.get();if(a!=null&&!closed)a.resetKeys();}
 String target;
 boolean paused;
 int tries;
 SharedPreferences prefs;
 void notifyState(){
 String channel="keyboard_link";
 getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(channel,"蓝牙连接",NotificationManager.IMPORTANCE_LOW));
 PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
 PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,LinkService.class).setAction("disconnect"),PendingIntent.FLAG_IMMUTABLE);
 Notification.Builder n=new Notification.Builder(this,channel).setSmallIcon(android.R.drawable.stat_sys_data_bluetooth).setContentTitle("蓝牙键盘").setContentIntent(open).setOngoing(true);
 n.setContentText(host==null?(paused?"已断开":"等待连接"):"已连接 · "+name(host));
 if(host!=null||!paused)n.addAction(android.R.drawable.ic_menu_close_clear_cancel,"断开",stop);
 startForeground(23,n.build());
 }
 void retry(){
 handler.removeCallbacks(connect);
 if(!closed&&ready&&!paused&&host==null&&target!=null&&tries<7)handler.postDelayed(connect,Math.min(30000,500L<<tries));
 }
 Runnable connect=()->{
 if(closed||paused||!ready||host!=null||target==null||hid==null)return;
 BluetoothDevice d=bt.getRemoteDevice(target);
 if(d.getBondState()!=BluetoothDevice.BOND_BONDED)return;
 tries++;if(hid.getConnectionState(d)==0)hid.connect(d);
 retry();
 };
 public int onStartCommand(Intent intent,int flags,int id){
 if(prefs==null){prefs=getSharedPreferences("links",0);target=prefs.getString("last",null);}
 bt=getSystemService(BluetoothManager.class).getAdapter();
 String action=intent==null?null:intent.getAction();
 if("disconnect".equals(action)||"switch".equals(action)){
 paused="disconnect".equals(action);handler.removeCallbacks(connect);tries=0;
 if(!paused)target=intent.getStringExtra("address");
 if(host!=null&&hid!=null&&(paused||!host.getAddress().equals(target))){resetKeys();hid.disconnect(host);}
 else retry();
 notifyState();return START_NOT_STICKY;
 }
 notifyState();
 if(ready){update(host==null?"点连接选择设备":"已连接 · "+name(host));return START_NOT_STICKY;}
 if(!pending){
 pending=true;update("正在启动蓝牙键盘…");
 if(hid!=null)register();else if(!bt.getProfileProxy(this,listener,BluetoothProfile.HID_DEVICE))failed();
 handler.postDelayed(()->{if(pending)failed();},8000);
 }
 return START_NOT_STICKY;
 }
 public void onDestroy(){
 closed=true;handler.removeCallbacksAndMessages(null);
 if(hid!=null){if(ready)hid.unregisterApp();bt.closeProfileProxy(BluetoothProfile.HID_DEVICE,hid);}
 super.onDestroy();
 }
 void failed(){pending=false;update("启动失败，请重试并确认手机支持蓝牙 HID Device");}
 BluetoothProfile.ServiceListener listener=new BluetoothProfile.ServiceListener(){
 public void onServiceConnected(int p,BluetoothProfile h){if(closed){bt.closeProfileProxy(p,h);return;}hid=(BluetoothHidDevice)h;register();}
 public void onServiceDisconnected(int p){hid=null;ready=pending=false;host=null;update("蓝牙服务断开，请重新连接");}
 };
 void register(){
 if(!hid.registerApp(new BluetoothHidDeviceAppSdpSettings("BlueKeys","Keyboard","BlueKeys",BluetoothHidDevice.SUBCLASS1_COMBO,MainActivity.DESC),null,null,getMainExecutor(),callback))failed();
 }
 String name(BluetoothDevice d){return d.getName()==null?d.getAddress():d.getName();}
 BluetoothHidDevice.Callback callback=new BluetoothHidDevice.Callback(){
 public void onAppStatusChanged(BluetoothDevice d,boolean ok){
 pending=false;ready=ok;if(!ok){host=null;update("已暂停，点连接重启");return;}
 if(hid!=null)for(BluetoothDevice x:hid.getConnectedDevices())host=x;
 notifyState();retry();update(host==null?"点配对，在设备上添加手机":"已连接 · "+name(host));
 }
 public void onConnectionStateChanged(BluetoothDevice d,int s){
 if(closed)return;if(s==2){host=d;target=d.getAddress();prefs.edit().putString("last",target).apply();tries=0;paused=false;notifyState();resetKeys();update("已连接 · "+name(d));}
 if(s==0&&(host==null||d.equals(host))){host=null;boot=false;notifyState();retry();resetKeys();update("已断开，点连接重连");}
 }
 public void onSetProtocol(BluetoothDevice d,byte p){boot=p==0;resetKeys();}
 public void onGetReport(BluetoothDevice d,byte t,byte id,int size){if(hid!=null)hid.replyReport(d,t,id,new byte[id==3?1:id==2?4:t==1?8:1]);}
 public void onInterruptData(BluetoothDevice d,byte id,byte[] data){if(id==1&&data.length>0&&screen.get()!=null)screen.get().caps((data[0]&2)!=0);}
 public void onSetReport(BluetoothDevice d,byte t,byte id,byte[] data){if(id==1&&data.length>0&&screen.get()!=null)screen.get().caps((data[0]&2)!=0);if(hid!=null)hid.reportError(d,(byte)0);}
 };
}
