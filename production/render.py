"""Local, opt-in production pipeline for narrated vertical MP4s."""
import argparse
import json
import math
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import time
import urllib.request
import urllib.parse
import uuid

ROOT = Path(__file__).resolve().parents[1]

def run(args, **kw):
    return subprocess.run([str(a) for a in args], check=True, **kw)

def require(name):
    path = shutil.which(name)
    if not path:
        raise RuntimeError(f"Install {name} and ensure it is on PATH.")
    return path

def split_script(text):
    chunks = []
    for line in re.split(r"\n+|(?<=[.!?।])\s+", text.strip()):
        words = line.split()
        chunks.extend(" ".join(words[i:i+12]) for i in range(0, len(words), 12))
    if not chunks or len(chunks) > 60 or len(text) > 12000:
        raise ValueError("Enter narration containing 1–60 short scenes (max 12,000 characters).")
    return chunks

def make_prompt(line):
    return ("Vertical cinematic 3D-style educational illustration, detailed lighting, "
            "strong composition, consistent stylized characters, no captions or watermark. "
            "Illustrate this narration accurately: " + line)

def duration(audio):
    raw = run(["ffprobe", "-v", "error", "-show_entries", "format=duration",
               "-of", "default=noprint_wrappers=1:nokey=1", audio],
              capture_output=True, text=True).stdout
    seconds = float(raw)
    if not math.isfinite(seconds) or not 0 < seconds <= 180:
        raise ValueError("Invalid or excessive scene duration")
    return seconds

def stamp(ms):
    h, rem = divmod(ms, 3600000)
    m, rem = divmod(rem, 60000)
    s, milli = divmod(rem, 1000)
    return f"{h:02}:{m:02}:{s:02},{milli:03}"

def make_srt(lines, lengths):
    start = 0
    result = []
    for idx, (line, length) in enumerate(zip(lines, lengths), 1):
        end = start + round(length * 1000)
        result.append(f"{idx}\n{stamp(start)} --> {stamp(end)}\n{line}\n")
        start = end
    return "\n".join(result)

def synthesize(line, target, args):
    if args.voice == "piper":
        run([require("piper"), "--model", args.model, "--output_file", target],
            input=line + "\n", text=True, encoding="utf-8")
    elif args.voice == "espeak":
        run([require("espeak-ng"), "-v", args.language, "-s", "155", "-w", target, "--stdin"],
            input=line, text=True, encoding="utf-8")
    else:
        run(["ffmpeg", "-v", "error", "-y", "-f", "lavfi", "-i",
             "anullsrc=r=48000:cl=mono", "-t", str(max(1.5, len(line.split())/2.5)), target])

def local_api(base, endpoint, data=None, timeout=15):
    req = urllib.request.Request(base + endpoint,
        data=json.dumps(data).encode() if data is not None else None,
        headers={"Content-Type":"application/json"} if data is not None else {})
    with urllib.request.urlopen(req, timeout=timeout) as response:
        return json.load(response)

def fill_workflow(value, prompt, seed):
    if isinstance(value, dict):
        return {k: fill_workflow(v, prompt, seed) for k, v in value.items()}
    if isinstance(value, list):
        return [fill_workflow(v, prompt, seed) for v in value]
    if value == "__SEED__":
        return seed
    if isinstance(value, str):
        return value.replace("__PROMPT__", prompt)
    return value

def comfy_image(base, template, prompt, destination, timeout=300):
    if base not in ("http://127.0.0.1:8188", "http://localhost:8188"):
        raise ValueError("Use a local ComfyUI server on port 8188.")
    workflow = fill_workflow(template, prompt, uuid.uuid4().int % 2**32)
    response = local_api(base, "/prompt", {"prompt":workflow, "client_id":str(uuid.uuid4())})
    prompt_id = response["prompt_id"]
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        history = local_api(base, "/history/" + urllib.parse.quote(prompt_id, safe=""))
        if prompt_id in history:
            entry = history[prompt_id]
            if entry.get("status",{}).get("status_str") == "error":
                raise RuntimeError("ComfyUI reported a generation error.")
            for output in entry.get("outputs",{}).values():
                for image in output.get("images",[]):
                    query = urllib.parse.urlencode({k:image.get(k,"") for k in ("filename","subfolder","type")})
                    with urllib.request.urlopen(base + "/view?" + query, timeout=30) as r:
                        payload = r.read(32*1024*1024 + 1)
                    if len(payload) > 32*1024*1024:
                        raise RuntimeError("Generated image exceeds 32 MB.")
                    destination.write_bytes(payload)
                    return destination
            raise RuntimeError("ComfyUI workflow produced no images. Include a SaveImage node.")
        time.sleep(1)
    raise TimeoutError("ComfyUI image generation timed out.")

