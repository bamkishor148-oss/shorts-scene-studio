#!/usr/bin/env python3
"""Local repository readiness audit; never executes target code."""
import argparse
import json
import os
from pathlib import Path
import re
import sys

SKIP={".git","node_modules","vendor",".venv","venv","__pycache__","build","dist",".gradle","coverage"}
MAX_FILES=20000

def inventory(root):
    names=set()
    for folder,dirs,files in os.walk(root,followlinks=False):
        dirs[:]=sorted(d for d in dirs if d not in SKIP and not (Path(folder)/d).is_symlink())
        for name in sorted(files):
            p=Path(folder)/name
            if p.is_symlink() or not p.is_file():
                continue
            names.add(p.relative_to(root).as_posix())
            if len(names)>=MAX_FILES:
                return names,True
    return names,False

def safe_text(root,name):
    p=root/name
    try:
        if p.is_symlink() or not p.resolve().is_relative_to(root):
            return ""
        with p.open("rb") as f:
            return f.read(131072).decode("utf-8",errors="replace")
    except OSError:
        return ""

def audit(path):
    root=Path(path).resolve()
    if not root.is_dir():
        raise ValueError("Repository directory does not exist.")
    names,truncated=inventory(root)
    lower={n.lower():n for n in sorted(names)}
    def find(*candidates):
        return next((lower[c.lower()] for c in candidates if c.lower() in lower),None)
    checks=[]
    def add(key,title,weight,evidence,fix):
        checks.append(dict(id=key,title=title,weight=weight,passed=bool(evidence),
                           evidence=evidence,recommendation=None if evidence else fix))
    readme=find("README.md","README.rst","README.txt","README")
    add("readme","Project overview",15,[readme] if readme else [],"Add a README describing setup, usage and limitations.")
    add("quickstart","Quick start",10,[readme] if readme and re.search(r"(?im)^\s*#{1,6}\s*(quick\s*start|getting started|install(?:ation)?|usage|build|setup)\b",safe_text(root,readme)) else [],"Add installation or usage instructions.")
    license_file=find("LICENSE","LICENSE.md","LICENSE.txt","COPYING")
    add("license","License declaration",15,[license_file] if license_file else [],"Choose a suitable license and include its text.")
    tests=sorted(n for n in names if re.search(r"(^|/)(tests?|__tests__)/|(^|/)test_[^/]+\.py$|\.test\.[^/]+$|(^|/)test\.cjs$|Test\.java$",n,re.I))
    add("tests","Test files",15,tests[:5],"Add automated regression tests.")
    ci=sorted(n for n in names if re.match(r"^\.github/workflows/[^/]+\.ya?ml$",n,re.I))
    add("ci","CI configuration",15,ci[:5],"Configure CI to run tests on changes.")
    for key,title,weight,files,fix in [
        ("contributing","Contributor guide",10,("CONTRIBUTING.md",".github/CONTRIBUTING.md"),"Explain how to report bugs, run tests and contribute."),
        ("security","Security reporting policy",10,("SECURITY.md",".github/SECURITY.md"),"Document a responsible vulnerability reporting route."),
        ("ignore","Ignore configuration",5,(".gitignore",),"Ignore generated artifacts and local secrets."),
        ("changelog","Change history",5,("CHANGELOG.md","CHANGELOG","CHANGES.md"),"Document notable changes.")]:
        found=find(*files)
        add(key,title,weight,[found] if found else [],fix)
    return dict(schema_version=1,repository=root.name,score=sum(c["weight"] for c in checks if c["passed"]),max_score=100,files_examined=len(names),truncated=truncated,checks=checks,note="Presence-based indicators only. Not a security scan, license validation, test execution or popularity prediction.")

def markdown(report):
    def esc(s):
        return re.sub(r"([\\*_{}\[\]<>|])",r"\\\1",str(s)).replace("\n"," ")
    lines=["# RepoDoctor report","","Repository: "+esc(report["repository"]),
           "Readiness: "+str(report["score"])+"/100","",report["note"],""]
    if report["truncated"]:
        lines+=["Warning: inventory capped; results may be incomplete.",""]
    for c in report["checks"]:
        lines.append(("- PASS" if c["passed"] else "- ACTION")+" — "+c["title"])
        if c["evidence"]:
            lines.append("  - Evidence: "+", ".join(esc(n) for n in c["evidence"]))
        if c["recommendation"]:
            lines.append("  - "+c["recommendation"])
    return "\n".join(lines)+"\n"

def main(argv=None):
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("path",nargs="?",default=".")
    p.add_argument("--format",choices=("markdown","json"),default="markdown")
    p.add_argument("--min-score",type=int,choices=range(101),metavar="0..100")
    args=p.parse_args(argv)
    try:
        report=audit(args.path)
        print(json.dumps(report,indent=2,ensure_ascii=False) if args.format=="json" else markdown(report),end="\n" if args.format=="json" else "")
        return 1 if args.min_score is not None and (report["truncated"] or report["score"]<args.min_score) else 0
    except (OSError,ValueError) as e:
        print("RepoDoctor: "+str(e),file=sys.stderr)
        return 2

if __name__=="__main__":
    sys.exit(main())
