#!/bin/sh
# One step for every change: gives web and app the same page. Usage: ./release.sh path/to/index.html
set -e
cd "$(dirname "$0")"
[ -n "$1" ] && sed 's#<title>رحلة الختم</title>#<title>رحلة ختم القرآن الكريم</title>#' "$1" > index.html
python3 - <<'P'
import json,hashlib
v=json.load(open('version.json'));h=hashlib.sha256(open('index.html','rb').read()).hexdigest()
if v['sha256']!=h: v['web']+=1;v['sha256']=h
import re;v['apk']=int(re.search(r'APP=(\d+)',open('android/src/com/withnourak/khatm/Updater.java').read()).group(1))
json.dump(v,open('version.json','w'));print(v)
P
[ -n "$KEYSTORE" ] && ./android/build.sh 2>&1 | grep -E "error|v2 scheme"; rm -f download/*.idsig
