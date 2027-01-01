package io.bluekeys;
import static org.junit.Assert.*;
import org.junit.Test;
import java.util.*;

public class VoiceOutputTest implements VoiceOutput.Port {
 private final VoiceOutput out=new VoiceOutput(this);
 private final List<Integer> frames=new ArrayList<>();
 private final Deque<Runnable> jobs=new ArrayDeque<>();
 private boolean online=true;
 public boolean sameTarget(){return online;}
 public boolean send(int mask,int key){frames.add(mask<<8|key);return online;}
 public void later(Runnable r,int ms){jobs.add(r);}
 public void remove(Runnable r){jobs.remove(r);}
 public void status(String msg,boolean busy){}
 void run(){while(!jobs.isEmpty())jobs.remove().run();assertFalse(out.busy());}

 @Test public void onlyReturnCommandSubmits(){
  for(String phrase:new String[]{"检查代码","不要回车","帮我按回车","确认发送","换行","Hello, Codex!"}){
   frames.clear();out.start(phrase,null,true,false,false,false);run();
   assertFalse(frames.isEmpty());for(int frame:frames)assertNotEquals(40,frame&255);
  }
  frames.clear();out.start("回车。",null,true,false,true,false);run();assertEquals(Arrays.asList(40,0),frames);
 }
 @Test public void noInvalidInput(){
  for(String s:new String[]{"","  ","中\n文","😀",new String(new char[241]).replace((char)0,'a')})out.start(s,null,true,false,true,false);
  out.start("测试",null,false,false,false,false);out.start("回车","识别失败",true,false,true,false);run();
  assertTrue(frames.isEmpty());
 }
 @Test public void switchOnlyForUnicode(){
  out.start("你",null,true,false,true,false);run();assertEquals(14,frames.size());
  assertEquals(Arrays.asList(300,0),frames.subList(0,2));assertEquals(Arrays.asList(300,0),frames.subList(12,14));
  frames.clear();out.start("复制",null,true,false,true,false);run();assertEquals(Arrays.asList(2054,0),frames);
  frames.clear();out.start("a",null,true,false,true,false);run();assertEquals(Arrays.asList(4,0),frames);
 }
 @Test public void stopOrChangeTarget(){
  out.start("测试",null,true,false,true,false);jobs.remove().run();jobs.remove().run();out.stop();run();
  assertEquals(2,Collections.frequency(frames,300));assertEquals(0,(int)frames.get(frames.size()-1));
  frames.clear();out.start("测试",null,true,false,false,false);online=false;run();assertEquals(1,frames.size());
 }

 @Test public void submitOnlyAfterLastRelease(){
  for(String phrase:new String[]{"Hello","最后乱码了","代码 ABC"}){
   frames.clear();out.start(phrase,null,true,false,true,true);run();
   assertEquals(1,Collections.frequency(frames,40));
   assertEquals(Arrays.asList(0,40,0),frames.subList(frames.size()-3,frames.size()));
   if(VoiceKeys.needsUnicode(phrase))assertEquals(300,(int)frames.get(frames.size()-4));
  }
  frames.clear();out.literal("回车",true);run();assertEquals(22,frames.size());
  assertEquals(Arrays.asList(40,0),frames.subList(20,22));
  frames.clear();out.start("回车",null,true,false,true,true);run();assertEquals(Arrays.asList(40,0),frames);
  frames.clear();out.start("复制",null,true,false,true,true);run();assertEquals(Arrays.asList(2054,0),frames);
  frames.clear();out.start("  ",null,true,false,true,true);run();assertTrue(frames.isEmpty());
 }
 @Test public void cancelAndDisconnectBeforeReturn(){
  for(boolean cancel:new boolean[]{true,false}){
   online=true;frames.clear();out.start("a",null,true,false,false,true);
   jobs.remove().run();jobs.remove().run();
   assertEquals(Arrays.asList(4,0),frames);
   if(cancel)out.stop();else online=false;
   run();assertFalse(frames.contains(40));
  }
 }
}
