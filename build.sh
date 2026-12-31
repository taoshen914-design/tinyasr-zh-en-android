#!/bin/bash
export LANG=C.UTF-8 LC_ALL=C.UTF-8
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=$PWD/tools/jdk
export PATH=$JAVA_HOME/bin:$PATH
BT=$PWD/tools/bt/android-14
AJAR=$PWD/tools/sdk/platforms/android-34/android.jar
rm -rf build && mkdir -p build/classes build/dex build/res-compiled
# resources
$BT/aapt2 compile --dir app/res -o build/res-compiled/res.zip
$BT/aapt2 link -o build/unsigned.apk -I "$AJAR" \
  --manifest app/AndroidManifest.xml \
  -A app/assets \
  -0 tzfg -0 onnxgz -0 wasm \
  build/res-compiled/res.zip
# java -> dex
javac -encoding UTF-8 -source 17 -target 17 -cp "$AJAR" -d build/classes app/src/com/taoge/tinyasr/MainActivity.java
$BT/d8 --lib "$AJAR" --output build/dex build/classes/com/taoge/tinyasr/*.class
cd build/dex && zip -q ../unsigned.apk classes.dex && cd ../..
# align + sign (B站Candy涛哥)
$BT/zipalign -f -p 4 build/unsigned.apk build/aligned.apk
# 签名标识：B站Candy涛哥（换签名后旧版需卸载再装）
if [ ! -f candy-taoge.keystore ]; then
  keytool -genkeypair -keystore candy-taoge.keystore -storepass android -keypass android \
    -alias bilibili-candy-taoge -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=B站Candy涛哥,O=B站Candy涛哥,OU=Bilibili,C=CN" >/dev/null 2>&1
fi
mkdir -p ../your_files
$BT/apksigner sign --ks candy-taoge.keystore --ks-pass pass:android --key-pass pass:android \
  --out ../your_files/TinyASR-中英文离线转写.apk build/aligned.apk
$BT/apksigner verify --print-certs ../your_files/TinyASR-中英文离线转写.apk | head -3
ls -lh ../your_files/TinyASR-中英文离线转写.apk
