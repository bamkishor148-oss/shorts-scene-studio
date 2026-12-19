# Shorts Scene Studio 4

Local-first, open-source pre-production and animated rough-cut studio for short-form video. Built in plain HTML, CSS and JavaScript with no runtime dependencies or API keys.

## What it does
- Split English, Hindi or Hinglish narration into caption-sized scenes with estimated word-weighted timing.
- Create editable cinematic prompts and camera directions with character continuity.
- Preview a procedural 720×1280 animated stickman rough cut with captions and timeline seeking.
- Load a local voiceover and use its duration for the scene plan.
- Record the canvas and optional voiceover to a video file using the browser's MediaRecorder (format depends on browser support).
- Export SRT, JSON and Markdown storyboards.

## Quick start
Open `index.html` in a modern browser, keeping `engine.js` and `app.js` in the same directory. Or run `python -m http.server 8000` and visit http://localhost:8000. Paste a script, build a scene plan, preview, then export. Keep the browser visible while recording. A desktop Chromium browser is recommended for recording.

## Tests
Run `node --test test.cjs` (Node 20+). No dependencies to install. GitHub Actions runs the same tests on pushes and pull requests.

## Limitations
Scene timing is estimated, not speech recognition. The animation is procedural 2D, not generated 3D footage. Visual styles and character settings affect prompts, not the preview character. Recording is real-time and depends on browser support; a stopped export can contain only the portion recorded. No cloud service, telemetry, AI model or automatic publishing is included.

## Roadmap
- Editable scene timing and per-scene visual assets
- Optional speech alignment and rendering adapters
- Accessibility and mobile performance improvements
- Localization and community-authored animation templates

## Contributing
Open an issue describing a reproducible problem or proposed feature. For a pull request, explain the change, include tests where applicable and run the test suite. Never commit API keys or personal media.

MIT License.

## Version 3.0: timeline and reusable projects
- Edit scene text and prompts, move boundaries, split and merge scenes, and jump to a scene.
- Save an editable JSON project or restore a browser-local draft. Drafts contain text only; voiceover must be reselected. Use Clear local draft to remove saved text.
- Preview estimated word-highlight captions in six-word groups; manual timing adjustments are available. This is not automatic speech alignment.
- Export WebVTT in addition to SRT, JSON and Markdown.
- Command-line batch integration (one narration per invocation):

```sh
node cli.cjs examples/narration.txt 35 my-output stickman
```

Use a fresh output folder; existing files are not overwritten. CLI output includes project JSON, SRT, VTT and Markdown, not rendered video.

### Verification
Run `node --test test.cjs`. The test suite exercises the planning and project-editing engines. Browser playback, storage and media recording require manual testing on the target device; automated engine tests do not establish that they work on every browser.

### Publish on GitHub Pages
Upload extracted files (not the ZIP) to the repository root; in Settings > Pages choose Deploy from a branch, main, / (root). Do not upload private narration or API keys.

## V4 production mode (experimental)

- Browser system voice preview and build + export shortcut.
- [Desktop production guide](production/README.md): local H.264 MP4 export, optional Piper/eSpeak narration and ComfyUI still generation.
- AI stills receive camera motion; this is not true generative 3D video. External models are separately installed and optional.
- Browser speech preview is not included in recordings; import an audio file or use desktop production mode for narrated video.

## V5 Android companion (alpha)

Native Java scene planning, procedural animation, device TTS preview and WAV export, subtitle/storyboard export, and experimental silent MP4 encoding. See [Android build instructions](android/README.md). The web and Python production workflows remain available. Audio muxing, AI motion generation and real-device verification are pending.
