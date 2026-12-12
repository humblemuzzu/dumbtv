#!/usr/bin/env python3
"""Deterministic ADB substitute; unexpected commands fail, never reach hardware."""
import json
import os
import sys


def handle(args, responses, calls):
    calls.append(args)
    if args == ['start-server']:
        return 0, '', ''
    if args[:3] != ['-s', 'test-tv', 'shell']:
        return 91, '', ''
    command = ' '.join(args[3:])
    if command not in responses:
        return 92, '', 'unexpected command: ' + command + '\n'
    result = responses[command]
    if isinstance(result, list):
        # A queue: every call takes the next entry, the last one repeats.
        seen = sum(1 for c in calls if c[3:] == args[3:])
        result = result[min(seen - 1, len(result) - 1)]
    return result.get('code', 0), result['out'] + '\n', ''


if __name__ == '__main__':
    args = sys.argv[1:]
    log_path = os.environ['FAKE_ADB_LOG']
    prior = []
    if os.path.exists(log_path):
        with open(log_path) as f:
            prior = [json.loads(line) for line in f if line.strip()]
    with open(os.environ['FAKE_ADB_RESPONSES']) as f:
        responses = json.load(f)
    rc, stdout, stderr = handle(args, responses, prior)
    with open(log_path, 'a') as log:
        log.write(json.dumps(args) + '\n')
    if stdout:
        sys.stdout.write(stdout)
    if stderr:
        sys.stderr.write(stderr)
    sys.exit(rc)
