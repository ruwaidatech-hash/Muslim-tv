#!/usr/bin/env python3
"""Send many files to the TV over one connection, the fast way, and check every one.

Usage: push_many.py <local> <remote> [<local> <remote> ...]

Each file goes by ADB's own file transfer (the way `tv.py --push` sends config.json), all over one
connection, and is then checked with md5sum on the TV. A file the TV refused or that arrived different
is sent again by b64push.py, the slow but sure way, so a TV that will not take the fast transfer still
gets every file. Used by theme.sh for a theme's pictures: 70 pictures by b64push.py were 70 connections
and hundreds of shell commands; here they are one connection and one transfer each.

Exit status: 0 every file is on the TV and matches; 1 a file could not be sent either way (named on
stderr); 2 nothing was sent (bad arguments, no TV).
"""
import hashlib
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
REMOTE_RE = re.compile(r"/[A-Za-z0-9._/-]+")
# md5sum for several files is one shell command: about a dozen files per command keeps it far under
# the smallest command a TV or a shell in between takes.
COMMAND_BUDGET = 1000


def md5_local(path):
    h = hashlib.md5()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 16), b""):
            h.update(block)
    return h.hexdigest()


def main():
    args = sys.argv[1:]
    if args[:1] in (["-h"], ["--help"]):
        print(__doc__.strip())
        return 0
    if not args or len(args) % 2:
        print(__doc__.strip().splitlines()[2], file=sys.stderr)
        return 2
    pairs = list(zip(args[0::2], args[1::2]))
    for local, remote in pairs:
        if not os.path.isfile(local):
            print(f"{local} is not a file. Nothing was sent to the TV.", file=sys.stderr)
            return 2
        if not REMOTE_RE.fullmatch(remote) or ".." in remote:
            print(f"refusing remote path {remote!r}. Nothing was sent to the TV.", file=sys.stderr)
            return 2
    import tv
    try:
        dev = tv.connect()
    except Exception as error:
        why = tv.connect_error(error)
        if why is None:
            raise
        print(f"{why}\nNothing was sent to the TV.", file=sys.stderr)
        return 2
    slow = []
    try:
        for local, remote in pairs:
            try:
                dev.push(local, remote, transport_timeout_s=300.0, read_timeout_s=300.0)
            except Exception:
                slow.append((local, remote))
        sent = [(l, r) for l, r in pairs if (l, r) not in slow]
        got = {}
        group = []
        for i, (_, remote) in enumerate(sent):
            group.append(remote)
            if i == len(sent) - 1 or sum(len(r) + 3 for r in group) + len(sent[i + 1][1]) > COMMAND_BUDGET:
                out = dev.shell("md5sum " + " ".join(f"'{r}'" for r in group) + " 2>/dev/null", read_timeout_s=120.0)
                for line in out.replace("\r", "").splitlines():
                    parts = line.split(None, 1)
                    for r in group:
                        if len(parts) == 2 and parts[1].strip().endswith(r):
                            got[r] = parts[0]
                group = []
        for local, remote in sent:
            if got.get(remote) != md5_local(local):
                slow.append((local, remote))
    finally:
        dev.close()
    print(f"sent {len(pairs) - len(slow)} of {len(pairs)} files the fast way, all checked", flush=True)
    for local, remote in slow:
        print(f"sending {os.path.basename(local)} the slow way", flush=True)
        code = subprocess.call([sys.executable, "-I", os.path.join(HERE, "b64push.py"), local, remote])
        if code:
            print(f"could not send {local} to {remote}", file=sys.stderr)
            return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
