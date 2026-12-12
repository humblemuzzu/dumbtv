#!/usr/bin/env python3
"""A pretend Fire TV for the scripts: answers adb commands from a JSON state file
and logs every shell command, so tests can see exactly what a script would do.

Like a real TV on Wi-Fi, stopping the DNS filter's VPN breaks the adb session
until the host disconnects and connects again."""
import json
import os
import sys

VPN_APP = 'dnsfilter.android'


def handle(args, state, log_fn):
    """Process one adb invocation in memory. Returns (returncode, stdout_text, stderr_text)."""
    out, err = [], []
    if args == ['start-server'] or args[:1] == ['connect']:
        return 0, '', ''
    if args[:1] == ['disconnect']:
        state['dropped'] = False
        return 0, '', ''
    if args[-1:] == ['get-state']:
        return 0, 'device\n', ''
    nl = '\r\n' if state.get('crlf') else '\n'
    if len(args) == 5 and args[0] == '-s' and args[2] == 'install' and 'installs' in state:
        name, code = state['installs']['package'], state['installs']['versionCode']
        state['packages'][name] = {'system': False, 'enabled': True}
        state.setdefault('versions', {})[name] = code
        return 0, f'Performing Streamed Install{nl}Success{nl}', ''
    if len(args) == 5 and args[0] == '-s' and args[2] == 'push' and 'pushed' in state:
        if state.get('unwritable_data') and '/Android/data/' in args[4]:
            return 1, '', f"adb: error: failed to copy '{args[3]}' to '{args[4]}': couldn't create file: Permission denied\n"
        os.makedirs(state['pushed'], exist_ok=True)
        with open(args[3], 'rb') as src, open(os.path.join(state['pushed'], os.path.basename(args[4])), 'wb') as dst:
            dst.write(src.read())
        return 0, f'{args[3]}: 1 file pushed{nl}', ''
    if len(args) < 3 or args[0] != '-s' or args[2] != 'shell':
        return 91, '', ''

    command = ' '.join(args[3:])
    if state.get('dropped'):
        return 1, f'error: closed{nl}', ''
    log_fn(command)

    apps = state['packages']
    settings = state.setdefault('settings', {})
    words = command.split()
    rc = 0

    if words[:1] == ['settings']:
        verb, rest = words[1], words[2:]
        if verb == 'put' and len(rest) == 3:
            settings[f'{rest[0]}/{rest[1]}'] = '' if rest[2] == '""' else rest[2]
        elif verb == 'put':
            state.setdefault('bad', []).append(command)
            out.append('Bad arguments')
        elif verb == 'get' and len(rest) == 2:
            out.append(str(settings.get(f'{rest[0]}/{rest[1]}', 'null')))
        elif verb == 'list' and len(rest) == 1:
            for key, value in settings.items():
                if key.startswith(rest[0] + '/'):
                    out.append(f'{key.split("/", 1)[1]}={value}')
        elif verb == 'delete' and len(rest) == 2:
            settings.pop(f'{rest[0]}/{rest[1]}', None)
    elif words[:1] == ['device_config']:
        verb, rest = (words[1], words[2:]) if len(words) > 1 else ('', [])
        key = '/'.join(['config'] + rest[:2])
        if verb == 'get' and len(rest) == 2:
            out.append(str(settings.get(key, 'null')))
        elif verb in ('put', 'delete') and len(rest) == (3 if verb == 'put' else 2):
            if state.get('device_config_refused'):
                out.append('Exception occurred while executing: Permission denial')
                rc = 255
            elif verb == 'put':
                settings[key] = rest[2]
            else:
                settings.pop(key, None)
        else:
            state.setdefault('bad', []).append(command)
            out.append('Bad arguments')
    elif command == 'echo ok':
        out.append('ok')
    elif command == 'cat /proc/sys/kernel/random/boot_id':
        out.append(f"boot-{state.get('boots', 0)}")
    elif command == 'svc power reboot' and state.get('svc_refused'):
        out.append('Killed')
    elif command == 'getprop sys.shutdown.requested':
        out.append(str(state.pop('shutting_down', '')))
    elif command in ('svc power reboot', 'reboot'):
        if command == 'svc power reboot':
            state['shutting_down'] = '1reboot'
        if not state.get('ignores_reboot'):
            state['boots'] = state.get('boots', 0) + 1
    elif command == 'getprop ro.build.version.sdk':
        out.append(str(state.get('sdk', 28)))
    elif command == 'getprop ro.product.manufacturer':
        out.append('Amazon')
    elif command == 'getprop sys.boot_completed':
        out.append('1')
    elif words[:1] == ['getprop'] and len(words) == 2 and words[1] in state.get('props', {}):
        out.append(str(state['props'][words[1]]))
    elif command == 'ip route show table all' and 'routes' in state:
        out.append(str(state['routes']))
    elif command == 'cmd package help':
        out.append('Package manager (package) commands:\n  path [--user USER_ID] PACKAGE')
    elif words[:2] == ['pm', 'path']:
        if words[2] in apps:
            out.append(f'package:/system/app/{words[2]}.apk')
    elif command == 'pm list packages -s':
        out.append('\n'.join(f'package:{p}' for p, a in apps.items() if a['system']))
    elif command == 'pm list packages -d':
        out.append('\n'.join(f'package:{p}' for p, a in apps.items() if not a['enabled']))
    elif words[:4] == ['pm', 'disable-user', '--user', '0']:
        name = words[4]
        if apps.get(name, {}).get('protected'):
            out.append('Security exception: Cannot disable a protected package')
        else:
            apps[name]['enabled'] = False
            if name == VPN_APP:
                state['dropped'] = True
            out.append(f'Package {name} new state: disabled-user')
    elif words[:4] == ['pm', 'enable', '--user', '0']:
        if apps.get(words[4], {}).get('system_disabled'):
            out.append(f'Security exception: Shell cannot change component state for {words[4]}/null to 1')
        elif words[4] in apps:
            apps[words[4]]['enabled'] = True
            out.append(f'Package {words[4]} new state: enabled')
    elif words[:4] == ['pm', 'uninstall', '--user', '0']:
        apps.pop(words[-1], None)
        out.append('Success')
    elif words[:2] == ['dumpsys', 'package']:
        out.append('    userId=10050')
        if words[2:] and words[2] in state.get('versions', {}):
            out.append(f"    versionCode={state['versions'][words[2]]} minSdk=21 targetSdk=29")
    elif words[:1] == ['cat'] and len(words) == 2 and words[1] in state.get('files', {}):
        raw = state['files'][words[1]]
        return 0, raw.replace('\n', nl) if nl != '\n' else raw, ''
    elif words[:1] == ['cat'] and len(words) == 2:
        err.append(f'cat: {words[1]}: No such file or directory')
        rc = 1
    elif words[:2] == ['monkey', '-p'] and state.get('monkey_refused'):
        out.append('** SYS_KEYS has no physical keys but with factor 2.0%.')
    elif words[:2] == ['monkey', '-p']:
        out.append('Events injected: 1')
    elif words[:2] == ['am', 'start'] and '-p' in words and 'LEANBACK_LAUNCHER' in command:
        name = words[words.index('-p') + 1]
        if name in apps and name not in state.get('no_tv_activity', []):
            state['front'] = f'{name}/.Splash'
            out.append(f'Starting: Intent {{ act=android.intent.action.MAIN pkg={name} }}')
        else:
            out.append('Error: Activity not started, unable to resolve Intent')
    elif state.get('unwritable_data') and 'touch /sdcard/Android/data/' in command:
        err.append('touch: Permission denied')
        rc = 1
    elif state.get('unwritable_data') and command.startswith('grep -c . /sdcard/Android/media/'):
        target = os.path.join(state['pushed'], os.path.basename(words[-1]))
        if os.path.exists(target):
            with open(target) as f:
                out.append(str(sum(1 for line in f if line.strip())))
        else:
            out.append('0')
    elif state.get('no_backup') and command == 'service check backup':
        out.append('Service backup: not found')
    elif command == 'ps -A -o NAME':
        out.append('NAME')
    elif command == 'dumpsys activity activities':
        out.append(f"  mResumedActivity: ActivityRecord{{1 u0 {state.get('front', 'tv.dumbtv.home/.Home')} t1}}")

    stdout = ''.join(line.replace('\n', nl) + nl for line in out) if out else ''
    stderr = ''.join(line + '\n' for line in err) if err else ''
    return rc, stdout, stderr


if __name__ == '__main__':
    state_path = os.environ['FAKE_TV_STATE']
    with open(state_path) as f:
        st = json.load(f)
    log_path = os.environ['FAKE_TV_LOG']

    def append_log(cmd):
        with open(log_path, 'a') as f:
            f.write(cmd + '\n')

    rc, stdout, stderr = handle(sys.argv[1:], st, append_log)
    with open(state_path, 'w') as f:
        json.dump(st, f)
    if stdout:
        sys.stdout.write(stdout)
    if stderr:
        sys.stderr.write(stderr)
    sys.exit(rc)
