package org.shortsscenestudio.app;

import java.util.*;
import java.util.regex.Pattern;

public final class ScenePlanner {
    private ScenePlanner() {}
    private static final Pattern BREAKS = Pattern.compile("\\n+|(?<=[.!?।])\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern WORDS = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    public static final class Scene {
        public final int startMs,endMs;
        public final String text,prompt;
        Scene(int a,int b,String t,String p){startMs=a;endMs=b;text=t;prompt=p;}
    }
    public static List<Scene> plan(String script,int seconds,String style){
        if(script==null || script.trim().isEmpty() || script.length()>12000) throw new IllegalArgumentException("Enter 1–12,000 characters.");
        if(seconds<3||seconds>180)throw new IllegalArgumentException("Duration must be 3–180 seconds.");
        if(!Arrays.asList("Stickman","Documentary","Science").contains(style))throw new IllegalArgumentException("Invalid style.");
        List<String> chunks=new ArrayList<>();
        for(String phrase:BREAKS.split(script.trim())){
            if(phrase.trim().isEmpty())continue;
            String[] words=WORDS.split(phrase.trim());
            for(int i=0;i<words.length;i+=10)chunks.add(String.join(" ",Arrays.copyOfRange(words,i,Math.min(i+10,words.length))));
        }
        if(chunks.isEmpty()||chunks.size()*500>seconds*1000)throw new IllegalArgumentException("Too much narration for this duration.");
        int total=seconds*1000, weight=0;
        for(String chunk:chunks)weight+=WORDS.split(chunk).length;
        int start=0,acc=0;
        List<Scene> scenes=new ArrayList<>();
        for(int i=0;i<chunks.size();i++){
            String t=chunks.get(i);acc+=WORDS.split(t).length;
            int end=(i+1)*500+(int)Math.round((total-chunks.size()*500)*(double)acc/weight);
            String p="Vertical 9:16, "+style+" cinematic illustration. Visualize: "+t+". Clear composition, no text, no watermark. Review factual details.";
            scenes.add(new Scene(start,end,t,p));start=end;
        }
        return Collections.unmodifiableList(scenes);
    }
    public static Scene at(List<Scene> scenes,int timeMs){
        if(scenes.isEmpty())throw new IllegalArgumentException("No scenes.");
        for(Scene s:scenes)if(timeMs<s.endMs)return s;
        return scenes.get(scenes.size()-1);
    }
    public static int activeWord(Scene s,int ms){
        int count=WORDS.split(s.text).length;
        double ratio=(ms-s.startMs)/(double)(s.endMs-s.startMs);
        return Math.min(count-1,Math.max(0,(int)Math.floor(ratio*count)));
    }
    public static String stamp(int ms){return String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",ms/3600000,(ms/60000)%60,(ms/1000)%60,ms%1000);}
    public static String srt(List<Scene> scenes){
        StringBuilder out=new StringBuilder();int i=1;
        for(Scene s:scenes)out.append(i++).append('\n').append(stamp(s.startMs)).append(" --> ").append(stamp(s.endMs)).append('\n').append(s.text).append("\n\n");
        return out.toString();
    }
    public static String storyboard(List<Scene> scenes){
        StringBuilder out=new StringBuilder("# Storyboard\n");int i=1;
        for(Scene s:scenes)out.append("\n## Scene ").append(i++).append(" | ").append(stamp(s.startMs)).append(" – ").append(stamp(s.endMs)).append("\n\n").append(s.text).append("\n\n").append(s.prompt).append('\n');
        return out.toString();
    }
}
