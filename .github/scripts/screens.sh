#!/usr/bin/env bash
# Opens the tank screen on every kind of tank in a real client (ScreenDemo); pictures go to screens/ on the ci-out branch.
sudo apt-get update -qq > /dev/null 2>&1
sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 libopenal1 > /dev/null 2>&1
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.6 MESA_GLSL_VERSION_OVERRIDE=460
rm -rf run/demo; mkdir -p run/demo/saves "$OUT/screens"
printf '%s\n' onboardAccessibility:false skipMultiplayerWarning:true tutorialStep:none narrator:0 soundCategory_master:0.0 \
  guiScale:2 renderDistance:3 simulationDistance:5 fullscreen:false pauseOnLostFocus:false enableVsync:false > run/demo/options.txt
cp -r run/selftest/world run/demo/saves/demo; rm -f run/demo/saves/demo/session.lock
timeout 600 xvfb-run -a -s "-screen 0 854x540x24 +extension GLX +render" ./gradlew runDemoClient -Pdemo=screens --console=plain > "$RUNNER_TEMP/screens.log" 2>&1 < /dev/null
echo "client exit code $?"
tail -150 "$RUNNER_TEMP/screens.log" > "$OUT/screens/run.log"
cp run/demo/crash-reports/* "$OUT/screens/" 2>/dev/null; cp run/demo/demo.txt run/demo/screenshots/*.png "$OUT/screens/" 2>/dev/null
cat run/demo/demo.txt; grep -q "^RESULT PASS" run/demo/demo.txt
