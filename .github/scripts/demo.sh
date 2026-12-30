#!/usr/bin/env bash
# Opens the self-test's world in a real client on a virtual screen (software rendering). src/selftest builds a scene,
# opens the screens and saves pictures (run/demo/screenshots), which go to the ci-out branch with demo.txt.
sudo apt-get update -qq > /dev/null 2>&1
sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 libegl1 libegl-mesa0 libgles2 libvulkan1 mesa-vulkan-drivers libopenal1 > /dev/null 2>&1
mkdir -p run/demo/saves "$OUT/shots"
cat > run/demo/options.txt <<'P'
onboardAccessibility:false
skipMultiplayerWarning:true
tutorialStep:none
narrator:0
soundCategory_master:0.0
guiScale:2
renderDistance:4
simulationDistance:5
maxFps:60
fullscreen:false
pauseOnLostFocus:false
P
cp -r run/selftest/world run/demo/saves/demo
rm -f run/demo/saves/demo/session.lock
# since 26.3 the game opens its window through SDL, which finds no GLX screen here: EGL does (or software Vulkan)
export SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450
timeout 600 xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX +render" ./gradlew runDemoClient -Pdemo --console=plain > "$RUNNER_TEMP/demo-run.log" 2>&1
echo "client exit code $?"
tail -150 "$RUNNER_TEMP/demo-run.log" > "$OUT/demo-run.log"
grep -nE "orefishfarm|Exception|ERROR|FATAL|Caused by|Missing|Unable|JEI|jei" "$RUNNER_TEMP/demo-run.log" | cut -c1-400 | head -300 > "$OUT/demo-notable.log"
cp run/demo/screenshots/*.png "$OUT/shots/" 2>/dev/null
cp run/demo/crash-reports/* "$OUT/" 2>/dev/null
if [ -f run/demo/demo.txt ]; then cp run/demo/demo.txt "$OUT/"; cat run/demo/demo.txt; fi
grep -q "^RESULT PASS" run/demo/demo.txt
