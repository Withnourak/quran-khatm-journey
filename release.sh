#!/bin/sh
# One step for every change: web and app get the same page and the same number. Usage: ./release.sh path/to/index.html
set -e
: "${KEYSTORE:?}" "${KEYPASS:?}"  # every version is signed: installed apps refuse one that is not
export KEYSTORE KEYPASS
cd "$(dirname "$0")"
WAS=$(git show HEAD:version.json | python3 -c 'import json,sys;print(json.load(sys.stdin)["apk"])')
python3 - "$1" <<'P'
import json,hashlib,re,sys
src=sys.argv[1] or 'index.html';R=r'const VER=\d+;';z=lambda t:re.sub(R,'const VER=0;',t).replace('<title>رحلة ختم القرآن الكريم</title>','<title>رحلة الختم</title>')
new=open(src).read();old=open('index.html').read();v=json.load(open('version.json'))
apk=int(re.search(r'APP=(\d+)',open('android/src/com/withnourak/khatm/Updater.java').read()).group(1))
if z(new)!=z(old) or apk!=v['apk']: v['web']+=1
new=re.sub(R,f"const VER={v['web']};",new);open(src,'w').write(new)
out=new.replace('<title>رحلة الختم</title>','<title>رحلة ختم القرآن الكريم</title>');open('index.html','w').write(out)
v['sha256']=hashlib.sha256(out.encode()).hexdigest();v['apk']=apk
import subprocess,os
k=subprocess.run(['openssl','pkcs12','-in',os.environ['KEYSTORE'],'-passin','env:KEYPASS','-nocerts','-nodes'],capture_output=True,check=True).stdout
r,w=os.pipe();os.write(w,k);os.close(w)  # the key goes through a pipe and never touches the disk
v['sig']=subprocess.run(['openssl','dgst','-sha256','-sign',f'/dev/fd/{r}'],input=f"khatm|{v['web']}|{v['sha256']}|{v['api']}|{apk}".encode(),capture_output=True,check=True,pass_fds=(r,)).stdout.hex()
json.dump(v,open('version.json','w'));print({**v,'sig':v['sig'][:16]+'…'})
P
# The install file changes only with the native app (APP in Updater.java) or with APK=1: installed copies fetch new pages themselves,
# and a file that stays the same is scanned once by Play Protect instead of looking new after every page change.
NOW=$(python3 -c 'import json;print(json.load(open("version.json"))["apk"])')
if [ -n "$KEYSTORE" ] && { [ "$WAS" != "$NOW" ] || [ -n "$APK" ]; }; then ./android/build.sh 2>&1 | grep -E "error|v2 scheme"; fi; rm -f download/*.idsig
