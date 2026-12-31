#!/bin/bash
# Ubuntu: sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java default-jdk python3
set -e; cd "$(dirname "$0")"; J=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out; mkdir -p out/c; python3 build.py
mkdir -p out/gen; aapt package -f -m -M AndroidManifest.xml -S res -I $J -J out/gen
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $J -d out/c $(find src out/gen -name '*.java') 2>&1 | grep -v -i 'warning\|note:\|picked' || true
dalvik-exchange --dex --min-sdk-version=24 --output=out/classes.dex out/c
aapt package -f -M AndroidManifest.xml -S res -A assets -I $J -F out/a.apk
python3 - <<'P'
import zipfile,struct
z=zipfile.ZipFile('out/a.apk');o=zipfile.ZipFile('out/b.apk','w')
for n in z.namelist():
    d=z.read(n)
    if n=='AndroidManifest.xml':
        for old,new in((0x0101001c,0x01010644),(0x0101001a,0x01010599)):
            a=struct.pack('<I',old);assert d.count(a)==1;d=d.replace(a,struct.pack('<I',new))
    o.writestr(n,d,zipfile.ZIP_STORED if n=='resources.arsc' or n.endswith('.png') else zipfile.ZIP_DEFLATED)
o.writestr('classes.dex',open('out/classes.dex','rb').read(),zipfile.ZIP_DEFLATED);o.close()
P
# Release builds are signed with a private key kept outside git (KEYSTORE / KEYPASS). Without it a local debug key is made.
KEYSTORE=${KEYSTORE:-debug.jks}; export KEYPASS=${KEYPASS:-android}
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -storepass:env KEYPASS -alias k -keyalg RSA -keysize 2048 -validity 12000 -dname CN=ChargeDeck 2>/dev/null
zipalign -f 4 out/b.apk out/c.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --v4-signing-enabled false --out out/ChargeDeck.apk out/c.apk
rm -rf out/a.apk out/b.apk out/c.apk out/c out/gen out/classes.dex; cp assets/index.html out/ChargeDeck.html
