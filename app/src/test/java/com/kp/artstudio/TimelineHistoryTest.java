package com.kp.artstudio;
import org.junit.Test;
import static org.junit.Assert.*;
public class TimelineHistoryTest {
 @Test public void undoRedoAndBranch() throws Exception {
  VideoTimeline t=new VideoTimeline(); TimelineHistory h=new TimelineHistory();
  t.add(new VideoTimeline.Clip("content://a",1000,0,1000));
  String before=t.encode(); t.split(0,500); h.record(before,t);
  t=h.undo(t); assertEquals(1,t.size());
  t=h.redo(t); assertEquals(2,t.size());
  t=h.undo(t); before=t.encode(); t.trim(0,100,900); h.record(before,t);
  assertEquals(800,h.redo(t).duration());
 }
 @Test public void boundedHistoryAndNoop() throws Exception {
  VideoTimeline t=new VideoTimeline(); TimelineHistory h=new TimelineHistory();
  t.add(new VideoTimeline.Clip("content://a",1000,0,1000));
  for(int i=1;i<=100;i++){String b=t.encode();t.trim(0,i,1000);h.record(b,t);}
  h.record(t.encode(),t);
  for(int i=0;i<100;i++)t=h.undo(t);
  assertEquals(68,t.get(0).start);
  for(int i=0;i<100;i++)t=h.redo(t);
  assertEquals(100,t.get(0).start);
 }
}
