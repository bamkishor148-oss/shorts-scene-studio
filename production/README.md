# Production mode (V4 experimental)

Turn narration into a vertical H.264 MP4, separate SRT captions and a JSON scene manifest in one command. This local Python utility requires Python 3.10+, FFmpeg and ffprobe. No Python packages or paid API keys are required for the silent/imported-image mode.

```sh
python production/render.py examples/narration.txt --out demo
```

The default is a **silent** video with simple geometric background placeholders, not a generated animation. Add visual assets or a supported voice backend:

```sh
python production/render.py examples/narration.txt --voice espeak --language hi --out narrated
python production/render.py examples/narration.txt --voice piper --model /path/to/voice.onnx --images ./scene-stills --out final
```

Install eSpeak NG or Piper separately; Piper needs a matching local voice model and configuration. Voice quality and language support depend on the installed voice. Scene timing follows each generated audio file, while caption alignment is scene-level. Scene stills must be named 01.png, 02.jpg, etc. Imported stills get a slow camera move.

## Optional local AI still generation

Install and start ComfyUI with a compatible image model, then export your own trusted workflow in API format. Set the positive text prompt to `__PROMPT__` and optionally a sampler seed to the string `__SEED__`. Include a SaveImage node.

```sh
python production/render.py examples/narration.txt --voice piper --model /path/to/voice.onnx --comfy-workflow workflow-api.json --out ai-video
```

The tool submits each scene to your own local ComfyUI instance on port 8188, retrieves its still image, and adds a pan/zoom effect. This is **AI still-image generation, not AI-generated video motion or true 3D rendering**. The ComfyUI and Piper integrations require separate installations and have not been end-to-end tested in this repository. Only load trusted models/workflows; review generated media and obtain relevant rights before publishing. Hardware and model licenses determine availability and cost.

## Outputs

- `video.mp4`: 30 fps H.264/AAC vertical video (720 × 1280 by default; 1080 or 360 width selectable).
- `captions.srt`: import into an editor; captions are not burned into this MP4.
- `project.json`: scene prompts, narration and estimated output durations.

To avoid overwriting existing work, choose a new output folder on each run. If a render fails, remove its partial output folder or use a different folder. Rendering is synchronous, local and may take substantial time.

## Tests

```sh
python -m unittest discover -s production -p 'test_*.py' -v
```
