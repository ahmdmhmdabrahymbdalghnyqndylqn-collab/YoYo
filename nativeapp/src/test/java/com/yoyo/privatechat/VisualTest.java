package com.yoyo.privatechat;
import android.graphics.*;
import android.view.View;
import java.io.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=34,qualifiers="ar-rJO-w400dp-h850dp-xhdpi")
public class VisualTest {
    void capture(View view,String name)throws Exception{
        view.measure(View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1700,View.MeasureSpec.EXACTLY));
        view.layout(0,0,800,1700);
        Bitmap b=Bitmap.createBitmap(800,1700,Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(b));
        try(FileOutputStream out=new FileOutputStream("qa-"+name+".png")){
            Assert.assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));
        }
        b.recycle();
    }
    private void collect(View v,java.util.Set<String> digits){
        if(v instanceof android.widget.TextView){
            String value=((android.widget.TextView)v).getText().toString();
            if(value.matches("[0-9]"))digits.add(value);
        }
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++)collect(group.getChildAt(i),digits);
        }
    }
    @Test public void screens()throws Exception{
        MainActivity a=Robolectric.buildActivity(MainActivity.class).create().get();
        capture(a.findViewById(android.R.id.content),"entry");
        Bloom bloom=new Bloom(a);bloom.t=3.2f;capture(bloom,"love");
        Prefs.put(a,"id","self");Prefs.put(a,"name","ورد");
        Prefs.put(a,"contacts",new JSONArray().put(new JSONObject().put("name","نور").put("id","peer")).toString());
        String[] texts={"مساء الورد","كيف كان يومك؟","صار أحلى لما حكينا","اشتقتلك"};
        for(int i=0;i<4;i++)EventStore.get(a).save(a,new JSONObject().put("type","chat").put("id","id"+i).put("from",i%2==0?"peer":"self").put("to",i%2==0?"self":"peer").put("status","read").put("media",i==2?"voice":"").put("duration",7).put("text",texts[i]).put("ts",System.currentTimeMillis()+i));
        EventStore.get(a).save(a,new JSONObject().put("type","story").put("id","first").put("from","self").put("to","peer").put("status","read").put("text","أوّل وردة من جنينتنا").put("expires",System.currentTimeMillis()+86400000L));
        for(int i=0;i<4;i++){a.tab=i;a.render();capture(a.root,"page"+i);}
        RealtimeService.activeCall="fixture-call";
        a.tab=2;a.render();capture(a.root,"active");RealtimeService.activeCall="";
        CallSession incoming=new CallSession(Robolectric.buildActivity(CallActivity.class).get());
        incoming.mode="incoming";incoming.name="نور";incoming.phone="peer";incoming.build();
        capture(incoming.screen.findViewById(android.R.id.content),"incoming");
        Prefs.put(a,"proof","fixture");
        a.welcome();capture(a.findViewById(android.R.id.content),"return");
        Prefs.put(a,"refresh","fixture");
        ChatActivity c=Robolectric.buildActivity(ChatActivity.class,new android.content.Intent(a,ChatActivity.class).putExtra("phone","peer").putExtra("name","نور")).create().get();
        Assert.assertNotNull(c.messages);
        capture(c.findViewById(android.R.id.content),"chat");
        View incomingRow=c.messages.findViewWithTag("id0"),outgoingRow=c.messages.findViewWithTag("id1");
        View received=((android.view.ViewGroup)incomingRow).getChildAt(0);
        View sent=((android.view.ViewGroup)outgoingRow).getChildAt(0);
        Assert.assertTrue(received.getLeft()<sent.getLeft());
        Assert.assertEquals(outgoingRow.getWidth(),sent.getRight());
        JSONObject source=EventStore.get(c).list(c,"peer","chat").get(0);
        Quote.choose(c,source);
        c.input.setText("مساء النور");c.input.setSelection(3);
        c.refresh();c.refresh();
        Assert.assertEquals(3,c.input.getSelectionStart());
        Assert.assertEquals("مساء النور",c.input.getText().toString());
        Assert.assertEquals(source.getString("id"),c.quoted.id);
        capture(c.findViewById(android.R.id.content),"reply");
        c.clearQuote();Assert.assertNull(c.quoted);
        Assert.assertTrue(c.scroll.getHeight()>700);
        Gate.show(a,false);
        java.util.Set<String> digits=new java.util.HashSet<>();
        collect(((android.app.Dialog)a.getWindow().getDecorView().getTag(R.id.gate)).findViewById(android.R.id.content),digits);
        Assert.assertEquals(10,digits.size());
        View decor=c.getWindow().getDecorView();
        for(int i=0;i<2;i++){
            Bloom.show(c);
            android.view.ViewGroup parent=(android.view.ViewGroup)decor;
            View top=parent.getChildAt(parent.getChildCount()-1);
            Assert.assertTrue(top instanceof Bloom);
            top.performClick();
            Assert.assertNull(top.getParent());
        }
        capture(((android.app.Dialog)a.getWindow().getDecorView().getTag(R.id.gate)).findViewById(android.R.id.content),"pin");
    }
}
