'use strict';
(() => {
  const root=document.querySelector('main header');
  const panel=document.createElement('section');
  panel.className='panel';
  panel.innerHTML='<h2>04 / Production shortcuts</h2><p>Quick browser workflow. For a narrated H.264 MP4 using local AI stills or installed voice models, see the <a href="https://github.com/bamkishor148-oss/shorts-scene-studio/tree/main/production" style="color:var(--mint)">desktop production guide</a>.</p><label for="speechVoice">Preview narration voice</label><select id="speechVoice"><option value="">System default</option></select><div><button id="speakPreview" class="alt">Listen to script</button><button id="stopSpeech" class="alt">Stop voice</button><button id="quickExport">Build + export rough cut</button></div><small id="voiceStatus" aria-live="polite">Speech preview uses installed browser/system voices. It is not included in browser video recordings; import audio or use desktop production mode to export narration.</small>';
  root.after(panel);
  const $=id=>document.getElementById(id);
  const synth=window.speechSynthesis;
  const supported=!!(synth && window.SpeechSynthesisUtterance);
  if(supported){
    const refresh=()=>{
      const sel=$('speechVoice'),prev=sel.value;
      sel.replaceChildren(new Option('System default',''));
      for(const v of synth.getVoices())sel.add(new Option(v.name+' · '+v.lang,v.voiceURI));
      if(Array.from(sel.options).some(o=>o.value===prev))sel.value=prev;
    };
    refresh();synth.addEventListener('voiceschanged',refresh);
    $('speakPreview').onclick=()=>{
      const text=$('script').value.trim();
      if(!text){$('voiceStatus').textContent='Enter a narration first.';return;}
      if($('generate').disabled){$('voiceStatus').textContent='Stop the current video preview or export first.';return;}
      synth.cancel();
      const utterance=new SpeechSynthesisUtterance(text),selected=synth.getVoices().find(v=>v.voiceURI===$('speechVoice').value);
      if(selected)utterance.voice=selected;
      else utterance.lang=/[\u0900-\u097F]/.test(text)?'hi-IN':'en-IN';
      utterance.rate=0.95;
      utterance.onend=()=>{$('voiceStatus').textContent='Narration preview finished.';};
      utterance.onerror=e=>{$('voiceStatus').textContent='Voice preview: '+e.error;};
      $('voiceStatus').textContent='Playing system narration preview…';synth.speak(utterance);
    };
    $('stopSpeech').onclick=()=>synth.cancel();
    for(const id of ['play','render'])$(id).addEventListener('click',()=>synth.cancel());
  }else{
    $('speakPreview').disabled=true;$('stopSpeech').disabled=true;$('speechVoice').disabled=true;
    $('voiceStatus').textContent='System speech synthesis is not available in this browser.';
  }
  $('quickExport').onclick=()=>{
    if($('generate').disabled)return;
    if(supported)synth.cancel();
    $('generate').click();
    if(!$('error').textContent&&!$('render').disabled)$('render').click();
  };
})();
