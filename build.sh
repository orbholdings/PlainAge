#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
BT=${BT:-$ANDROID_HOME/build-tools/35.0.0}
JAR=${JAR:-$ANDROID_HOME/platforms/android-35/android.jar}
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
"$BT/aapt2" compile --dir res -o "$D/res.zip"
"$BT/aapt2" link -o "$D/app.apk" -I "$JAR" --manifest AndroidManifest.xml "$D/res.zip"
bash fetch.sh
unzip -q .deps/tess.aar classes.jar 'jni/*' -d "$D"
mv "$D/jni" "$D/lib"
mkdir "$D/assets"
cp .deps/eng.traineddata "$D/assets/"
cp LICENSE-Apache-2.0 THIRD_PARTY.md "$D/assets/"
cp *.java "$D/"
if [ -n "${ISSUER_PUBLIC:-}" ]; then
 PIN=$(openssl pkey -pubin -in "$ISSUER_PUBLIC" -outform DER | openssl base64 -A)
 test -n "$PIN"
 sed -i "s@String PIN=\"\"@String PIN=\"$PIN\"@;s@String DEMO=.*@String DEMO=\"\";@" "$D/Wallet.java"
else
 bash demo.sh
 DEMO=$(openssl pkcs8 -topk8 -nocrypt -in site/demo.pem -outform DER | openssl base64 -A)
 sed -i "s@String DEMO=.*@String DEMO=\"$DEMO\";@" "$D/Wallet.java"
fi
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -1.8 -proc:none -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -classpath "$D/classes.jar" -d "$D" "$D"/*.java
else
 javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -classpath "$D/classes.jar" -d "$D" "$D"/*.java
fi
"$BT/d8" --min-api 30 --lib "$JAR" --output "$D" "$D/classes.jar" "$D"/uk/co/plainage/preview/*.class
(cd "$D" && zip -qr app.apk classes.dex assets lib)
"$BT/zipalign" -f 4 "$D/app.apk" "$D/aligned.apk"
: "${KS:?Set KS to your private keystore}" "${PASS:?Set PASS}"
"$BT/apksigner" sign --ks "$KS" --ks-pass env:PASS --out PlainAge-0.2.apk "$D/aligned.apk"
"$BT/apksigner" verify --verbose PlainAge-0.2.apk
