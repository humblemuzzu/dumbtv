"""Shared helpers so offline fake-TV tests skip real sleeps and Python startups."""
import os
from pathlib import Path
import threading

BIN = str(Path(__file__).resolve().parent / "bin")


def fast_path(*extra):
    parts = [str(p) for p in extra if p] + [BIN, os.environ.get("PATH", "")]
    return os.pathsep.join(p for p in parts if p)


class FakeAdbServer:
    """In-memory fake ADB over named pipes: avoids spawning python3 per adb call."""

    def __init__(self, tmp, handler, name="adb"):
        self.tmp = str(tmp)
        self.handler = handler
        self.req = os.path.join(self.tmp, f"{name}.req")
        self.res = os.path.join(self.tmp, f"{name}.res")
        self.out_p = os.path.join(self.tmp, f"{name}.out")
        self.err_p = os.path.join(self.tmp, f"{name}.err")
        self.shim = os.path.join(self.tmp, name)
        self._stop = False
        self._thread = None

    def __enter__(self):
        os.mkfifo(self.req)
        os.mkfifo(self.res)
        with open(self.shim, "w") as f:
            f.write(
                f'#!/bin/sh\n'
                f'printf "%s\\0" "$@" > "{self.req}"\n'
                f'IFS= read -r rc < "{self.res}"\n'
                f'[ -s "{self.out_p}" ] && cat "{self.out_p}"\n'
                f'[ -s "{self.err_p}" ] && cat "{self.err_p}" >&2\n'
                f'exit "$rc"\n'
            )
        os.chmod(self.shim, 0o755)
        self._thread = threading.Thread(target=self._serve, daemon=True)
        self._thread.start()
        return self.shim

    def _serve(self):
        while not self._stop:
            with open(self.req, "rb") as f:
                data = f.read()
            if not data:
                if self._stop:
                    break
                continue
            args = [a.decode("utf-8", "surrogateescape") for a in data.split(b"\0")[:-1]]
            rc, stdout, stderr = self.handler(args)
            with open(self.out_p, "wb") as f:
                f.write(stdout.encode("utf-8", "surrogateescape"))
            with open(self.err_p, "wb") as f:
                f.write(stderr.encode("utf-8", "surrogateescape"))
            with open(self.res, "w") as f:
                f.write(f"{rc}\n")

    def __exit__(self, *exc):
        self._stop = True
        try:
            with open(self.req, "wb") as f:
                f.write(b"")
        except OSError:
            pass
        if self._thread:
            self._thread.join(timeout=2)
