(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.Studio=api;})(typeof globalThis!=='undefined'?globalThis:this,function(){
'use strict';
const styles={stickman:'Expressive 2D stickman with white round head, dark outlines, simple clothes; stylized 3D environment',documentary:'Cinematic documentary composition, natural textures, realistic lighting',science:'Scientific 3D explanatory visualization, clear visual metaphor, accurate scale when possible'};
const shots=['Slow push-in','Gentle tracking shot','Wide establishing shot','Macro detail','Controlled orbit'];
function plan(script,seconds=35,style='stickman',character='White round head, dark shirt'){
 if(typeof script!=='string'||!script.trim())throw Error('Enter a narration first.');
 if(!Number.isFinite(seconds)||seconds<3||seconds>180)throw Error('Duration must be 3–180 seconds.');
 if(!Object.hasOwn(styles,style))throw Error('Unknown visual style.');
 const total=Math.round(seconds*1000),chunks=script.trim().split(/\n+|(?<=[.!?।])\s+/u).flatMap(s=>{const w=s.trim().split(/\s+/u).filter(Boolean);return Array.from({length:Math.ceil(w.length/10)},(_,i)=>w.slice(i*10,i*10+10).join(' '));});
 if(chunks.length*500>total)throw Error('Too much narration for this duration.');
 const weights=chunks.map(s=>s.split(/\s+/u).length),sum=weights.reduce((a,b)=>a+b,0);let start=0,acc=0;
 const scenes=chunks.map((narration,i)=>{acc+=weights[i];const end=(i+1)*500+Math.round((total-chunks.length*500)*acc/sum),shot=shots[i%shots.length];const scene={id:i+1,startMs:start,endMs:end,narration,shot,prompt:`Vertical 9:16. ${styles[style]}. ${style==='stickman'?'Character continuity: '+character+'. ':''}Illustrate: ${narration}. ${shot}. Clean silhouette, no text, no watermark. Do not invent factual details.`};start=end;return scene;});
 return {version:'2.0.0',durationMs:total,aspectRatio:'9:16',style,character,scenes};
}
function stamp(ms){const n=Math.round(ms);return [Math.floor(n/3600000),Math.floor(n/60000)%60,Math.floor(n/1000)%60].map(x=>String(x).padStart(2,'0')).join(':')+','+String(n%1000).padStart(3,'0');}
function srt(p){return p.scenes.map(s=>`${s.id}\n${stamp(s.startMs)} --> ${stamp(s.endMs)}\n${s.narration}`).join('\n\n')+'\n';}
function markdown(p){return '# Storyboard\n\n'+p.scenes.map(s=>`## Scene ${s.id} · ${stamp(s.startMs)} – ${stamp(s.endMs)}\n\n${s.narration}\n\n${s.prompt}`).join('\n\n');}
function sceneAt(p,ms){return p.scenes.find(s=>ms<s.endMs)||p.scenes.at(-1);}
return {plan,stamp,srt,markdown,sceneAt};});
