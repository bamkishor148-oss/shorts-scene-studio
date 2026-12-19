# RepoDoctor

A lightweight offline repository readiness checker for maintainers and coding agents. Python 3.10+, standard library only. Never executes target code or calls an external API.

## Quick start

```sh
python tools/repodoctor/repodoctor.py /path/to/project
python tools/repodoctor/repodoctor.py . --format json
python tools/repodoctor/repodoctor.py . --min-score 70
```

Checks nine weighted indicators: project overview, quick start, license file, test files, CI, contribution guide, security reporting policy, ignore file, and changelog. Reports contain detected paths and suggestions. The 0–100 score is a presence-based heuristic, not proof of security, compliance, successful tests or production quality. Skips common generated directories and symlinks, caps inventory at 20,000 files. Review reports before sharing because they may contain filenames.

Exit codes: 0 success; 1 below optional threshold or truncated inventory with threshold enabled; 2 error.

## Tests

```sh
python -m unittest discover -s tools/repodoctor -p 'test_*.py' -v
```

MIT license; see repository root. The standalone CLI and tests can be copied to a separate repository with the license and attribution.
