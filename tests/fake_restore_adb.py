#!/usr/bin/env python3
"""A TV showing Android's restore confirmation, for tests/test_appdata.py.

Focus starts in the password field; TAB moves it to "Do not restore", then "Restore my
data". `adb restore` waits until the request is answered, or gives up after a few seconds
the way Android does after 60 s."""
import os
import sys
import time

d = os.environ['FAKE_DIR']
focus = os.path.join(d, 'focus')
log = os.path.join(d, 'log')
keys = os.path.join(d, 'keys')
answered = os.path.join(d, 'answered')
if not os.path.exists(focus):
    with open(focus, 'w') as f:
        f.write('enc_password')
args = sys.argv[1:]

if args[2] == 'restore':
    # Wait up to 15 s for normal tests (they create `answered` immediately); only the
    # unanswered-timeout test waits for the deadline.
    ticks = 30 if os.environ.get('TAP_IGNORED') and os.environ.get('TAB_IGNORED') else 1500
    for _ in range(ticks):
        if os.path.exists(answered):
            sys.exit(0)
        time.sleep(0.01)
    with open(log, 'a') as f:
        f.write('I BackupManagerService: Full backup/restore timed out waiting for user confirmation\n')
        f.write('I BackupManagerService: adb restore processing complete.\n')
    sys.exit(0)

cmd = ' '.join(args[3:])


def read_focus():
    with open(focus) as f:
        return f.read()


def answer(how):
    with open(keys, 'a') as f:
        f.write(f'ALLOW by {how}\n')
    with open(log, 'a') as f:
        if not os.environ.get('REFUSED'):
            f.write('I BackupManagerService: Sig + version match; taking data\n')
        f.write('I BackupManagerService: adb restore processing complete.\n')
    open(answered, 'w').close()


if os.path.exists(answered) and cmd == 'dumpsys window':
    print('  mCurrentFocus=Window{1 u0 tv.dumbtv.home/tv.dumbtv.home.Home}')
elif cmd.startswith('uiautomator dump'):
    print('<node resource-id="com.android.backupconfirm:id/button_allow" class="android.widget.Button" '
          'clickable="true" bounds="[960,984][1920,1080]" />')
elif cmd.startswith('input tap'):
    x, y = int(args[-2]), int(args[-1])
    if 960 <= x <= 1920 and 984 <= y <= 1080 and not os.environ.get('TAP_IGNORED'):
        answer('tap')
elif cmd == 'dumpsys window':
    print('  mCurrentFocus=Window{1 u0 com.android.backupconfirm/com.android.backupconfirm.BackupRestoreConfirmation}')
elif cmd == 'dumpsys activity top':
    cur = read_focus()
    for view in ('enc_password', 'button_deny', 'button_allow'):
        flags = '.F......' if cur == view else '........'
        print(f'  android.widget.View{{1 VFED..C.. {flags} 0,0-1,1 #7f04 app:id/{view}}}')
elif cmd.startswith('input keyevent'):
    key = args[-1]
    cur = read_focus()
    with open(keys, 'a') as f:
        f.write(f'{key} {cur}\n')
    if key == 'KEYCODE_TAB' and not os.environ.get('TAB_IGNORED'):
        order = ['enc_password', 'button_deny', 'button_allow']
        with open(focus, 'w') as f:
            f.write(order[min(order.index(cur) + 1, 2)])
    if key == 'KEYCODE_DPAD_CENTER' and cur == 'button_allow':
        answer('OK key')
elif cmd == 'logcat -d -s BackupManagerService':
    if os.path.exists(log):
        with open(log) as f:
            print(f.read())
    else:
        print('')
