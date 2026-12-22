#!/bin/bash
set -eu
B="$ANDROID_HOME/build-tools/35.0.0"
J="$ANDROID_HOME/platforms/android-35/android.jar"
D=$(mktemp -d ./build.XXXXXX)
mkdir "$D/classes"
"$B/aapt2" compile --dir res -o "$D/res.zip"
"$B/aapt2" link -I "$J" --manifest AndroidManifest.xml -o "$D/base.apk" --java "$D" -0 m4a "$D/res.zip"
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -proc:none -1.8 -bootclasspath "$J:$B/core-lambda-stubs.jar" -d "$D/classes" src/*.java "$D/ir/daronely/luma/R.java"
else
 javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$J:$B/core-lambda-stubs.jar" -d "$D/classes" src/*.java "$D/ir/daronely/luma/R.java"
fi
"$B/d8" --min-api 29 --lib "$J" --output "$D" $(find "$D/classes" -name '*.class')
(cd "$D"; zip -q base.apk classes.dex)
"$B/zipalign" -f -p 4 "$D/base.apk" "$D/aligned.apk"
"$B/apksigner" sign --ks "$KEYSTORE" --ks-pass "file:$PASSFILE" --out Luma.apk "$D/aligned.apk"
"$B/apksigner" verify --verbose Luma.apk
