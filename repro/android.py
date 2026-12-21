import re,subprocess,sys,time,os
P='com.neversink.impermanence'; OUT=os.path.abspath(sys.argv[1]); os.makedirs(OUT,exist_ok=True)
def sh(c,t=60): return subprocess.run(['adb','shell',c],capture_output=True,text=True,timeout=t).stdout
def nodes():
    for _ in range(6):
        sh('uiautomator dump /sdcard/u.xml'); x=sh('cat /sdcard/u.xml')
        if '<node' in x: break
        time.sleep(1)
    r=[]
    for n in re.findall(r'<node [^>]*>',x):
        a=dict(re.findall(r'([\w-]+)="([^"]*)"',n)); b=list(map(int,re.findall(r'\d+',a.get('bounds','0 0 0 0'))))
        r.append((a.get('text',''),a.get('content-desc',''),((b[0]+b[2])//2,(b[1]+b[3])//2)))
    return r
def find(s,tries=8):
    for _ in range(tries):
        ns=nodes()
        for t,d,c in ns:
            if s in (t,d): return c
        for t,d,c in ns:
            if t=='Wait': sh(f'input tap {c[0]} {c[1]}'); time.sleep(3); sh(f'am start -W -n {P}/.MainActivity')
        time.sleep(1)
    shot('missing'); raise SystemExit(f'not found {s}: {[(t,d) for t,d,_ in ns if t or d]}')
def tap(s,n=1):
    x,y=find(s)
    for _ in range(n): sh(f'input tap {x} {y}'); time.sleep(.35)
def shot(n):
    open(f'{OUT}/{n}.png','wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def texts(): return [t or d for t,d,_ in nodes() if t or d]
def fresh(): sh(f'pm clear {P}'); sh('input keyevent KEYCODE_WAKEUP'); sh('wm dismiss-keyguard'); sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3)
def pid(): return sh(f'pidof {P}').strip()
def device_ms(): return int(sh('date +%s%3N'))
def allow(tag):
    time.sleep(2)
    ns=nodes(); asked=any(t=='Allow' for t,_,_ in ns)
    print(tag,'notification prompt shown =',asked)
    if asked: shot(tag+'-prompt'); tap('Allow')
def sit(name,kill,doze):
    fresh(); tap('Quick Sit'); tap('Set quick sit to 5 minutes'); tap('Subtract one minute',4)
    tap('Classic Bell'); sh('input swipe 500 1500 500 500'); tap('Increase end chimes',5); shot(name+'-setup')
    subprocess.run(['adb','logcat','-c']); tap('Start'); allow(name); time.sleep(2); shot(name+'-running')
    sh('dumpsys battery unplug'); sh('input keyevent KEYCODE_HOME'); time.sleep(1); sh('input keyevent KEYCODE_SLEEP')
    if doze: print(sh('dumpsys deviceidle force-idle').strip())
    def chimes(): return re.findall(r'(\d+\.\d+)\s+(\d+).*Started chime',subprocess.run(['adb','logcat','-d','-v','epoch','-s','BellPlayer:I'],capture_output=True,text=True).stdout)
    dead=time.time()+90
    while len(chimes())<2 and time.time()<dead: time.sleep(.2)
    p0=pid(); print(name,'after 1st end chime: foreground service running =', 'isForeground=true' in sh(f'dumpsys activity services {P}'),'| adj:',re.findall(r'(?:oom_score_adj|oom: max|curAdj)[^\n]*',sh(f'dumpsys activity processes {P}'))[:2])
    if kill:
        time.sleep(kill); sh(f'am kill {P}'); time.sleep(.5); print(name,'pid before',p0,'after system-style background kill',pid() or '(killed)')
    time.sleep(25); c=chimes(); first=float(c[1][0]) if len(c)>1 else 0
    print(f'RESULT {name}: end chimes {len(c)-1}/6 at', [round(float(t)-first,2) for t,_ in c[1:]],'pids',sorted({p for _,p in c}),flush=True)
    sh('dumpsys deviceidle unforce'); sh('dumpsys battery reset'); sh('input keyevent KEYCODE_WAKEUP')
sh('settings put system screen_off_timeout 600000')
fresh(); shot('days'); tap('Full Day'); shot('detail'); print('DETAIL',texts())
tap('Start or Resume Day'); allow('first-start'); time.sleep(3); shot('active'); print('ACTIVE',texts())
print('POSTED after start:', len(re.findall(rf'NotificationRecord\([^\n]*pkg={P}',sh('dumpsys notification --noredact')))); tap('End Day'); tap('Start or Resume Day'); allow('second-start')
print('FOCUS',re.findall(r'mCurrentFocus.*',sh('dumpsys window')))
print('NOTIF permission granted=', 'POST_NOTIFICATIONS: granted=true' in sh(f'dumpsys package {P}'))
print('POSTED notifications for app:', len(re.findall(rf'NotificationRecord\([^\n]*pkg={P}',sh('dumpsys notification --noredact'))))
for a in [('plain',0,False),('kill',1,False),('doze-kill',1,True),('kill2',1,False)]:
    try: sit(*a)
    except SystemExit as e: print('FAILED',a,e,flush=True)

import glob
for f in sorted(glob.glob(OUT+'/*.png')):
    if any(k in f for k in ('days','detail','active','plain','missing')):
        subprocess.run(['convert',f,'-resize','420x','-quality','70',f[:-3]+'jpg'])
        print('IMG',os.path.basename(f)[:-4],__import__('base64').b64encode(open(f[:-3]+'jpg','rb').read()).decode())