def render_scene(audio, image, seconds, out, i, resolution):
    w, h = resolution
    colors = ("0x192A47","0x382447","0x133B40","0x543020")
    frames = max(1, math.ceil(seconds*30))
    if image:
        inputs = ["-i", image]
        # Ken Burns camera move on a still; not generated video motion.
        vf = (f"scale={w*2}:{h*2}:force_original_aspect_ratio=increase,"
              f"crop={w*2}:{h*2},zoompan=z='min(zoom+0.001,1.12)':"
              f"x='iw/2-iw/zoom/2':y='ih/2-ih/zoom/2':d={frames}:s={w}x{h}:fps=30")
    else:
        inputs = ["-f","lavfi","-i",f"color=c={colors[i%4]}:s={w}x{h}:r=30"]
        vf = (f"drawbox=x={w//10}:y={h//9}:w={w*8//10}:h={h//3}:color=white@0.12:t=3,"
              f"drawbox=x={w//10}:y={h*4//5}:w={w*8//10}:h={h//60}:color=0x80EFCC:t=fill")
    run(["ffmpeg","-v","error","-y","-filter_threads","1",*inputs,"-i",audio,
         "-map","0:v:0","-map","1:a:0","-vf",vf,"-af","apad","-t",f"{frames/30:.6f}",
         "-c:v","libx264","-preset","veryfast","-crf","20","-pix_fmt","yuv420p","-threads","2",
         "-c:a","aac","-ar","48000","-ac","2","-movflags","+faststart",out])
    return frames/30

def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("script", type=Path)
    parser.add_argument("--out", type=Path, default=Path("production-output"))
    parser.add_argument("--voice", choices=("piper","espeak","silent"), default="silent")
    parser.add_argument("--model", type=Path, help="Local Piper .onnx voice model")
    parser.add_argument("--language", default="en", help="espeak-ng language code, e.g. hi")
    parser.add_argument("--images", type=Path, help="Scene stills named 01.png, 02.jpg, etc.")
    parser.add_argument("--comfy-workflow", type=Path, help="Trusted ComfyUI API workflow JSON with __PROMPT__")
    parser.add_argument("--comfy-url", default="http://127.0.0.1:8188")
    parser.add_argument("--size", choices=("720","1080","360"), default="720")
    args = parser.parse_args(argv)
    require("ffmpeg"); require("ffprobe")
    if args.voice == "piper" and (not args.model or not args.model.is_file()):
        parser.error("--voice piper requires a local --model .onnx file and its config.")
    if args.images and args.comfy_workflow:
        parser.error("Choose imported images OR a ComfyUI workflow.")
    template = None
    if args.comfy_workflow:
        raw = args.comfy_workflow.read_text(encoding="utf-8")
        if "__PROMPT__" not in raw:
            parser.error("Workflow must contain __PROMPT__ in the positive prompt.")
        template = json.loads(raw)
    lines = split_script(args.script.read_text(encoding="utf-8"))
    if args.out.exists():
        parser.error("Output folder already exists; choose a new one.")
    w = int(args.size); h = w*16//9
    # 1080, 720, 360 all yield integer, even 9:16 dimensions.
    args.out.mkdir(parents=True)
    lengths = []
    scenes = []
    with tempfile.TemporaryDirectory(prefix="sss-render-") as tmp:
        tmp = Path(tmp)
        for i,line in enumerate(lines,1):
            print(f"Scene {i}/{len(lines)}",flush=True)
            audio=tmp/f"audio-{i}.wav"
            synthesize(line,audio,args)
            seconds=duration(audio)
            image=None
            if template:
                image=comfy_image(args.comfy_url,template,make_prompt(line),tmp/f"image-{i}.png")
            elif args.images:
                image=next((args.images/f"{i:02}.{ext}" for ext in ("png","jpg","jpeg","webp") if (args.images/f"{i:02}.{ext}").is_file()),None)
                if image is None:
                    raise FileNotFoundError(f"Missing image for scene {i}")
            clip=tmp/f"clip-{i}.mp4"
            lengths.append(render_scene(audio,image,seconds,clip,i,(w,h)))
            scenes.append({"id":i,"narration":line,"prompt":make_prompt(line),"seconds":lengths[-1]})
        listing=tmp/"concat.txt"
        listing.write_text("".join(f"file 'clip-{i}.mp4'\n" for i in range(1,len(lines)+1)),encoding="utf-8")
        run(["ffmpeg","-v","error","-y","-f","concat","-safe","1","-i",listing,
             "-c","copy","-movflags","+faststart",args.out/"video.mp4"])
    (args.out/"captions.srt").write_text(make_srt(lines,lengths),encoding="utf-8")
    (args.out/"project.json").write_text(json.dumps({"scenes":scenes,"voice":args.voice,"size":[w,h]},ensure_ascii=False,indent=2),encoding="utf-8")
    print("Finished:",args.out/"video.mp4")

if __name__ == "__main__":
    main()
