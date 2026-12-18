import importlib.util
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("render", Path(__file__).with_name("render.py"))
render = importlib.util.module_from_spec(spec)
spec.loader.exec_module(render)

class ProductionTests(unittest.TestCase):
    def test_multilingual_split(self):
        self.assertEqual(render.split_script("Hello world. आसमान नीला है।\nNamaste dost!"),
                         ["Hello world.", "आसमान नीला है।", "Namaste dost!"])
    def test_limits(self):
        for text in ("", "x "*12001):
            with self.assertRaises(ValueError):
                render.split_script(text)
    def test_srt(self):
        self.assertEqual(render.make_srt(["One","Two"],[1.5,2]),
                         "1\n00:00:00,000 --> 00:00:01,500\nOne\n\n2\n00:00:01,500 --> 00:00:03,500\nTwo\n")
    def test_workflow(self):
        source={"a":{"text":"Scene: __PROMPT__","seed":"__SEED__"}}
        result=render.fill_workflow(source,"Test",42)
        self.assertEqual(result["a"],{"text":"Scene: Test","seed":42})
        self.assertEqual(source["a"]["seed"],"__SEED__")
    @unittest.skipUnless(shutil.which("ffmpeg") and shutil.which("ffprobe"),"requires FFmpeg")
    def test_mp4(self):
        with tempfile.TemporaryDirectory() as folder:
            p=Path(folder)
            script=p/"script.txt"
            script.write_text("Hello world.\nA second scene.",encoding="utf-8")
            out=p/"out"
            render.main([str(script),"--out",str(out),"--size","360"])
            info=subprocess.check_output(["ffprobe","-v","error","-show_streams","-of","json",str(out/"video.mp4")],text=True)
            streams=json.loads(info)["streams"]
            video=next(s for s in streams if s["codec_type"]=="video")
            self.assertEqual((video["width"],video["height"]),(360,640))
            self.assertEqual(video["codec_name"],"h264")
            self.assertTrue(any(s["codec_type"]=="audio" for s in streams))
            self.assertEqual(len(json.loads((out/"project.json").read_text())["scenes"]),2)
            self.assertIn("A second scene.",(out/"captions.srt").read_text())
    @unittest.skipUnless(shutil.which("ffmpeg") and shutil.which("ffprobe"),"requires FFmpeg")
    def test_imported_image(self):
        with tempfile.TemporaryDirectory() as folder:
            p=Path(folder); script=p/"script.txt"; script.write_text("Hello world.")
            images=p/"images"; images.mkdir()
            subprocess.run(["ffmpeg","-v","error","-f","lavfi","-i","color=blue:s=360x640","-frames:v","1","-threads","1",str(images/"01.png")],check=True)
            render.main([str(script),"--out",str(p/"out"),"--size","360","--images",str(images)])
            self.assertGreater((p/"out"/"video.mp4").stat().st_size,1000)

if __name__ == "__main__":
    unittest.main()
