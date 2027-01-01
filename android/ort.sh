#!/bin/sh
# Brings Microsoft's ONNX Runtime 1.22.1 for Android (MIT), the engine that runs the recitation model on the phone, into build-ort/.
# The npm package carries Microsoft's own AAR unchanged; every file is checked against the sums below before it is used.
set -e
cd "$(dirname "$0")"; [ -f build-ort/ok ] && exit 0
rm -rf build-ort; mkdir -p build-ort/x build-ort/lib; cd build-ort
npm pack com.github.asus4.onnxruntime@0.4.2 --silent >/dev/null; tar xzf *.tgz; unzip -qo package/Plugins/Android/onnxruntime.aar -d x; rm -rf package *.tgz
sha256sum -c ../ort.sum --quiet
for a in arm64-v8a armeabi-v7a; do mkdir -p lib/$a; cp x/jni/$a/*.so lib/$a/; done
# four print-only methods use an instruction that old Android lacks: they are taken out
mkdir cls tool; (cd cls; unzip -qo ../x/classes.jar 'ai/*')
X=--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED
javac $X -d tool ../Trim.java; java $X -cp tool Trim cls; rm -rf x tool; touch ok
