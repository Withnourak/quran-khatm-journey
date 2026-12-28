#!/bin/sh
# One step for every change: web and app get the same page and the same number. Usage: ./release.sh path/to/index.html
set -e
cd "$(dirname "$0")"
python3 - "$1" <<'P'
import json,hashlib,re,sys
src=sys.argv[1] or 'index.html';R=r'const VER=\d+;';z=lambda t:re.sub(R,'const VER=0;',t).replace('<title>رحلة ختم القرآن الكريم</title>','<title>رحلة الختم</title>')
new=open(src).read();old=open('index.html').read();v=json.load(open('version.json'))
apk=int(re.search(r'APP=(\d+)',open('android/src/com/withnourak/khatm/Updater.java').read()).group(1))
if z(new)!=z(old) or apk!=v['apk']: v['web']+=1
new=re.sub(R,f"const VER={v['web']};",new);open(src,'w').write(new)
out=new.replace('<title>رحلة الختم</title>','<title>رحلة ختم القرآن الكريم</title>');open('index.html','w').write(out)
v['sha256']=hashlib.sha256(out.encode()).hexdigest();v['apk']=apk;json.dump(v,open('version.json','w'));print(v)
P
if [ -n "$KEYSTORE" ]; then ./android/build.sh 2>&1 | grep -E "error|v2 scheme"; fi; rm -f download/*.idsig
