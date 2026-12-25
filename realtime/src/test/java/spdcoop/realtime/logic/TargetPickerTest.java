package spdcoop.realtime.logic;

import java.util.*;
class TargetPickerTest { static int bad;
 static boolean strike(TargetPicker.Foe f,int r){return f.hostile()&&f.visible()&&!f.invulnerable()&&f.distance()>=1&&f.distance()<=r;}
 static int best(List<TargetPicker.Foe> l,int r){TargetPicker.Foe b=null;for(var f:l)if(strike(f,r)&&f.awake()&&!f.avoid()){if(b==null||f.distance()<b.distance()||f.distance()==b.distance()&&(f.hp()<b.hp()||f.hp()==b.hp()&&f.id()<b.id()))b=f;}return b==null?-1:b.id();}
 static int want(List<TargetPicker.Foe> l,int r,TargetPicker.Mode m,int tap,int cur,boolean inv,boolean press){
  if(m==TargetPicker.Mode.MANUAL&&!press)return -1;
  for(var f:l)if(tap!=-1&&f.id()==tap&&strike(f,r))return tap; if(m==TargetPicker.Mode.MANUAL)return best(l,r);
  if(inv)return -1; for(var f:l)if(cur!=-1&&f.id()==cur&&strike(f,r)&&f.awake()&&!f.avoid())return cur; return best(l,r);}
 @org.junit.jupiter.api.Test void matchesTheWrittenRules(){ Random q=new Random(7); int n=200000; for(int i=0;i<n;i++){ List<TargetPicker.Foe> l=new ArrayList<>(); List<Integer> ids=new ArrayList<>(List.of(0,1,2,3,4,5)); Collections.shuffle(ids,q); int k=q.nextInt(6);
  for(int j=0;j<k;j++)l.add(new TargetPicker.Foe(ids.get(j),q.nextInt(4),q.nextInt(3),q.nextInt(5)>0,q.nextInt(3)>0,q.nextInt(5)>0,q.nextInt(5)==0,q.nextInt(5)==0));
  l=Collections.unmodifiableList(l); var m=TargetPicker.Mode.values()[q.nextInt(2)]; int r=1+q.nextInt(3),t=q.nextInt(7)-1,c=q.nextInt(7)-1; boolean v=q.nextBoolean(),p=q.nextBoolean();
  if(TargetPicker.pick(l,r,m,t,c,v,p)!=want(l,r,m,t,c,v,p))bad++; } org.junit.jupiter.api.Assertions.assertEquals(0, bad, "wrong answers out of "+n); } }
