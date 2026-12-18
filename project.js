(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.Project=api;})(globalThis,function(){
'use strict';
const styles=['stickman','documentary','science'];
function validate(input){
 if(!input||typeof input!=='object'||!Number.isInteger(input.durationMs)||input.durationMs<3000||input.durationMs>180000||!styles.includes(input.style)||!Array.isArray(input.scenes)||!input.scenes.length||input.scenes.length>360)throw Error('Invalid project metadata.');
 const p={version:'3.0.0',durationMs:input.durationMs,aspectRatio:'9:16',style:input.style,character:String(input.character||'').slice(0,500),scenes:[]};let start=0;
 for(const [i,s] of input.scenes.entries()){
 if(!s||s.startMs!==start||!Number.isInteger(s.endMs)||s.endMs-start<500||s.endMs>p.durationMs||typeof s.narration!=='string'||!s.narration.trim()||s.narration.length>1000||typeof s.prompt!=='string'||s.prompt.length>10000||typeof s.shot!=='string'||s.shot.length>200)throw Error('Invalid scene '+(i+1)+'.');
 p.scenes.push({id:i+1,startMs:start,endMs:s.endMs,narration:s.narration,shot:s.shot,prompt:s.prompt});start=s.endMs;
 }if(start!==p.durationMs)throw Error('Timeline must cover the full duration.');return p;
}
function boundary(p,i,ms){const next=validate(p);if(!Number.isInteger(i)||i<0||i>=next.scenes.length-1||!Number.isInteger(ms)||ms<next.scenes[i].startMs+500||ms>next.scenes[i+1].endMs-500)throw Error('Boundary must leave at least 0.5 seconds on both scenes.');next.scenes[i].endMs=ms;next.scenes[i+1].startMs=ms;return next;}
function merge(p,i){const n=validate(p);if(!Number.isInteger(i)||i<0||i>=n.scenes.length-1)throw Error('Choose a scene with a following scene.');const a=n.scenes[i],b=n.scenes[i+1];a.endMs=b.endMs;a.narration+=' '+b.narration;a.prompt+='\n'+b.prompt;n.scenes.splice(i+1,1);return validate(n);}
function split(p,i){const n=validate(p),s=n.scenes[i];if(!s||s.endMs-s.startMs<1000)throw Error('Scene needs at least 1 second.');const w=s.narration.trim().split(/\s+/u);if(w.length<2)throw Error('Scene needs at least two words.');const k=Math.ceil(w.length/2),end=s.endMs,middle=Math.round((s.startMs+end)/2);const a=w.slice(0,k).join(' '),b=w.slice(k).join(' ');s.narration=a;s.endMs=middle;n.scenes.splice(i+1,0,{...s,startMs:middle,endMs:end,narration:b});return validate(n);}
function activeWord(scene,ms){const words=scene.narration.trim().split(/\s+/u);const ratio=Math.min(0.999999,Math.max(0,(ms-scene.startMs)/(scene.endMs-scene.startMs)));return Math.floor(ratio*words.length);}
function vtt(p){const stamp=ms=>new Date(ms).toISOString().slice(11,23);return 'WEBVTT\n\n'+validate(p).scenes.map(s=>`${stamp(s.startMs)} --> ${stamp(s.endMs)}\n${s.narration.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/\n+/g,' ')}`).join('\n\n')+'\n';}
return {validate,boundary,merge,split,activeWord,vtt};});
