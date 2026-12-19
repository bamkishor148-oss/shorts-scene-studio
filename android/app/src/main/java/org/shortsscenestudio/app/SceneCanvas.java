package org.shortsscenestudio.app;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;

public final class SceneCanvas extends View {
    private List<ScenePlanner.Scene> scenes=Collections.emptyList();
    private int time=0;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[][] COLORS={{0xff10203a,0xff426aa1,0xff80efcc},{0xff28152d,0xff854c77,0xffffb47f},{0xff102e30,0xff2d7777,0xffe6f69a},{0xff392417,0xffaa693c,0xffffdda0}};
    public SceneCanvas(Context c){super(c);setContentDescription("Vertical animated storyboard");}
    public void setScenes(List<ScenePlanner.Scene> value){scenes=value;seek(0);}
    public void seek(int ms){time=ms;invalidate();}
    @Override protected void onMeasure(int w,int h){int width=Math.min(MeasureSpec.getSize(w), (int)(300*getResources().getDisplayMetrics().density));setMeasuredDimension(width,Math.round(width*16f/9));}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);drawFrame(canvas,getWidth(),getHeight(),scenes,time,p);}
    private static void line(Canvas c,Paint p,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
    public static void drawFrame(Canvas c,int width,int height,List<ScenePlanner.Scene> scenes,int ms,Paint p){
        c.save();c.scale(width/720f,height/1280f);
        ScenePlanner.Scene s=scenes.isEmpty()?null:ScenePlanner.at(scenes,ms);
        int index=s==null?0:scenes.indexOf(s);
        float f=s==null?0:Math.max(0,Math.min(1,(ms-s.startMs)/(float)(s.endMs-s.startMs)));
        int[] colors=COLORS[index%COLORS.length];int accent=colors[2];
        p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,0,720,1280,colors[0],colors[1],Shader.TileMode.CLAMP));c.drawRect(0,0,720,1280,p);p.setShader(null);
        p.setColor(0x26ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
        for(int i=0;i<18;i++)c.drawCircle((i*137+f*45)%800-40,(i*193)%1200,20+(i%5)*17,p);
        p.setStyle(Paint.Style.FILL);p.setColor(0x33000000);c.drawOval(140,915,580,980,p);
        c.save();c.translate(360,700+(float)Math.sin(f*Math.PI*2)*15);c.scale(1+f*.07f,1+f*.07f);
        p.setColor(0xfff5f4ef);c.drawCircle(0,-180,99,p);
        p.setColor(0xff10131b);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(15);p.setStrokeCap(Paint.Cap.ROUND);c.drawCircle(0,-180,99,p);
        p.setStyle(Paint.Style.FILL);c.drawCircle(-29,-194,8,p);c.drawCircle(29,-194,8,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(6);c.drawArc(-25,-185,25,-148,0,180,false,p);
        p.setStyle(Paint.Style.FILL);p.setColor(accent);c.drawRoundRect(-61,-70,61,75,27,27,p);
        p.setStyle(Paint.Style.STROKE);p.setColor(0xff10131b);p.setStrokeWidth(15);c.drawRoundRect(-61,-70,61,75,27,27,p);
        float wave=(float)Math.sin(f*Math.PI*2)*50;
        line(c,p,-58,-48,-120,10);line(c,p,-120,10,-167,-40-wave);line(c,p,58,-48,125,-10);line(c,p,125,-10,166,-90+wave);line(c,p,-28,75,-58,180);line(c,p,-58,180,-98,180);line(c,p,28,75,58,180);line(c,p,58,180,98,180);c.restore();
        p.setStyle(Paint.Style.FILL);p.setColor(accent);c.drawRect(44,46,134,52,p);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(25);p.setTextAlign(Paint.Align.LEFT);c.drawText(s==null?"SHORTS SCENE STUDIO":"SCENE "+(index+1),44,89,p);
        p.setColor(0xe6090d15);c.drawRoundRect(26,130,694,365,20,20,p);
        p.setColor(Color.WHITE);p.setTextSize(43);p.setTextAlign(Paint.Align.CENTER);
        String[] words=(s==null?"Your story starts here.":s.text).split("\\s+");
        int active=s==null?0:ScenePlanner.activeWord(s,ms),begin=(active/6)*6;
        StringBuilder row=new StringBuilder();int y=188;
        for(int i=begin;i<Math.min(words.length,begin+6);i++){String candidate=row.length()==0?words[i]:row+" "+words[i];if(p.measureText(candidate)>620&&row.length()>0){c.drawText(row.toString(),360,y,p);y+=49;row.setLength(0);}if(row.length()>0)row.append(' ');row.append(words[i]);}
        if(row.length()>0){String value=row.toString();float old=p.getTextSize();if(p.measureText(value)>620)p.setTextSize(old*620/p.measureText(value));c.drawText(value,360,y,p);p.setTextSize(old);}
        if(s!=null){p.setColor(accent);p.setTextSize(26);String word=words[Math.min(active,words.length-1)];if(p.measureText(word)>620)p.setTextSize(26*620/p.measureText(word));c.drawText(word,360,340,p);}
        p.setTextSize(22);p.setColor(Color.WHITE);c.drawText("PROCEDURAL ANIMATION",360,1150,p);
        p.setColor(0x55ffffff);c.drawRect(44,1210,676,1216,p);p.setColor(accent);float progress=scenes.isEmpty()?0:Math.min(1,ms/(float)scenes.get(scenes.size()-1).endMs);c.drawRect(44,1210,44+632*progress,1216,p);c.restore();
    }
}
