import contextlib
import io
import json
from pathlib import Path
import tempfile
import unittest
import repodoctor as r

class AuditTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.root=Path(self.tmp.name)
    def tearDown(self):
        self.tmp.cleanup()
    def write(self,name,text="example"):
        p=self.root/name
        p.parent.mkdir(parents=True,exist_ok=True)
        p.write_text(text,encoding="utf-8")
    def test_empty(self):
        self.assertEqual(r.audit(self.root)["score"],0)
    def test_complete(self):
        self.write("README.md","# Demo\n## Quick start\nRun it.")
        for f in ("LICENSE","tests/test_core.py",".github/workflows/ci.yml","CONTRIBUTING.md","SECURITY.md",".gitignore","CHANGELOG.md"):
            self.write(f)
        self.assertEqual(r.audit(self.root)["score"],100)
    def test_missing_quickstart(self):
        self.write("README.md","# Demo\nNo instructions.")
        self.assertEqual(r.audit(self.root)["score"],15)
    def test_case_insensitive(self):
        self.write("readme.MD","## Installation\nExample.")
        self.assertEqual(r.audit(self.root)["score"],25)
    def test_ignore_generated(self):
        self.write("node_modules/example/tests/test_core.py")
        self.assertEqual(r.audit(self.root)["score"],0)
    def test_symlink_skipped(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/"outside";p.write_text("private")
            try:(self.root/"README.md").symlink_to(p)
            except OSError:self.skipTest("Symlinks unavailable")
            self.assertEqual(r.audit(self.root)["score"],0)
    def test_no_file_contents(self):
        self.write("README.md","## Usage\nEXAMPLE_PRIVATE_CONTENT")
        self.assertNotIn("EXAMPLE_PRIVATE_CONTENT",json.dumps(r.audit(self.root)))
    def test_threshold(self):
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(r.main([str(self.root),"--min-score","10"]),1)
            self.assertEqual(r.main([str(self.root),"--min-score","0"]),0)
    def test_file_cap(self):
        self.write("one");self.write("two")
        previous=r.MAX_FILES
        try:
            r.MAX_FILES=1
            self.assertTrue(r.audit(self.root)["truncated"])
        finally:r.MAX_FILES=previous

if __name__=="__main__":unittest.main()
