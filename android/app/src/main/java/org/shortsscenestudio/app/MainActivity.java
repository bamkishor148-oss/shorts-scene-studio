package org.shortsscenestudio.app;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int SAVE_SRT=10,SAVE_MD=11,SAVE_VIDEO=12,SAVE_VOICE=13;
    private EditText script,duration;private Spinner style,language,resolution;
    private TextView status,storyboard;private SeekBar seek;private SceneCanvas preview;
    private Button play,stop,srt,md,voice,video,build,speak;
    private List<ScenePlanner.Scene> scenes=Collections.emptyList();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextToSpeech tts;private boolean ttsReady,playing,busy,destroyed;private long epoch;private int startMs;private File voiceFile;private Uri voiceTarget;
    private volatile boolean cancelRender;
    private final Runnable tick=new Runnable(){public void run(){if(!playing||destroyed)return;int end=total();int ms=(int)Math.min(end,startMs+SystemClock.uptimeMillis()-epoch);seek.setProgress(ms);preview.seek(ms);if(ms<end)handler.postDelayed(this,33);else stopPreview();}};
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String t){TextView v=new TextView(this);v.setText(t);v.setTextSize(14);v.setTextColor(0xffbdc9df);return v;}
    private Button button(String t,Runnable action){Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setOnClickListener(v->action.run());b.setBackgroundTintList(ColorStateList.valueOf(0xff80efcc));b.setTextColor(0xff102820);return b;}
    private Spinner select(String... values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);return s;}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(28),dp(16),dp(28));root.setBackgroundColor(0xff101522);scroll.addView(root);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars());v.setPadding(dp(16)+bars.left,dp(20)+bars.top,dp(16)+bars.right,dp(20)+bars.bottom);return insets;});
        TextView title=label("SHORTS SCENE STUDIO  /  05");title.setTextColor(0xff80efcc);title.setTextSize(23);root.addView(title);root.addView(label("Local-first Android creator toolkit • Java • Alpha"));
        root.addView(label("Narration / English, Hindi, Hinglish"));script=new EditText(this);script.setGravity(Gravity.TOP);script.setMinLines(5);script.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);script.setHint("Paste a script or try the example");root.addView(script);script.setText(getPreferences(MODE_PRIVATE).getString("draft",""));
        root.addView(button("Try example",()->script.setText("Kya aapne kabhi socha hai ki aasman neela kyun dikhta hai? Hawa ke molecules neeli roshni ko zyada bikherte hain. Isi wajah se aasman neela dikhta hai.")));
        root.addView(label("Duration (3–180 seconds)"));duration=new EditText(this);duration.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);duration.setText("35");root.addView(duration);
        root.addView(label("Visual prompt preset"));style=select("Stickman","Documentary","Science");root.addView(style);
        root.addView(label("Voice language (device TTS)"));language=select("Hindi","English (India)","English (US)");root.addView(language);
        build=button("Build scene plan",this::build);root.addView(build);
        preview=new SceneCanvas(this);LinearLayout.LayoutParams centered=new LinearLayout.LayoutParams(-1,-2);centered.gravity=Gravity.CENTER_HORIZONTAL;root.addView(preview,centered);
        seek=new SeekBar(this);seek.setMax(1);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){if(user){stopPreview();preview.seek(p);}}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});root.addView(seek);
        LinearLayout buttons=new LinearLayout(this);play=button("Play preview",this::play);stop=button("Stop / cancel",()->{stopPreview();if(tts!=null)tts.stop();cancelRender=true;});buttons.addView(play,new LinearLayout.LayoutParams(0,-2,1));buttons.addView(stop,new LinearLayout.LayoutParams(0,-2,1));root.addView(buttons);
        speak=button("Listen to narration",this::speak);root.addView(speak);voice=button("Save narration WAV",()->choose(SAVE_VOICE,"audio/wav","narration.wav"));root.addView(voice);
        root.addView(label("Silent MP4 export resolution"));resolution=select("360 × 640","720 × 1280","1080 × 1920");root.addView(resolution);video=button("Export animated MP4 (silent)",()->choose(SAVE_VIDEO,"video/mp4","shorts.mp4"));root.addView(video);
        srt=button("Save SRT subtitles",()->choose(SAVE_SRT,"text/plain","captions.srt"));root.addView(srt);md=button("Save storyboard",()->choose(SAVE_MD,"text/markdown","storyboard.md"));root.addView(md);
        status=label("Build a scene plan to begin.");status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);root.addView(status);
        storyboard=label("");storyboard.setTextIsSelectable(true);root.addView(storyboard);root.addView(label("Preview is procedural 2D. Voice and MP4 are separate exports. Subtitle timing is estimated; device voices and encoder support vary."));setContentView(scroll);
        tts=new TextToSpeech(this,result->handler.post(()->{if(destroyed)return;ttsReady=result==TextToSpeech.SUCCESS;controls();}));controls();
    }
    private int total(){return scenes.isEmpty()?0:scenes.get(scenes.size()-1).endMs;}
    private void controls(){if(destroyed)return;boolean ready=!scenes.isEmpty()&&!busy;build.setEnabled(!busy);play.setEnabled(ready);seek.setEnabled(ready);video.setEnabled(ready);srt.setEnabled(ready);md.setEnabled(ready);speak.setEnabled(ttsReady&&!busy);voice.setEnabled(ttsReady&&!busy);}
    private void report(String message){if(!destroyed)status.setText(message);}
    private void build(){stopPreview();try{List<ScenePlanner.Scene> p=ScenePlanner.plan(script.getText().toString(),Integer.parseInt(duration.getText().toString()),style.getSelectedItem().toString());scenes=p;preview.setScenes(p);seek.setMax(total());seek.setProgress(0);storyboard.setText(ScenePlanner.storyboard(p));getPreferences(MODE_PRIVATE).edit().putString("draft",script.getText().toString()).apply();report(p.size()+" scenes • "+total()/1000+" seconds • Ready");controls();}catch(Exception e){report("Could not build: "+e.getMessage());}}
    private void play(){if(scenes.isEmpty()||busy)return;if(tts!=null)tts.stop();stopPreview();startMs=seek.getProgress()>=total()?0:seek.getProgress();epoch=SystemClock.uptimeMillis();playing=true;handler.post(tick);}
    private void stopPreview(){playing=false;handler.removeCallbacks(tick);}
    private boolean setVoice(){if(!ttsReady){report("Device TTS is not ready.");return false;}Locale locale=language.getSelectedItemPosition()==0?Locale.forLanguageTag("hi-IN"):language.getSelectedItemPosition()==1?Locale.forLanguageTag("en-IN"):Locale.US;int r=tts.setLanguage(locale);if(r==TextToSpeech.LANG_MISSING_DATA||r==TextToSpeech.LANG_NOT_SUPPORTED){report("Install this voice language in Android text-to-speech settings.");return false;}tts.setSpeechRate(.95f);return true;}
    private String narration(){String s=script.getText().toString().trim();if(s.isEmpty()||s.length()>TextToSpeech.getMaxSpeechInputLength())throw new IllegalArgumentException("Enter a shorter narration for device speech.");return s;}
    private void speak(){stopPreview();try{if(!setVoice())return;int result=tts.speak(narration(),TextToSpeech.QUEUE_FLUSH,null,"preview");report(result==TextToSpeech.SUCCESS?"Speaking narration using device TTS…":"Voice preview failed.");}catch(Exception e){report(e.getMessage());}}
    private void choose(int code,String type,String name){if(busy)return;stopPreview();Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE,name);try{startActivityForResult(i,code);}catch(Exception e){report("No compatible file picker available.");}}
    private void copy(File file,Uri uri)throws IOException{try(InputStream in=new FileInputStream(file);OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("Cannot open destination.");byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}}
    @Override protected void onActivityResult(int code,int result,Intent data){super.onActivityResult(code,result,data);if(result!=RESULT_OK||data==null||data.getData()==null||busy)return;Uri uri=data.getData();
        if(code==SAVE_VOICE){saveVoice(uri);return;}
        if(code==SAVE_SRT||code==SAVE_MD){try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("Cannot open destination.");out.write((code==SAVE_SRT?ScenePlanner.srt(scenes):ScenePlanner.storyboard(scenes)).getBytes(StandardCharsets.UTF_8));report("File saved.");}catch(Exception e){report("Export failed: "+e.getMessage());}return;}
        if(code==SAVE_VIDEO){List<ScenePlanner.Scene> snapshot=scenes;int w=new int[]{360,720,1080}[resolution.getSelectedItemPosition()];busy=true;cancelRender=false;controls();report("Rendering silent MP4. Keep app open.");worker.execute(()->{File temp=null;try{temp=File.createTempFile("shorts-", ".mp4",getCacheDir());VideoExporter.export(snapshot,w,temp,()->cancelRender,percent->handler.post(()->report("Rendering "+percent+"%")));if(cancelRender)throw new IOException("Cancelled");copy(temp,uri);handler.post(()->report("MP4 saved. Voice can be exported separately."));}catch(Exception e){handler.post(()->report("Video export failed: "+e.getMessage()));}finally{if(temp!=null)temp.delete();handler.post(()->{busy=false;controls();});}});}
    }
    private void saveVoice(Uri uri){try{if(!setVoice())return;String text=narration();voiceFile=File.createTempFile("narration-",".wav",getCacheDir());voiceTarget=uri;busy=true;controls();report("Generating narration…");tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){public void onStart(String id){}public void onDone(String id){if(!"save".equals(id))return;handler.post(()->{if(destroyed)return;File f=voiceFile;Uri target=voiceTarget;voiceFile=null;worker.execute(()->{try{copy(f,target);handler.post(()->report("Narration WAV saved."));}catch(Exception e){handler.post(()->report("Voice save failed: "+e.getMessage()));}finally{f.delete();handler.post(()->{busy=false;controls();});}});});}public void onError(String id){if("save".equals(id))handler.post(()->voiceFailed("Voice synthesis failed."));}public void onStop(String id,boolean interrupted){if("save".equals(id))handler.post(()->voiceFailed("Voice synthesis cancelled."));}});if(tts.synthesizeToFile(text,new Bundle(),voiceFile,"save")!=TextToSpeech.SUCCESS)voiceFailed("Voice synthesis could not start.");}catch(Exception e){voiceFailed(e.getMessage());}}
    private void voiceFailed(String message){if(voiceFile!=null){voiceFile.delete();voiceFile=null;}busy=false;controls();report(message);}
    @Override protected void onPause(){super.onPause();stopPreview();if(!busy&&tts!=null)tts.stop();getPreferences(MODE_PRIVATE).edit().putString("draft",script.getText().toString()).apply();}
    @Override protected void onDestroy(){destroyed=true;cancelRender=true;handler.removeCallbacksAndMessages(null);if(tts!=null){tts.stop();tts.shutdown();}if(voiceFile!=null)voiceFile.delete();worker.shutdown();super.onDestroy();}
}
